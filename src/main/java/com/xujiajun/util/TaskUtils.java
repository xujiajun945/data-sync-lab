package com.xujiajun.util;

import lombok.extern.slf4j.Slf4j;

import java.util.function.Consumer;

@Slf4j
public class TaskUtils {

    public static Runnable wrap(Runnable task, Consumer<Exception> fallback) {
        return () -> {
            try {
                task.run();
            } catch (Exception e) {
                log.error("Task execution failed", e);
                if (fallback != null) {
                    fallback.accept(e);
                }
            }
        };
    }
}
