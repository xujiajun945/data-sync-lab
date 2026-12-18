package com.xujiajun.config;

import com.xujiajun.config.handler.AppThreadPoolExecutor;
import com.xujiajun.util.AppThreadPoolUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;

@EnableScheduling
@EnableAsync
@Slf4j
@Configuration
public class ThreadPoolConfiguration implements SchedulingConfigurer {

    @Bean(destroyMethod = "shutdown")
    public AppThreadPoolExecutor appThreadPoolExecutor() {
        return AppThreadPoolUtils.getExecutor();
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        ScheduledExecutorService executorService = new ScheduledThreadPoolExecutor(
                20,
                AppThreadPoolUtils.buildThreadFactory("app-scheduled-thread-pool-"),
                (r, executor) -> log.error("Scheduled thread pool rejected execution")
        );
        taskRegistrar.setScheduler(executorService);
    }

}
