package com.xujiajun.util;

import io.valkey.springframework.data.valkey.core.StringValkeyTemplate;
import io.valkey.springframework.data.valkey.core.script.DefaultValkeyScript;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class WatchDog {

    private static final ScheduledThreadPoolExecutor WATCHDOG_THREADPOOL;

    private static final DefaultValkeyScript<Long> RENEW_SCRIPT;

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
        // 设置取消任务时移除任务
        // 这跟 ScheduledThreadPoolExecutor 底层的懒删除（Lazy Removal）设计有关：

        // 队列结构：它底层用了一个按触发时间排序的最小堆（DelayedWorkQueue），队头永远是最快要到点的任务。
        // 默认 cancel(false) 干了啥？
        // 为了极快（O(1)）且不跟工作线程抢队列锁，默认只把任务状态改成 CANCELLED，并不把它从堆里物理删掉！
        // 要一直等到原定触发时间到了（比如 10 秒后），这个任务浮到堆顶，工作线程取出来一看“哦，早就取消了”，才会顺手丢弃。
        // 在我们“分布式锁看门狗”场景下的隐患：
        // 假如接口 QPS 是 5000，每次加锁执行 10ms 就解锁并取消看门狗，而看门狗原本定在 10 秒后才触发；
        // 默认策略下，这 10 秒内队列里会活生生积压 5 万个已取消的 ScheduledFutureTask 僵尸对象（连同它们闭包引用的变量），白占堆内存、拉高 GC 压力。
        // 开了 setRemoveOnCancelPolicy(true) 之后：
        // 调 cancel() 时会立刻按堆内索引 heapIndex（O(log n)）把它从队列里当场物理摘除，立刻可以被 GC 回收。
        WATCHDOG_THREADPOOL.setRemoveOnCancelPolicy(true);
        RENEW_SCRIPT = new DefaultValkeyScript<>("""
                if (redis.call('hexists', KEYS[1], ARGV[1]) == 1) then
                    return redis.call('pexpire', KEYS[1], ARGV[2])
                end
                return 0
                """, Long.class);
    }

    private StringValkeyTemplate valkeyTemplate;
    private String lockKey;
    private String lockValue;
    private int leaseSecond;
    private volatile ScheduledFuture<?> watchDogFuture;
    private volatile boolean stopped = true;

    public WatchDog(String lockKey, String lockValue, int leaseSecond, StringValkeyTemplate valkeyTemplate) {
        this.lockKey = lockKey;
        this.lockValue = lockValue;
        this.leaseSecond = leaseSecond;
        this.valkeyTemplate = valkeyTemplate;
    }

    public void start() {
        stopped = false;
        int period = Math.max(leaseSecond / 3, 1);
        // 定时执行
        watchDogFuture = WATCHDOG_THREADPOOL.scheduleAtFixedRate(() -> {
            if (stopped) {
                cancel();
                return;
            }
            try {
                Long ret = valkeyTemplate.execute(
                        RENEW_SCRIPT,
                        List.of(lockKey),
                        lockValue,
                        String.valueOf(leaseSecond * 1000L)
                );
                if (Long.valueOf(1).equals(ret)) {
                    log.info("watch-dog-renew-success, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
                } else {
                    log.error("watch-dog-renew-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey);
                    // 续期失败,停看门狗避免无效空转
                    cancel();
                }
            } catch (Exception e) {
                log.error("watch-dog-renew-failed, threadName: {} lockKey:{}", Thread.currentThread().getName(), lockKey, e);
            }
        }, period, period, TimeUnit.SECONDS);
    }

    private void cancel() {
        if (watchDogFuture != null) {
            watchDogFuture.cancel(false);
        }
    }

    public void stop() {
        stopped = true;
        cancel();
    }

    public static void closePool() {
        WATCHDOG_THREADPOOL.shutdown();
        try {
            if (!WATCHDOG_THREADPOOL.awaitTermination(5, TimeUnit.SECONDS)) {
                WATCHDOG_THREADPOOL.shutdownNow();
            }
        } catch (InterruptedException e) {
            WATCHDOG_THREADPOOL.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

}
