package com.xujiajun.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.function.Consumer;

@Slf4j
public class TxUtils {

    private TxUtils() {
        throw new RuntimeException("util class can not be init!");
    }

    public static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    public static void afterCommit(Runnable action, Consumer<Exception> fallback) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    run(action, fallback);
                }
            });
        } else {
            run(action, fallback);
        }
    }

    private static void run(Runnable action, Consumer<Exception> fallback) {
        try {
            action.run();
        } catch (Exception e) {
            log.error("run task failed !! fallback");
            fallback.accept(e);
        }
    }
}
