package com.xujiajun.manager;

import com.xujiajun.model.SyncOutbox;
import com.xujiajun.model.constant.MQTopicEnum;
import com.xujiajun.model.util.MQException;
import com.xujiajun.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.message.Message;
import org.apache.rocketmq.client.apis.producer.Producer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
public class MQProducerManager {

    @Autowired
    private Producer producer;

    @Autowired
    private ClientServiceProvider serviceProvider;

    public void sendProductAsyncMsg(SyncOutbox syncOutbox) {
        // 发mq
        Message message = serviceProvider.newMessageBuilder()
                .setTopic(MQTopicEnum.PRODUCT_ES_SYNC.getTopic())
                .setBody(JsonUtils.toJson(syncOutbox).getBytes(StandardCharsets.UTF_8))
                .addProperty("productId", String.valueOf(syncOutbox.getAggregateId()))
                .addProperty("version", String.valueOf(syncOutbox.getBizVersion()))
                .setKeys("productId-" + syncOutbox.getAggregateId() + " version-" + syncOutbox.getBizVersion())
                .build();
        try {
            producer.send(message);
        } catch (Exception e) {
            log.error("send rocketMQ failed productId={}", syncOutbox.getAggregateId(), e);
            throw new MQException("send rocketMQ failed", e);
        }
    }
}
