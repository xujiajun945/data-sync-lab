package com.xujiajun.manager;

import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.model.constant.SyncOutboxStatusEnum;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class SyncOutboxManager {

    @Autowired
    private SyncOutboxMapper outboxMapper;

    @Autowired
    private MQProducerManager mqProducerManager;

    public void batchSync(List<SyncOutbox> syncOutboxList) {
        // 发mq
        for (SyncOutbox syncOutbox : syncOutboxList) {
            try {
                mqProducerManager.sendProductAsyncMsg(syncOutbox);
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
    }

    private static @NonNull SyncOutbox getNewOutbox(SyncOutbox syncOutbox, Exception e) {
        int retryCount = syncOutbox.getRetryCount() == null ? 0 : syncOutbox.getRetryCount();
        SyncOutbox newOutbox = new SyncOutbox();
        newOutbox.setId(syncOutbox.getId());
        int nextRetryCount = retryCount + 1;
        newOutbox.setRetryCount(nextRetryCount);
        String errMsg = e.getMessage();
        if (errMsg != null && errMsg.length() > 500) {
            errMsg = errMsg.substring(0, 500);
        }
        newOutbox.setLastError(errMsg);
        if (nextRetryCount >= 5) {
            newOutbox.setStatus(SyncOutboxStatusEnum.DEAD.getStatus());
        } else {
            newOutbox.setStatus(SyncOutboxStatusEnum.FAILED.getStatus());
            // 指数退避
            LocalDateTime nextRetryTime = LocalDateTime.now().plusSeconds((long) Math.pow(2, nextRetryCount));
            newOutbox.setNextRetryTime(nextRetryTime);
        }
        return newOutbox;
    }
}
