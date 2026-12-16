package com.xujiajun.config;

import com.xujiajun.config.handler.AppThreadPoolExecutor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@EnableScheduling
@EnableAsync
@Slf4j
@Configuration
public class ThreadPoolConfiguration implements SchedulingConfigurer {

    @Bean(destroyMethod = "shutdown")
    public AppThreadPoolExecutor appThreadPoolExecutor() {
        ThreadPoolExecutor threadPoolExecutor = new ThreadPoolExecutor(
                50,
                100,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(50),
                buildThreadFactory("app-thread-pool-"),
                (r, executor) -> log.error("Thread pool rejected execution")
        );
        return new AppThreadPoolExecutor(threadPoolExecutor);
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        ScheduledExecutorService executorService = new ScheduledThreadPoolExecutor(
                20,
                buildThreadFactory("app-scheduled-thread-pool-"),
                (r, executor) -> log.error("Scheduled thread pool rejected execution")
        );
        taskRegistrar.setScheduler(executorService);
    }

    private ThreadFactory buildThreadFactory(String namePrefix) {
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
