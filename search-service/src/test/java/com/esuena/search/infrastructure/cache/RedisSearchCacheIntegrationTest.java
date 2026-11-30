package com.esuena.search.infrastructure.cache;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.testsupport.RedisTestConnections;
import com.esuena.search.testsupport.TestItineraries;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class RedisSearchCacheIntegrationTest {

    private static final Duration TIME_TO_LIVE = Duration.ofSeconds(60);

    @Container
    private static final GenericContainer<?> redis = RedisTestConnections.newRedisContainer();

    private LettuceConnectionFactory connectionFactory;
    private StringRedisTemplate redisTemplate;
    private RedisSearchCache searchCache;

    @BeforeEach
    void startWithAnEmptyRedis() {
        connectionFactory = RedisTestConnections.connectTo(redis);
        redisTemplate = new StringRedisTemplate(connectionFactory);
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
        searchCache = new RedisSearchCache(redisTemplate, new ObjectMapper(), TIME_TO_LIVE);
    }

    @AfterEach
    void closeConnection() {
        connectionFactory.destroy();
    }

    @Test
    void returnsExactlyThePageThatWasStored() {
        // given
        SearchCriteria criteria = new SearchCriteria("MAD", "CDG", null, null, 2);
        ItinerarySummary first = TestItineraries.directMadridToParis(1, "79.80");
        ItinerarySummary second = TestItineraries.directMadridToParis(2, "84.00");
        SearchPage page = new SearchPage(List.of(first, second), PageCursor.after(second));

        // when
        searchCache.store(criteria, Optional.empty(), page);
        Optional<SearchPage> cachedPage = searchCache.find(criteria, Optional.empty());

        // then
        assertThat(cachedPage).contains(page);
    }

    @Test
    void findsNothingForASearchThatWasNeverStored() {
        // when
        Optional<SearchPage> cachedPage = searchCache.find(SearchCriteria.withoutFilters(20), Optional.empty());

        // then
        assertThat(cachedPage).isEmpty();
    }

    @Test
    void stopsReturningOldPagesAfterAnIngestionInvalidatesTheCache() {
        // given
        SearchCriteria criteria = SearchCriteria.withoutFilters(20);
        searchCache.store(criteria, Optional.empty(), TestItineraries.lastPageWith(TestItineraries.directMadridToParis(1, "99.00")));

        // when
        searchCache.invalidateAll();

        // then
        assertThat(searchCache.find(criteria, Optional.empty())).isEmpty();
        assertThat(redisTemplate.opsForValue().get(SearchCacheKeys.VERSION_KEY)).isEqualTo("1");
    }

    @Test
    void storesEveryPageWithAnExpirationOfSixtySeconds() {
        // given
        searchCache.store(SearchCriteria.withoutFilters(20), Optional.empty(),
                TestItineraries.lastPageWith(TestItineraries.directMadridToParis(1, "99.00")));

        // when
        Set<String> pageKeys = redisTemplate.keys("search:v0:*");

        // then
        assertThat(pageKeys).hasSize(1);
        Long secondsToLive = redisTemplate.getExpire(pageKeys.iterator().next());
        assertThat(secondsToLive).isBetween(1L, 60L);
    }

    @Test
    void treatsTheSameMaximumPriceWrittenDifferentlyAsTheSameSearch() {
        // given
        SearchCriteria writtenAsInteger = new SearchCriteria(null, null, new BigDecimal("150"), null, 20);
        SearchCriteria writtenWithCents = new SearchCriteria(null, null, new BigDecimal("150.00"), null, 20);
        SearchPage page = TestItineraries.lastPageWith(TestItineraries.directMadridToParis(1, "99.00"));
        searchCache.store(writtenAsInteger, Optional.empty(), page);

        // when
        Optional<SearchPage> cachedPage = searchCache.find(writtenWithCents, Optional.empty());

        // then
        assertThat(cachedPage).contains(page);
    }
}
