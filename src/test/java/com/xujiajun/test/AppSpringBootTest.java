package com.xujiajun.test;

import com.xujiajun.util.ValkeyDistributedLock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@ActiveProfiles(value = "test")
@SpringBootTest
public class AppSpringBootTest {

    @Autowired
    private ValkeyDistributedLock distributedLock;

    @Test
    public void watchDogTest() {
        String lockKey = "lock:test:watchdog";
        distributedLock.lockWithDog(lockKey, 6, () -> {
            try {
                TimeUnit.SECONDS.sleep(11);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test
    public void reentrantLockTest() {
        distributedLock.lockWithDog("lock:test:reentrant", 6, () -> {
            // 外层进入：此时 Valkey Hash 计数 = 1
            try {
                distributedLock.lockWithDog("lock:test:reentrant", 6, () -> {
                    try {
                        TimeUnit.SECONDS.sleep(10);
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                    // 内层重入：此时 Valkey Hash 计数 = 2（可在这里断言 HGET == "2"）
                    throw new RuntimeException("模拟内层业务异常");
                });
            } catch (RuntimeException ignored) {}
            // 内层已退出（计数回到 1），外层继续睡 8 秒验证外层看门狗还活着！
            try {
                TimeUnit.SECONDS.sleep(10);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
    }

    @Test
    public void nestedKeyTest() {
        distributedLock.lockWithDog("lock:test:nested:outer", 6, () -> {
            distributedLock.lockWithDog("lock:test:nested:inner", 6, () -> {
                try {
                    TimeUnit.SECONDS.sleep(30);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            });
        });
    }

    @Test
    public void concurrentTest() throws InterruptedException {
        CountDownLatch count = new CountDownLatch(5);
        for (int i = 0; i < 5; i++) {
            Thread thread = new Thread(() -> {
                count.countDown();
                try {
                    count.await();
                    distributedLock.lockWithDog("lock:test:concurrent", 6, () -> {
                        System.out.println(Thread.currentThread().getName() + " get lock");
                        System.out.println(Thread.currentThread().threadId());
                        try {
                            TimeUnit.SECONDS.sleep(10);
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        }
                    });
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }, "t-" + i);
            thread.start();
        }
        Thread.sleep(30000);
    }
}
