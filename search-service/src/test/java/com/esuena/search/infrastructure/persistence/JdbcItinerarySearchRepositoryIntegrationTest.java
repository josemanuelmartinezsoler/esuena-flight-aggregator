package com.esuena.search.infrastructure.persistence;

import com.esuena.search.domain.model.ItinerarySummary;
import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;
import com.esuena.search.domain.model.SearchPage;
import com.esuena.search.testsupport.ItineraryTableFixture;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class JdbcItinerarySearchRepositoryIntegrationTest {

    private static final int ITINERARIES_IN_THE_TABLE = 500;

    private static final int PAGE_SIZE = 37;

    @Container
    private static final PostgreSQLContainer<?> postgres = ItineraryTableFixture.newPostgresWithItinerarySchema();

    private static ItineraryTableFixture itineraryTable;
    private static JdbcItinerarySearchRepository repository;

    @BeforeAll
    static void connectToPostgres() {
        itineraryTable = new ItineraryTableFixture(postgres);
        NamedParameterJdbcTemplate jdbcTemplate =
                new NamedParameterJdbcTemplate(ItineraryTableFixture.dataSource(postgres));
        repository = new JdbcItinerarySearchRepository(jdbcTemplate, new ObjectMapper());
    }

    @BeforeEach
    void startWithFiveHundredItineraries() {
        itineraryTable.deleteAllItineraries();
        itineraryTable.insertVariedItineraries(ITINERARIES_IN_THE_TABLE);
    }

    @Test
    void walksEveryPageWithoutRepeatingOrSkippingAnyItinerary() {
        // given
        SearchCriteria noFilters = SearchCriteria.withoutFilters(PAGE_SIZE);

        // when
        List<ItinerarySummary> everyItinerarySeen = readAllPages(noFilters);

        // then
        List<Long> idsSeen = idsOf(everyItinerarySeen);
        assertThat(idsSeen).hasSize(ITINERARIES_IN_THE_TABLE);
        assertThat(new HashSet<>(idsSeen)).hasSize(ITINERARIES_IN_THE_TABLE);
        assertThat(idsSeen).isEqualTo(itineraryTable.allIdsInSearchOrder());
    }

    @Test
    void ordersByPriceAndBreaksTiesById() {
        // when
        List<ItinerarySummary> everyItinerarySeen = readAllPages(SearchCriteria.withoutFilters(PAGE_SIZE));

        // then
        for (int position = 1; position < everyItinerarySeen.size(); position++) {
            ItinerarySummary previous = everyItinerarySeen.get(position - 1);
            ItinerarySummary current = everyItinerarySeen.get(position);
            int priceComparison = previous.finalPrice().compareTo(current.finalPrice());
            assertThat(priceComparison).isLessThanOrEqualTo(0);
            if (priceComparison == 0) {
                assertThat(previous.id()).isLessThan(current.id());
            }
        }
    }

    @Test
    void returnsTheSamePageEveryTimeTheSameCursorIsUsed() {
        // given
        SearchCriteria criteria = SearchCriteria.withoutFilters(PAGE_SIZE);
        PageCursor cursorOfPageTwo = repository.findPage(criteria, Optional.empty()).nextCursor();

        // when
        SearchPage firstRead = repository.findPage(criteria, Optional.of(cursorOfPageTwo));
        SearchPage secondRead = repository.findPage(criteria, Optional.of(cursorOfPageTwo));

        // then
        assertThat(idsOf(firstRead.items())).isEqualTo(idsOf(secondRead.items()));
    }

    @Test
    void doesNotRepeatOrSkipItinerariesWhenCheaperOnesArriveWhileTheClientIsBrowsing() {
        // given
        SearchCriteria criteria = SearchCriteria.withoutFilters(PAGE_SIZE);
        List<Long> idsBeforeBrowsing = itineraryTable.allIdsInSearchOrder();
        List<ItinerarySummary> seenItineraries = new ArrayList<>();
        SearchPage pageOne = repository.findPage(criteria, Optional.empty());
        seenItineraries.addAll(pageOne.items());
        SearchPage pageTwo = repository.findPage(criteria, Optional.of(pageOne.nextCursor()));
        seenItineraries.addAll(pageTwo.items());

        // when
        itineraryTable.insertItinerariesWithBasePrice(30, "1.00");
        seenItineraries.addAll(readRemainingPages(criteria, pageTwo.nextCursor()));

        // then
        List<Long> idsSeen = idsOf(seenItineraries);
        assertThat(new HashSet<>(idsSeen)).hasSize(idsSeen.size());
        assertThat(idsSeen).isEqualTo(idsBeforeBrowsing);
    }

    @Test
    void filtersByRouteOnEveryPage() {
        // given
        SearchCriteria madridToParis = new SearchCriteria("MAD", "CDG", null, null, 10);

        // when
        List<ItinerarySummary> everyItinerarySeen = readAllPages(madridToParis);

        // then
        assertThat(everyItinerarySeen).hasSize(itineraryTable.countWhere("origin = 'MAD' AND destination = 'CDG'"));
        assertThat(everyItinerarySeen).isNotEmpty();
        for (ItinerarySummary itinerary : everyItinerarySeen) {
            assertThat(itinerary.origin()).isEqualTo("MAD");
            assertThat(itinerary.destination()).isEqualTo("CDG");
        }
    }

    @Test
    void filtersByCarrierAndMaximumPrice() {
        // given
        BigDecimal maxPrice = new BigDecimal("100.00");
        SearchCriteria cheapIberiaFlights = new SearchCriteria(null, null, maxPrice, "IB", 10);

        // when
        List<ItinerarySummary> everyItinerarySeen = readAllPages(cheapIberiaFlights);

        // then
        assertThat(everyItinerarySeen).hasSize(itineraryTable.countWhere("carrier = 'IB' AND final_price <= 100.00"));
        assertThat(everyItinerarySeen).isNotEmpty();
        for (ItinerarySummary itinerary : everyItinerarySeen) {
            assertThat(itinerary.carrier()).isEqualTo("IB");
            assertThat(itinerary.finalPrice()).isLessThanOrEqualTo(maxPrice);
        }
    }

    @Test
    void combinesAllFiltersAtOnce() {
        // given
        SearchCriteria criteria = new SearchCriteria("BCN", "AMS", new BigDecimal("200"), "AF", 5);

        // when
        List<ItinerarySummary> everyItinerarySeen = readAllPages(criteria);

        // then
        int expectedCount = itineraryTable.countWhere(
                "origin = 'BCN' AND destination = 'AMS' AND carrier = 'AF' AND final_price <= 200");
        assertThat(everyItinerarySeen).hasSize(expectedCount);
    }

    @Test
    void returnsAnEmptyLastPageWhenNothingMatches() {
        // given
        SearchCriteria impossibleSearch = new SearchCriteria(null, null, new BigDecimal("0.50"), null, 20);

        // when
        SearchPage page = repository.findPage(impossibleSearch, Optional.empty());

        // then
        assertThat(page.items()).isEmpty();
        assertThat(page.hasNextPage()).isFalse();
    }

    @Test
    void readsTheSegmentsAndFlightNumbersOfEachItinerary() {
        // when
        ItinerarySummary cheapest = repository.findPage(SearchCriteria.withoutFilters(1), Optional.empty()).items().get(0);

        // then
        assertThat(cheapest.flightNumbers()).hasSize(1);
        assertThat(cheapest.segments()).hasSize(1);
        assertThat(cheapest.segments().get(0).flightNumber()).isEqualTo(cheapest.flightNumbers().get(0));
        assertThat(cheapest.currency()).isEqualTo("EUR");
    }

    private List<ItinerarySummary> readAllPages(SearchCriteria criteria) {
        SearchPage firstPage = repository.findPage(criteria, Optional.empty());
        List<ItinerarySummary> everyItinerarySeen = new ArrayList<>(firstPage.items());
        if (firstPage.hasNextPage()) {
            everyItinerarySeen.addAll(readRemainingPages(criteria, firstPage.nextCursor()));
        }
        return everyItinerarySeen;
    }

    private List<ItinerarySummary> readRemainingPages(SearchCriteria criteria, PageCursor firstCursor) {
        List<ItinerarySummary> itinerariesSeen = new ArrayList<>();
        PageCursor nextCursor = firstCursor;
        int pagesRead = 0;
        while (nextCursor != null) {
            SearchPage page = repository.findPage(criteria, Optional.of(nextCursor));
            itinerariesSeen.addAll(page.items());
            nextCursor = page.nextCursor();
            pagesRead = pagesRead + 1;
            assertThat(pagesRead).isLessThan(1000);
        }
        return itinerariesSeen;
    }

    private static List<Long> idsOf(List<ItinerarySummary> itineraries) {
        List<Long> ids = new ArrayList<>();
        for (ItinerarySummary itinerary : itineraries) {
            ids.add(itinerary.id());
        }
        return ids;
    }
}
