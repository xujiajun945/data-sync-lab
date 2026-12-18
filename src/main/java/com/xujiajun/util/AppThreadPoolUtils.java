package com.xujiajun.util;

import com.xujiajun.config.handler.AppThreadPoolExecutor;
import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

@Slf4j
public class AppThreadPoolUtils {

    private static final AppThreadPoolExecutor EXECUTOR;

    static {
        ThreadPoolExecutor threadPoolExecutor = new ThreadPoolExecutor(
                50,
                100,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(50),
                buildThreadFactory("app-thread-pool-"),
                (r, executor) -> log.error("Thread pool rejected execution")
        );
        EXECUTOR = new AppThreadPoolExecutor(threadPoolExecutor);
    }

    public static AppThreadPoolExecutor getExecutor() {
        return EXECUTOR;
    }

    public static void execute(Runnable task) {
        EXECUTOR.execute(task);
    }

    public static void execute(Runnable task, Consumer<Exception> failCallback) {
        EXECUTOR.execute(task, failCallback);
    }

    public static ThreadFactory buildThreadFactory(String namePrefix) {
        return new ThreadFactory() {

            private final AtomicInteger count = new AtomicInteger(0);

            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r);
                thread.setName(namePrefix + "-" + count.getAndIncrement());
                thread.setDaemon(false);
                thread.setUncaughtExceptionHandler((t, e) ->
                        log.error("Thread {} threw an exception", t.getName(), e));
                return thread;
            }
        };
    }
}
