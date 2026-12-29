package com.esuena.search.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchCriteriaTest {

    @Test
    void normalizesCodesToUppercaseWithoutSpaces() {
        // given
        SearchCriteria criteria = new SearchCriteria(" mad ", "cdg", null, "ib", 20);

        // then
        assertThat(criteria.origin()).isEqualTo("MAD");
        assertThat(criteria.destination()).isEqualTo("CDG");
        assertThat(criteria.carrier()).isEqualTo("IB");
    }

    @Test
    void treatsBlankFiltersAsNoFilterAtAll() {
        // given
        SearchCriteria criteria = new SearchCriteria("", "   ", null, "", 20);

        // then
        assertThat(criteria.hasOriginFilter()).isFalse();
        assertThat(criteria.hasDestinationFilter()).isFalse();
        assertThat(criteria.hasCarrierFilter()).isFalse();
        assertThat(criteria.hasMaxPriceFilter()).isFalse();
    }

    @Test
    void acceptsTheMaximumLimitOf200() {
        // given
        SearchCriteria criteria = SearchCriteria.withoutFilters(SearchCriteria.MAXIMUM_LIMIT);

        // then
        assertThat(criteria.limit()).isEqualTo(200);
    }

    @Test
    void rejectsALimitAbove200() {
        // when / then
        assertThatThrownBy(() -> SearchCriteria.withoutFilters(201))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("limit");
    }

    @Test
    void rejectsALimitBelowOne() {
        // when / then
        assertThatThrownBy(() -> SearchCriteria.withoutFilters(0))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("limit");
    }

    @Test
    void rejectsAnOriginThatIsNotAThreeLetterIataCode() {
        // when / then
        assertThatThrownBy(() -> new SearchCriteria("MADRID", null, null, null, 20))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("origin");
    }

    @Test
    void rejectsADestinationWithSqlInside() {
        // when / then
        assertThatThrownBy(() -> new SearchCriteria(null, "' OR 1=1 --", null, null, 20))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("destination");
    }

    @Test
    void acceptsCarrierCodesWithDigitsLikeEasyJet() {
        // given
        SearchCriteria criteria = new SearchCriteria(null, null, null, "u2", 20);

        // then
        assertThat(criteria.carrier()).isEqualTo("U2");
    }

    @Test
    void rejectsACarrierCodeThatIsTooLong() {
        // when / then
        assertThatThrownBy(() -> new SearchCriteria(null, null, null, "IBERIA", 20))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("carrier");
    }

    @Test
    void rejectsANegativeMaxPrice() {
        // when / then
        assertThatThrownBy(() -> new SearchCriteria(null, null, new BigDecimal("-1"), null, 20))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("maxPrice");
    }

    @Test
    void rejectsAMaxPriceWhoseExponentWouldExpandIntoAGiganticNumber() {
        // when / then
        assertThatThrownBy(() -> new SearchCriteria(null, null, new BigDecimal("1e999999999"), null, 20))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("maxPrice");
    }

    @Test
    void rejectsAMaxPriceWithAbsurdlyManyDecimals() {
        // when / then
        assertThatThrownBy(() -> new SearchCriteria(null, null, new BigDecimal("1e-999999999"), null, 20))
                .isInstanceOf(InvalidSearchCriteriaException.class)
                .hasMessageContaining("maxPrice");
    }

    @Test
    void acceptsARealisticMaxPriceWrittenWithAnExponent() {
        // given
        SearchCriteria criteria = new SearchCriteria(null, null, new BigDecimal("1.5e3"), null, 20);

        // then
        assertThat(criteria.maxPrice()).isEqualByComparingTo("1500");
    }
}
