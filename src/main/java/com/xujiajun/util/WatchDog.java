package com.xujiajun.util;

import io.valkey.springframework.data.valkey.core.ValkeyTemplate;
import io.valkey.springframework.data.valkey.core.script.DefaultValkeyScript;
import io.valkey.springframework.data.valkey.core.script.ValkeyScript;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Slf4j
public class WatchDog {

    private static final ScheduledExecutorService WATCHDOG_THREADPOOL;

    private static final DefaultValkeyScript<Long> RENEW_SCRIPT;

    private static final ValkeyScript<Long> UNLOCK_SCRIPT;

    static {
        WATCHDOG_THREADPOOL = new ScheduledThreadPoolExecutor(
                5,
                new ThreadFactory() {

                    private final AtomicInteger counter = new AtomicInteger();

                    @Override
                    public Thread newThread(Runnable r) {
                        Thread thread = new Thread(r);
                        thread.setName("watch-dog-thread-" + counter.incrementAndGet());
                        thread.setDaemon(true);
                        thread.setUncaughtExceptionHandler((t, e) ->
                                log.error("watch-dog-thread-error, thread:{}", t.getName(), e));
                        return thread;
                    }
                },
                (r, executor) -> {
                    log.error("watch-dog-thread-rejected, task:{}", r.toString());
                    throw new RejectedExecutionException("watch-dog-thread-rejected");
                }
        );
        String renewLuaScript = """
                if redis.call('get', KEYS[1]) == ARGV[1] then
                    return redis.call('pexpire', KEYS[1], ARGV[2])
                else
                    return 0
                end
                """;
        RENEW_SCRIPT = new DefaultValkeyScript<>(renewLuaScript, Long.class);
        String unlockLuaScript = """
                if redis.call('get', KEYS[1]) == ARGV[1] then
                    return redis.call('del', KEYS[1])
                else
                    return 0
                end
                """;
        UNLOCK_SCRIPT = new DefaultValkeyScript<>(unlockLuaScript, Long.class);
    }

    @Autowired
    private ValkeyTemplate<String, Object> valkeyTemplate;

    public boolean executeWithDog(String lockKey, int leaseSecond, Runnable task) {
        // 加锁
        String lockValue = UUID.randomUUID().toString();
        Boolean locked = valkeyTemplate.opsForValue().setIfAbsent(lockKey, lockValue, Duration.ofSeconds(leaseSecond));
        if (locked == null || !locked) {
            return false;
        }
        int period = Math.max(leaseSecond / 3, 1);
        // 定时执行
        ScheduledFuture<?> watchDogFuture = WATCHDOG_THREADPOOL.scheduleAtFixedRate(() -> {
            try {
                Long ret = valkeyTemplate.execute(
                        RENEW_SCRIPT,
                        List.of(lockKey),
                        lockValue,
                        String.valueOf(leaseSecond * 1000)
                );
                if (ret == 0) {
                    log.error("watch-dog-renew-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
                } else {
                    log.info("watch-dog-renew-success, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
                }
            } catch (Exception e) {
                log.error("watch-dog-renew-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey, e);
            }
        }, period, period, TimeUnit.SECONDS);
        // 执行业务
        try {
            task.run();
        } catch (Exception e) {
            log.error("watch-dog-task-error, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey, e);
        } finally {
            // 停看门狗
            watchDogFuture.cancel(false);
            // 解锁
            Long ret = valkeyTemplate.execute(
                    UNLOCK_SCRIPT,
                    List.of(lockKey),
                    lockValue
            );
            if (ret == 0) {
                log.error("watch-dog-unlock-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
            } else {
                log.info("watch-dog-unlock-success, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
            }
        }
        return true;
    }

    @PreDestroy
    public void close() {
        WATCHDOG_THREADPOOL.shutdown();
        try {
            if (!WATCHDOG_THREADPOOL.awaitTermination(5, TimeUnit.SECONDS)) {
                WATCHDOG_THREADPOOL.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            WATCHDOG_THREADPOOL.shutdownNow();
        }
    }

}
