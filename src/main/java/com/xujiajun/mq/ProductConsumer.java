package com.xujiajun.mq;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.model.Product;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.model.constant.MQTopicEnum;
import com.xujiajun.util.JsonUtils;
import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.apis.ClientConfiguration;
import org.apache.rocketmq.client.apis.ClientException;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.consumer.ConsumeResult;
import org.apache.rocketmq.client.apis.consumer.FilterExpression;
import org.apache.rocketmq.client.apis.consumer.PushConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Component
public class ProductConsumer {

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
                    .setConsumerGroup(MQTopicEnum.PRODUCT_ES_SYNC.getGroup())
                    .setSubscriptionExpressions(Map.of(MQTopicEnum.PRODUCT_ES_SYNC.getTopic(), FilterExpression.SUB_ALL))
                    .setMessageListener(messageView -> {
                        ByteBuffer body = messageView.getBody();
                        byte[] bytes = new byte[body.remaining()];
                        body.get(bytes);
                        String json = new String(bytes, StandardCharsets.UTF_8);
                        SyncOutbox syncOutbox = JsonUtils.parseObject(json, SyncOutbox.class);
                        Long productId = syncOutbox.getAggregateId();
                        // 回查mysql
                        Product product = productMapper.getById(productId);
                        try {
                            if (product == null) {
                                esManager.deleteProduct(productId);
                            } else {
                                esManager.updateProduct(product);
                            }
                        } catch (IOException e) {
                            log.error("es update failure, productId={}", productId, e);
                            return ConsumeResult.FAILURE;
                        } catch (ElasticsearchException e) {
                            if (e.status() != 409) {
                                log.error("es update failure, productId={}", productId, e);
                                return ConsumeResult.FAILURE;
                            }
                            log.warn("es update failure because of conflict(409), productId={}", productId);
                        }
                        try {
                            // 复删valkey
                            Boolean deleted = valkeyTemplate.delete("product:detail:" + productId);
                            log.info("re deleted valkey status={} key={}", deleted, productId);
                        } catch (Exception e) {
                            log.warn("delete valkey cache failed productId={}", productId, e);
                        }
                        return ConsumeResult.SUCCESS;
                    })
                    .build();
        } catch (ClientException e) {
            throw new RuntimeException(e);
        }
    }

    @PreDestroy
    public void destroy() throws IOException {
        if (pushConsumer != null) {
            log.info("closing push consumer");
            pushConsumer.close();
        }
    }
}
