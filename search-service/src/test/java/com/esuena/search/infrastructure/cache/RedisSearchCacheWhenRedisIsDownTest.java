package com.esuena.search.infrastructure.cache;

import com.esuena.search.application.CountingItinerarySearchRepository;
import com.esuena.search.application.SearchItinerariesUseCase;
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

import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class RedisSearchCacheWhenRedisIsDownTest {

    private final SearchCriteria anySearch = SearchCriteria.withoutFilters(20);
    private LettuceConnectionFactory connectionFactory;
    private RedisSearchCache searchCache;

    @BeforeEach
    void pointTheCacheToARedisThatIsDown() {
        connectionFactory = RedisTestConnections.connectToARedisThatIsDown();
        searchCache = new RedisSearchCache(new StringRedisTemplate(connectionFactory), new ObjectMapper(), Duration.ofSeconds(60));
    }

    @AfterEach
    void closeConnectionFactory() {
        connectionFactory.destroy();
    }

    @Test
    void findsNothingInsteadOfFailing() {
        // when
        Optional<SearchPage> cachedPage = searchCache.find(anySearch, Optional.empty());

        // then
        assertThat(cachedPage).isEmpty();
    }

    @Test
    void storingAndInvalidatingDoNotFail() {
        // given
        SearchPage page = TestItineraries.lastPageWith(TestItineraries.directMadridToParis(1, "99.00"));

        // when / then
        assertThatCode(() -> searchCache.store(anySearch, Optional.empty(), page)).doesNotThrowAnyException();
        assertThatCode(() -> searchCache.invalidateAll()).doesNotThrowAnyException();
    }

    @Test
    void theSearchStillAnswersFromTheDatabase() {
        // given
        SearchPage pageInTheDatabase = TestItineraries.lastPageWith(TestItineraries.directMadridToParis(1, "99.00"));
        CountingItinerarySearchRepository repository = new CountingItinerarySearchRepository(pageInTheDatabase);
        SearchItinerariesUseCase useCase = new SearchItinerariesUseCase(searchCache, repository);

        // when
        SearchPage page = useCase.search(anySearch, Optional.empty());

        // then
        assertThat(page).isEqualTo(pageInTheDatabase);
        assertThat(repository.queries()).isEqualTo(1);
    }
}
