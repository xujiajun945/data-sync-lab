package com.xujiajun.mq;

import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.model.Product;
import com.xujiajun.model.constant.CacheEnum;
import com.xujiajun.model.constant.MQTopicEnum;
import com.xujiajun.model.doc.ProductDoc;
import com.xujiajun.model.util.CanalData;
import com.xujiajun.model.util.EsBatchResult;
import com.xujiajun.model.util.IdRow;
import com.xujiajun.util.JsonUtils;
import com.xujiajun.util.ThreadPoolUtils;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.apis.ClientConfiguration;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.consumer.ConsumeResult;
import org.apache.rocketmq.client.apis.consumer.FilterExpression;
import org.apache.rocketmq.client.apis.consumer.PushConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * {
 *   "database": "data_sync_lab",
 *   "table": "t_product",
 *   "type": "UPDATE",
 *   "isDdl": false,
 *   "data": [
 *     { "id": "1001", "price": "1888.00", "version": "19", "..." : "..." }
 *   ]
 * }
 */
@Slf4j
@Component
public class CanalProductConsumer {

    @Autowired
    private ClientServiceProvider serviceProvider;

    @Autowired
    private ClientConfiguration configuration;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private EsManager esManager;

    @Autowired
    private ValkeyTemplate<String, Object> valkeyTemplate;

    private PushConsumer pushConsumer;

    @PostConstruct
    public void consumer() {
        try {
            pushConsumer = serviceProvider.newPushConsumerBuilder()
                    .setClientConfiguration(configuration)
                    .setConsumerGroup(MQTopicEnum.CANAL_PRODUCT.getGroup())
                    .setSubscriptionExpressions(Map.of(MQTopicEnum.CANAL_PRODUCT.getTopic(), FilterExpression.SUB_ALL))
                    .setMessageListener(messageView -> {
                        ByteBuffer body = messageView.getBody();
                        byte[] bytes = new byte[body.remaining()];
                        body.get(bytes);
                        String json = new String(bytes, StandardCharsets.UTF_8);
                        log.debug("canal send product message: {}", json);
                        CanalData<IdRow> canalData = JsonUtils.parse(json, CanalData.class, IdRow.class);
                        if (canalData.getIsDdl() || canalData.getData() == null || canalData.getData().isEmpty()) {
                            return ConsumeResult.SUCCESS;
                        }
                        List<Long> productIds = canalData.getData()
                                .stream()
                                .map(IdRow::getId)
                                .distinct()
                                .collect(Collectors.toCollection(ArrayList::new));
                        // 回查mysql
                        List<Product> productList = productMapper.listByIds(productIds);
                        List<Long> idsInDB = new ArrayList<>();
                        List<ProductDoc> productDocs = new ArrayList<>();
                        for (Product product : productList) {
                            ProductDoc productDoc = esManager.transport(product);
                            productDocs.add(productDoc);
                            idsInDB.add(product.getId());
                        }
                        if (!productDocs.isEmpty()) {
                            // 批量更新es
                            try {
                                EsBatchResult batchUpdate = esManager.batchUpdate(productDocs);
                                log.info("canal product update es result: {}", batchUpdate);
                            } catch (IOException e) {
                                log.error("canal product update es error", e);
                                return ConsumeResult.FAILURE;
                            }
                        }
                        // 不存在的ids集合
                        List<Long> missingIds = new ArrayList<>(productIds);
                        missingIds.removeAll(idsInDB);
                        if (!missingIds.isEmpty()) {
                            try {
                                EsBatchResult batchDelete = esManager.batchDelete(missingIds);
                                log.info("canal product delete es result: {}", batchDelete);
                            } catch (IOException e) {
                                log.error("canal product delete es error", e);
                                return ConsumeResult.FAILURE;
                            }
                        }
                        // 删valkey
                        List<String> deleteCacheKeys = productIds
                                .stream()
                                .map(id -> CacheEnum.PRODUCT_DETAIL.getKey() + id)
                                .toList();
                        ThreadPoolUtils.execute(
                                () -> valkeyTemplate.delete(deleteCacheKeys),
                                e -> log.error("canal product delete es success then delete valkey error", e)
                        );
                        return ConsumeResult.SUCCESS;
                    })
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("error occurs when starting CanalProductConsumer", e);
        }
    }

    @PreDestroy
    private void destroy() throws IOException {
        if (pushConsumer != null) {
            log.info("closing CanalProductConsumer");
            pushConsumer.close();
        }
    }
}
