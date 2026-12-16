package com.xujiajun.util;

import com.xujiajun.model.constant.GlobalConstant;
import com.xujiajun.model.util.LockResult;
import io.valkey.springframework.data.valkey.core.StringValkeyTemplate;
import io.valkey.springframework.data.valkey.core.script.DefaultValkeyScript;
import io.valkey.springframework.data.valkey.core.script.ValkeyScript;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Supplier;

@Component
@Slf4j
public class ValkeyDistributedLock {

    private static final ValkeyScript<Long> LOCK_SCRIPT = new DefaultValkeyScript<>( """
            -- 锁不存在，或者就是当前线程自己持有的 → 重入次数 +1 并刷新租期
            if (redis.call('exists', KEYS[1]) == 0) or (redis.call('hexists', KEYS[1], ARGV[1]) == 1) then
                local count = redis.call('hincrby', KEYS[1], ARGV[1], 1)
                redis.call('pexpire', KEYS[1], ARGV[2])
                return count
            end
            -- 锁正被别的线程持有 → 抢锁失败返回 0
            return 0
            """, Long.class);

    private static final ValkeyScript<Long> UNLOCK_SCRIPT = new DefaultValkeyScript<>("""
            -- 不是我的锁，直接返回 0
                if (redis.call('hexists', KEYS[1], ARGV[1]) == 0) then
                    return 0
                end
                -- 重入次数 -1
                local counter = redis.call('hincrby', KEYS[1], ARGV[1], -1)
                if (counter > 0) then
                    -- 外层还没退出，不能删锁，顺手刷新租期，返回 1
                    redis.call('pexpire', KEYS[1], ARGV[2])
                    return 1
                else
                    -- 彻底归零，删除整把锁，返回 2
                    redis.call('del', KEYS[1])
                    return 2
                end
            """, Long.class);

    @Autowired
    private StringValkeyTemplate valkeyTemplate;

    public <T> LockResult<T> tryLockWithDog(String lockKey, int leaseSecond, Supplier<T> supplier) {
        if (leaseSecond <= 0) {
            throw new IllegalArgumentException("leaseSecond must be > 0");
        }
        // 加锁
        String field = GlobalConstant.INSTANCE_ID + ":" + Thread.currentThread().threadId();
        Long count = tryLock(lockKey, field, leaseSecond);
        if (count == null || count == 0) {
            return LockResult.tryLockFail();
        }
        // 只有最外层 (count == 1) 才创建局部 dog，内层重入 dog 为 null
        WatchDog dog = (count == 1L) ? new WatchDog(lockKey, field, leaseSecond, valkeyTemplate) : null;
        try {
            if (dog != null) {
                // 只有首次加锁才启动看门狗
                dog.start();
            }
            T bizResult = supplier.get();
            return new LockResult<>(true, bizResult);
        } finally {
            if (dog != null) {
                dog.stop();
            }
            releaseLock(lockKey, field, leaseSecond);
        }
    }

    public boolean tryLockWithDog(String lockKey, int leaseSecond, Runnable task) {
        return tryLockWithDog(lockKey, leaseSecond, () -> {task.run(); return null;}).isLocked();
    }

    private Long tryLock(String lockKey, String field, int leaseSecond) {
        return valkeyTemplate.execute(
                LOCK_SCRIPT,
                List.of(lockKey),
                field,
                String.valueOf(leaseSecond * 1000L)
        );
    }

    private void releaseLock(String lockKey, String lockValue, int leaseSecond) {
        try {
            // 解锁
            Long ret = valkeyTemplate.execute(
                    UNLOCK_SCRIPT,
                    List.of(lockKey),
                    lockValue,
                    String.valueOf(leaseSecond * 1000L)
            );
            if (Long.valueOf(1).equals(ret)) {
                log.info("reentrant lock count -1, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
            } else if (Long.valueOf(2).equals(ret)) {
                log.info("reentrant lock unlock success");
            } else {
                log.error("watch-dog-unlock-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
            }
        } catch (Exception e) {
            log.error("watch-dog-unlock-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey, e);
        }
    }

    @PreDestroy
    public void closeWatchDogPool() {
        WatchDog.closePool();
    }
}
