package com.tenant.ecommerce.product.config;

import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.tenant.ecommerce.common.exception.LockAcquisitionException;
import java.util.concurrent.TimeUnit;

@Configuration
public class RedissonLockConfig {

    public static final long LOCK_WAIT_TIME = 3;
    public static final long LOCK_LEASE_TIME = 10;

    @Bean
    public RedissonLockHelper redissonLockHelper(RedissonClient redissonClient) {
        return new RedissonLockHelper(redissonClient);
    }

    public static class RedissonLockHelper {

        private final RedissonClient redissonClient;

        public RedissonLockHelper(RedissonClient redissonClient) {
            this.redissonClient = redissonClient;
        }

        /**
         * Execute a task under a distributed lock.
         *
         * @param lockKey  the Redis lock key
         * @param task     the task to execute
         * @param <T>      the return type
         * @return the result of the task
         */
        public <T> T executeWithLock(String lockKey, LockTask<T> task) {
            var lock = redissonClient.getLock(lockKey);
            try {
                boolean acquired = lock.tryLock(LOCK_WAIT_TIME, LOCK_LEASE_TIME, TimeUnit.SECONDS);
                if (!acquired) {
                    throw new com.tenant.ecommerce.common.exception.LockAcquisitionException(
                            "Failed to acquire lock: " + lockKey);
                }
                return task.execute();
            } catch (LockAcquisitionException e) {
                throw e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LockAcquisitionException(
                        "Lock acquisition interrupted: " + lockKey);
            } finally {
                if (lock.isHeldByCurrentThread()) {
                    lock.unlock();
                }
            }
        }

        @FunctionalInterface
        public interface LockTask<T> {
            T execute();
        }
    }
}
