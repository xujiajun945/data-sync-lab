package com.xujiajun.model.constant;

import lombok.Getter;

import java.time.Duration;

@Getter
public enum CacheEnum {

    PRODUCT_DETAIL("product:detail:", Duration.ofMinutes(10L), Duration.ofSeconds(60L)),
    PRODUCT_REALTIME("product:realtime:", Duration.ofMinutes(10L), Duration.ofSeconds(60L));

    private final String key;
    private final Duration cacheExpire;
    private final Duration shortCacheExpire;

    CacheEnum(String key, Duration cacheExpire, Duration shortCacheExpire) {
        this.key = key;
        this.cacheExpire = cacheExpire;
        this.shortCacheExpire = shortCacheExpire;
    }
}
