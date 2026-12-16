package com.xujiajun.config.handler;

import com.xujiajun.util.TaskUtils;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.Consumer;

public class AppThreadPoolExecutor implements Executor {

    private final ThreadPoolExecutor executor;

    public AppThreadPoolExecutor(ThreadPoolExecutor executor) {
        this.executor = executor;
    }

    @Override
    public void execute(Runnable task) {
        execute(task, null);
    }

    public void execute(Runnable task, Consumer<Exception> failCallback) {
        Runnable wrap = TaskUtils.wrap(task, failCallback);
        executor.execute(wrap);
    }

    public void shutdown() {
        executor.shutdown();
    }
}
