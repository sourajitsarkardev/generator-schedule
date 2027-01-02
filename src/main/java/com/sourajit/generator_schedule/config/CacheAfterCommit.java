package com.sourajit.generator_schedule.config;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class CacheAfterCommit {

    private final CacheManager cacheManager;

    public CacheAfterCommit(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    public void put(String cacheName, Object key, Object value) {
        runAfterCommit(() -> {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null)
                cache.put(key, value);
        });
    }

    public void evict(String cacheName, Object key) {
        runAfterCommit(() -> {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null)
                cache.evict(key);
        });
    }

    public void evictAll(String cacheName) {
        runAfterCommit(() -> {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null)
                cache.clear();
        });
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            // no transaction (for example a plain unit test): run immediately
            action.run();
        }
    }
}