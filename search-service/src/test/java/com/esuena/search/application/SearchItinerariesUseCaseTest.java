package com.esuena.search.application;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.testsupport.TestItineraries;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SearchItinerariesUseCaseTest {

    private final SearchPage pageInTheDatabase = TestItineraries.lastPageWith(TestItineraries.directMadridToParis(1, "99.00"));
    private final InMemorySearchCache searchCache = new InMemorySearchCache();
    private final CountingItinerarySearchRepository repository = new CountingItinerarySearchRepository(pageInTheDatabase);
    private final SearchItinerariesUseCase useCase = new SearchItinerariesUseCase(searchCache, repository);

    @Test
    void goesToTheDatabaseAndStoresTheResultWhenTheSearchIsNotCached() {
        // given
        SearchCriteria criteria = new SearchCriteria("MAD", "CDG", null, null, 20);

        // when
        SearchPage page = useCase.search(criteria, Optional.empty());

        // then
        assertThat(page).isEqualTo(pageInTheDatabase);
        assertThat(repository.queries()).isEqualTo(1);
        assertThat(searchCache.storedPages()).isEqualTo(1);
    }

    @Test
    void answersFromTheCacheWithoutTouchingTheDatabaseWhenTheSameSearchIsRepeated() {
        // given
        SearchCriteria criteria = new SearchCriteria("MAD", "CDG", null, null, 20);
        useCase.search(criteria, Optional.empty());

        // when
        SearchPage repeatedPage = useCase.search(criteria, Optional.empty());

        // then
        assertThat(repeatedPage).isEqualTo(pageInTheDatabase);
        assertThat(repository.queries()).isEqualTo(1);
    }

    @Test
    void treatsADifferentPageOfTheSameSearchAsADifferentCacheEntry() {
        // given
        SearchCriteria criteria = SearchCriteria.withoutFilters(20);
        useCase.search(criteria, Optional.empty());
        Optional<PageCursor> secondPage = Optional.of(new PageCursor(new BigDecimal("99.00"), 1));

        // when
        useCase.search(criteria, secondPage);

        // then
        assertThat(repository.queries()).isEqualTo(2);
        assertThat(searchCache.storedPages()).isEqualTo(2);
    }
}
