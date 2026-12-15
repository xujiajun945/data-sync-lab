package com.xujiajun.mq;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import com.xujiajun.dal.dao.ProductMapper;
import com.xujiajun.manager.EsManager;
import com.xujiajun.model.ProductEsDoc;
import com.xujiajun.model.SyncOutbox;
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
import org.apache.rocketmq.client.apis.consumer.MessageListener;
import org.apache.rocketmq.client.apis.consumer.PushConsumer;
import org.apache.rocketmq.client.apis.message.MessageView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.ByteBuffer;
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
                    .setConsumerGroup("product_es_sync_group")
                    .setSubscriptionExpressions(Map.of("product_es_sync_topic", FilterExpression.SUB_ALL))
                    .setMessageListener(new MessageListener() {
                        @Override
                        public ConsumeResult consume(MessageView messageView) {
                            ByteBuffer body = messageView.getBody();
                            byte[] bytes = new byte[body.remaining()];
                            body.get(bytes);
                            String json = new String(bytes);
                            SyncOutbox syncOutbox = JsonUtils.parseObject(json, SyncOutbox.class);
                            Long productId = syncOutbox.getAggregateId();
                            // 回查mysql
                            ProductEsDoc product = productMapper.getById(productId);
                            try {
                                if (product == null) {
                                    esManager.deleteProduct(productId);
                                } else {
                                    esManager.updateProduct(product);
                                }
                            } catch (IOException e) {
                                return ConsumeResult.FAILURE;
                            } catch (ElasticsearchException e) {
                                if (e.status() != 409) {
                                    return ConsumeResult.FAILURE;
                                }
                            }
                            // 复删valkey
                            valkeyTemplate.delete("product:detail:" + productId);
                            return ConsumeResult.SUCCESS;
                        }
                    })
                    .build();
        } catch (ClientException e) {
            throw new RuntimeException(e);
        }
    }

    @PreDestroy
    public void destroy() throws IOException {
        if (pushConsumer != null) {
            pushConsumer.close();
        }
    }
}
