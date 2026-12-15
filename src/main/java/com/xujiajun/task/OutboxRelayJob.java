package com.xujiajun.task;

import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.apis.ClientException;
import org.apache.rocketmq.client.apis.ClientServiceProvider;
import org.apache.rocketmq.client.apis.message.Message;
import org.apache.rocketmq.client.apis.producer.Producer;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class OutboxRelayJob {

    @Autowired
    private Producer producer;

    @Autowired
    private ClientServiceProvider serviceProvider;

    @Autowired
    private SyncOutboxMapper outboxMapper;

    @Scheduled(fixedDelay = 1000)
    public void run() {
        // 每秒取50条数据
        List<SyncOutbox> syncOutboxList = outboxMapper.SchedulingList(50);
        // 发mq
        for (SyncOutbox syncOutbox : syncOutboxList) {
            Message message = serviceProvider.newMessageBuilder()
                    .setTopic("product_es_sync_topic")
                    .setBody(JsonUtils.toJson(syncOutbox).getBytes(StandardCharsets.UTF_8))
                    .addProperty("productId", String.valueOf(syncOutbox.getAggregateId()))
                    .addProperty("version", String.valueOf(syncOutbox.getBizVersion()))
                    .setKeys("productId={" + syncOutbox.getAggregateId() + "} version={" + syncOutbox.getBizVersion() + "}")
                    .build();
            try {
                producer.send(message);
                // 发送成功,更新status
                SyncOutbox newOutbox = new SyncOutbox();
                newOutbox.setId(syncOutbox.getId());
                newOutbox.setStatus("SENT");
                outboxMapper.updateById(newOutbox);
            } catch (ClientException e) {
                log.error("send rocketmq failed productId={}", syncOutbox.getAggregateId());
                // 发送失败更新retry_count
                SyncOutbox newOutbox = getNewOutbox(syncOutbox);
                outboxMapper.updateById(newOutbox);
            }
        }
    }

    private static @NonNull SyncOutbox getNewOutbox(SyncOutbox syncOutbox) {
        Integer retryCount = syncOutbox.getRetryCount();
        SyncOutbox newOutbox = new SyncOutbox();
        newOutbox.setId(syncOutbox.getId());
        newOutbox.setRetryCount(retryCount + 1);
        if (retryCount >= 5) {
            newOutbox.setStatus("DEAD");
            newOutbox.setLastError("人工告警兜底");
        } else {
            newOutbox.setStatus("FAILED");
            LocalDateTime lastRetryTime = syncOutbox.getNextRetryTime();
            // 指数退避
            LocalDateTime nextRetryTime = lastRetryTime.plusSeconds((long) Math.pow(2, retryCount));
            newOutbox.setNextRetryTime(nextRetryTime);
        }
        return newOutbox;
    }
}
