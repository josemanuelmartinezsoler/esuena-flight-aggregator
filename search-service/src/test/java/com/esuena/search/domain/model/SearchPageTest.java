package com.esuena.search.domain.model;

import com.esuena.search.testsupport.TestItineraries;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SearchPageTest {

    @Test
    void givesANextCursorPointingToTheLastShownItemWhenTheExtraRowExists() {
        // given
        List<ItinerarySummary> rowsReadWithOneExtra = List.of(
                TestItineraries.directMadridToParis(1, "50.00"),
                TestItineraries.directMadridToParis(2, "60.00"),
                TestItineraries.directMadridToParis(3, "70.00"));

        // when
        SearchPage page = SearchPage.fromRowsReadWithOneExtra(rowsReadWithOneExtra, 2);

        // then
        assertThat(page.count()).isEqualTo(2);
        assertThat(page.hasNextPage()).isTrue();
        assertThat(page.nextCursor().lastId()).isEqualTo(2);
        assertThat(page.nextCursor().lastFinalPrice()).isEqualByComparingTo("60.00");
    }

    @Test
    void isTheLastPageWhenThereIsNoExtraRow() {
        // given
        List<ItinerarySummary> rowsRead = List.of(
                TestItineraries.directMadridToParis(1, "50.00"),
                TestItineraries.directMadridToParis(2, "60.00"));

        // when
        SearchPage page = SearchPage.fromRowsReadWithOneExtra(rowsRead, 2);

        // then
        assertThat(page.count()).isEqualTo(2);
        assertThat(page.hasNextPage()).isFalse();
    }

    @Test
    void isAnEmptyLastPageWhenNothingMatches() {
        // when
        SearchPage page = SearchPage.fromRowsReadWithOneExtra(List.of(), 20);

        // then
        assertThat(page.items()).isEmpty();
        assertThat(page.nextCursor()).isNull();
    }
}
