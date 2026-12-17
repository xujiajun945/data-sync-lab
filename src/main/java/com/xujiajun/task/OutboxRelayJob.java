package com.xujiajun.task;

import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.model.constant.MQTopicEnum;
import com.xujiajun.model.constant.SyncOutboxStatusEnum;
import com.xujiajun.util.JsonUtils;
import com.xujiajun.util.ValkeyDistributedLock;
import lombok.extern.slf4j.Slf4j;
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
    private ValkeyDistributedLock valkeyDistributedLock;

    @Autowired
    private Producer producer;

    @Autowired
    private ClientServiceProvider serviceProvider;

    @Autowired
    private SyncOutboxMapper outboxMapper;

    @Scheduled(fixedDelay = 60000)
    public void run() {
        String lockKey = "lock:outbox:relay";
        valkeyDistributedLock.lockWithDog(lockKey, 10, () -> {
            log.info("schedule start");
            // 每秒取50条数据
            List<SyncOutbox> syncOutboxList = outboxMapper.schedulingList(50);
            // 发mq
            for (SyncOutbox syncOutbox : syncOutboxList) {
                Message message = serviceProvider.newMessageBuilder()
                        .setTopic(MQTopicEnum.PRODUCT_ES_SYNC.getTopic())
                        .setBody(JsonUtils.toJson(syncOutbox).getBytes(StandardCharsets.UTF_8))
                        .addProperty("productId", String.valueOf(syncOutbox.getAggregateId()))
                        .addProperty("version", String.valueOf(syncOutbox.getBizVersion()))
                        .setKeys("productId-" + syncOutbox.getAggregateId() + " version-" + syncOutbox.getBizVersion())
                        .build();
                try {
                    producer.send(message);
                    // 发送成功,更新status
                    SyncOutbox newOutbox = new SyncOutbox();
                    newOutbox.setId(syncOutbox.getId());
                    newOutbox.setStatus(SyncOutboxStatusEnum.SENT.getStatus());
                    outboxMapper.updateById(newOutbox);
                } catch (Exception e) {
                    log.error("send rocketMQ failed productId={}", syncOutbox.getAggregateId(), e);
                    // 发送失败更新retry_count
                    SyncOutbox newOutbox = getNewOutbox(syncOutbox, e);
                    outboxMapper.updateById(newOutbox);
                }
            }
        });
    }

    private static @NonNull SyncOutbox getNewOutbox(SyncOutbox syncOutbox, Exception e) {
        Integer retryCount = syncOutbox.getRetryCount();
        SyncOutbox newOutbox = new SyncOutbox();
        newOutbox.setId(syncOutbox.getId());
        int nextRetryCount = retryCount + 1;
        newOutbox.setRetryCount(nextRetryCount);
        if (nextRetryCount >= 5) {
            newOutbox.setStatus(SyncOutboxStatusEnum.DEAD.getStatus());
            newOutbox.setLastError(e.getMessage());
        } else {
            newOutbox.setStatus(SyncOutboxStatusEnum.FAILED.getStatus());
            // 指数退避
            LocalDateTime nextRetryTime = LocalDateTime.now().plusSeconds((long) Math.pow(2, nextRetryCount));
            newOutbox.setNextRetryTime(nextRetryTime);
        }
        return newOutbox;
    }
}
