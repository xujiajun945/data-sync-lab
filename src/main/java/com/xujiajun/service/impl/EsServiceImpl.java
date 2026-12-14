package com.xujiajun.service.impl;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.Result;
import co.elastic.clients.elasticsearch._types.VersionType;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.model.ProductEsDoc;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.service.EsService;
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
    private ElasticsearchClient esClient;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private SyncOutboxMapper syncOutboxMapper;

    @Override
    public void mockAndTestUpsertWithExternalVersion(Long id, Long version, BigDecimal price) {
        ProductEsDoc esDoc = new ProductEsDoc();
        esDoc.setId(id);
        esDoc.setVersion(version);
        esDoc.setPrice(price);

        try {
            IndexResponse indexResponse = esClient.index(builder -> builder
                    .index("mall_product")
                    .id(String.valueOf(esDoc.getId()))
                    .version(esDoc.getVersion())
                    .versionType(VersionType.External)
                    .document(esDoc)
            );
            Result result = indexResponse.result();
            String s = result.jsonValue();
            log.info(s);
        } catch (IOException | ElasticsearchException e) {
            throw new RuntimeException(e);
        }
    }

    @Transactional(rollbackFor = Exception.class,
            propagation = Propagation.REQUIRED, isolation = Isolation.REPEATABLE_READ)
    @Override
    public void updatePrice(Long productId, BigDecimal newPrice) {
        productMapper.updatePriceByVersion(productId, newPrice);
        ProductEsDoc product = productMapper.getById(productId);
        // 写入本地消息表
        SyncOutbox outbox = new SyncOutbox();
        outbox.setAggregateId(product.getId());
        outbox.setOpType("UPSERT");
        outbox.setBizVersion(product.getVersion());
        outbox.setStatus("NEW");
        outbox.setNextRetryTime(LocalDateTime.now());
        syncOutboxMapper.insert(outbox);
        // 确认事务提交后执行缓存操作

    }
}
