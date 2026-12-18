package com.xujiajun.util;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.function.Consumer;

public class TxUtils {

    private TxUtils() {
        throw new RuntimeException("util class can not be init!");
    }

    public static void afterCommit(Runnable action) {
        afterCommit(action, null);
    }

    public static void afterCommit(Runnable action, Consumer<Exception> fallback) {
        Runnable wrapper = TaskUtils.wrap(action, fallback);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    wrapper.run();
                }
            });
        } else {
            wrapper.run();
        }
    }

    public static void afterCommitAsync(Runnable action) {
        afterCommitAsync(action, null);
    }

    public static void afterCommitAsync(Runnable action, Consumer<Exception> fallback) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    AppThreadPoolUtils.execute(action, fallback);
                }
            });
        } else {
            AppThreadPoolUtils.execute(action, fallback);
        }
    }

}
