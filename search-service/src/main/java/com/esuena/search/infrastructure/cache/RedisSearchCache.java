package com.esuena.search.infrastructure.cache;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.domain.port.SearchCache;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Optional;

// TTL 60 s is the safety net if an invalidation event is lost; worst case a price is up to 60 s stale.
// Never throws: any Redis failure is logged and treated as a miss, so search keeps working from Postgres.
public final class RedisSearchCache implements SearchCache {

    private static final Logger log = LoggerFactory.getLogger(RedisSearchCache.class);

    private static final long INITIAL_VERSION = 0;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ObjectReader cachedPageReader;
    private final Duration timeToLive;
    private final SearchCacheKeys cacheKeys = new SearchCacheKeys();
    private final CachedSearchPageMapper pageMapper = new CachedSearchPageMapper();

    public RedisSearchCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper, Duration timeToLive) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.cachedPageReader = objectMapper
                .readerFor(CachedSearchPage.class)
                .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        this.timeToLive = timeToLive;
    }

    @Override
    public Optional<SearchPage> find(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        try {
            String pageKey = cacheKeys.pageKey(currentVersion(), criteria, afterCursor);
            String cachedJson = redisTemplate.opsForValue().get(pageKey);
            if (cachedJson == null) {
                return Optional.empty();
            }
            CachedSearchPage cachedPage = cachedPageReader.readValue(cachedJson);
            return Optional.of(pageMapper.fromCached(cachedPage));
        } catch (Exception cacheFailure) {
            log.warn("Could not read the search cache; going straight to Postgres: {}", cacheFailure.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public void store(SearchCriteria criteria, Optional<PageCursor> afterCursor, SearchPage page) {
        try {
            String pageKey = cacheKeys.pageKey(currentVersion(), criteria, afterCursor);
            String pageJson = objectMapper.writeValueAsString(pageMapper.toCached(page));
            redisTemplate.opsForValue().set(pageKey, pageJson, timeToLive);
        } catch (Exception cacheFailure) {
            log.warn("Could not store the search in the cache (the response is not affected): {}", cacheFailure.getMessage());
        }
    }

    @Override
    public void invalidateAll() {
        try {
            Long newVersion = redisTemplate.opsForValue().increment(SearchCacheKeys.VERSION_KEY);
            log.info("Search cache version bumped to {}", newVersion);
        } catch (Exception cacheFailure) {
            log.warn("Could not invalidate the cache; old entries will expire by TTL ({}): {}",
                    timeToLive, cacheFailure.getMessage());
        }
    }

    private long currentVersion() {
        String storedVersion = redisTemplate.opsForValue().get(SearchCacheKeys.VERSION_KEY);
        if (storedVersion == null) {
            return INITIAL_VERSION;
        }
        return Long.parseLong(storedVersion);
    }
}
