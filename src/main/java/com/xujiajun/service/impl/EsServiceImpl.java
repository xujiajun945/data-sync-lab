package com.xujiajun.service.impl;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.model.Product;
import com.xujiajun.model.SyncOutbox;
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

    @Override
    public void mockAndTestUpsertWithExternalVersion(Long id, Long version, BigDecimal price) {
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
        outbox.setNextRetryTime(LocalDateTime.now());
        syncOutboxMapper.insert(outbox);
        // 确认事务提交后执行缓存操作
        TxUtils.afterCommit(
                () -> valkeyTemplate.delete("product:detail:" + product.getId()),
                (e -> log.error("delete valkey cache failed productId={}", product.getId(), e))
        );
    }
}
