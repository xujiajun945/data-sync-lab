package com.xujiajun.task;

import com.xujiajun.dal.dao.SyncOutboxMapper;
import com.xujiajun.manager.MQProducerManager;
import com.xujiajun.manager.SyncOutboxManager;
import com.xujiajun.model.SyncOutbox;
import com.xujiajun.util.ValkeyDistributedLock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class OutboxRelayJob {

    @Autowired
    private ValkeyDistributedLock valkeyDistributedLock;

    @Autowired
    private SyncOutboxMapper outboxMapper;

    @Autowired
    private SyncOutboxManager outboxManager;

    @Autowired
    private MQProducerManager mqProducerManager;

    @Scheduled(fixedDelay = 60000)
    public void run() {
        String lockKey = "lock:outbox:relay";
        valkeyDistributedLock.lockWithDog(lockKey, 10, () -> {
            log.info("schedule start");
            // 每秒取50条数据
            List<SyncOutbox> syncOutboxList = outboxMapper.schedulingList(50);
            // 发mq
            outboxManager.batchSync(syncOutboxList);
        });
    }

}
