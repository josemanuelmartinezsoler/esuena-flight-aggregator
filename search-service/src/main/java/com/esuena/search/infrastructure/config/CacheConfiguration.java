package com.esuena.search.infrastructure.config;

import com.esuena.search.infrastructure.cache.RedisSearchCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class CacheConfiguration {

    @Bean
    RedisSearchCache searchCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, SearchProperties properties) {
        return new RedisSearchCache(redisTemplate, objectMapper, properties.cache().timeToLive());
    }
}
