package com.takoba.api.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String TRANSLATIONS = "translations";
    public static final String AUDIO = "audio";

    private static final Duration AUDIO_TTL = Duration.ofDays(7);

    @Bean
    public CacheManager cacheManager(AppProperties props) {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.setAllowNullValues(false);

        manager.registerCustomCache(TRANSLATIONS, Caffeine.newBuilder()
                .expireAfterWrite(props.cache().translationTtl())
                .maximumSize(props.cache().translationMax())
                .build());

        manager.registerCustomCache(AUDIO, Caffeine.newBuilder()
                .expireAfterWrite(AUDIO_TTL)
                .maximumSize(props.cache().audioMax())
                .build());

        return manager;
    }
}
