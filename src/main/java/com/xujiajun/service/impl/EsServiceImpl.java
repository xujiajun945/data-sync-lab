package com.xujiajun.service.impl;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.manager.SyncOutboxManager;
import com.xujiajun.model.Product;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.model.constant.CacheEnum;
import com.xujiajun.model.constant.SyncOutboxOpTypeEnum;
import com.xujiajun.model.constant.SyncOutboxStatusEnum;
import com.xujiajun.service.EsService;
import com.xujiajun.util.TxUtils;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class EsServiceImpl implements EsService {

    @Autowired
    private EsManager esManager;

    @Autowired
    private ValkeyTemplate<String, Object> valkeyTemplate;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private SyncOutboxMapper syncOutboxMapper;

    @Autowired
    private SyncOutboxManager syncOutboxManager;

    @Override
    public void mockAndTestUpsertWithExternalVersion(Long id, Long version, BigDecimal price) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("id must be > 0");
        }
        if (version == null || version <= 0) {
            throw new IllegalArgumentException("version must be > 0");
        }
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("price must be >= 0");
        }
        Product product = new Product();
        product.setId(id);
        product.setVersion(version);
        product.setPrice(price);

        try {
            esManager.updateProduct(product);
        } catch (IOException | ElasticsearchException e) {
            throw new RuntimeException(e);
        }
    }

    @Transactional(rollbackFor = Exception.class,
            propagation = Propagation.REQUIRED, isolation = Isolation.REPEATABLE_READ)
    @Override
    public void updatePrice(Long productId, BigDecimal newPrice) {
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException("productId must be > 0");
        }
        if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("newPrice must be >= 0");
        }
        int effectiveRows = productMapper.updatePriceByVersion(productId, newPrice);
        if (effectiveRows == 0) {
            throw new IllegalArgumentException("update price failed, productId=" + productId);
        }
        Product product = productMapper.getById(productId);
        // 写入本地消息表
        SyncOutbox outbox = new SyncOutbox();
        outbox.setAggregateId(product.getId());
        outbox.setOpType(SyncOutboxOpTypeEnum.UPSERT.getOpType());
        outbox.setBizVersion(product.getVersion());
        outbox.setStatus(SyncOutboxStatusEnum.NEW.getStatus());
        outbox.setRetryCount(0);
        outbox.setNextRetryTime(LocalDateTime.now());
        syncOutboxMapper.insert(outbox);
        // 确认事务提交后执行缓存操作与发送MQ，两者异常互不阻断
        TxUtils.afterCommitAsync(
                () -> {
                    try {
                        // 删缓存
                        valkeyTemplate.delete(CacheEnum.PRODUCT_DETAIL.getKey() + product.getId());
                    } catch (Exception e) {
                        log.error("delete valkey cache failed, productId={}", product.getId(), e);
                    }
                    try {
                        // 发mq
                        SyncOutbox outboxFromDb = syncOutboxMapper.getById(outbox.getId());
                        if (outboxFromDb != null) {
                            syncOutboxManager.batchSync(List.of(outboxFromDb));
                        }
                    } catch (Exception e) {
                        log.error("send outbox mq failed, outboxId={}", outbox.getId(), e);
                    }
                },
                (e -> log.error("async task failed", e))
        );
    }
}
