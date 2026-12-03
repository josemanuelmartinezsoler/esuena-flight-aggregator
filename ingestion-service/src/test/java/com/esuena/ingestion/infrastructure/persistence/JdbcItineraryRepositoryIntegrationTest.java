package com.esuena.ingestion.infrastructure.persistence;

import com.esuena.ingestion.domain.TestItineraries;
import com.esuena.ingestion.domain.model.Itinerary;
import com.esuena.ingestion.domain.model.PricedItinerary;
import com.esuena.ingestion.domain.model.ProviderName;
import com.esuena.ingestion.domain.pricing.MarkupPolicy;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class JdbcItineraryRepositoryIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static JdbcTemplate jdbcTemplate;

    private final MarkupPolicy markupPolicy = new MarkupPolicy(new BigDecimal("5"));
    private JdbcItineraryRepository repository;

    @BeforeAll
    static void createSchemaWithFlyway() {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .load()
                .migrate();
        jdbcTemplate = new JdbcTemplate(dataSourceFor(postgres.getUsername(), postgres.getPassword()));
    }

    @BeforeEach
    void startFromAnEmptyTable() {
        jdbcTemplate.update("TRUNCATE itinerary, applied_markup");
        repository = new JdbcItineraryRepository(jdbcTemplate, new ObjectMapper(), 2);
    }

    @Test
    void insertsANewItineraryWithItsFinalPriceAndSegments() {
        // given
        PricedItinerary itinerary = priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "123.45"));

        // when
        int changedRows = repository.saveKeepingCheapest(List.of(itinerary));

        // then
        assertThat(changedRows).isEqualTo(1);
        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT provider, origin, destination, stops, flight_numbers, base_price, final_price, "
                        + "jsonb_array_length(segments) AS segment_count FROM itinerary WHERE dedup_key = ?",
                itinerary.dedupKey().value());
        assertThat(row.get("provider")).isEqualTo("ALPHA");
        assertThat(row.get("origin")).isEqualTo("MAD");
        assertThat(row.get("destination")).isEqualTo("AMS");
        assertThat(row.get("stops")).isEqualTo(1);
        assertThat(row.get("flight_numbers")).isEqualTo("AF1001,AF1240");
        assertThat((BigDecimal) row.get("base_price")).isEqualByComparingTo("123.45");
        assertThat((BigDecimal) row.get("final_price")).isEqualByComparingTo("129.62");
        assertThat(row.get("segment_count")).isEqualTo(2);
    }

    @Test
    void lowersTheStoredPriceWhenACheaperOfferOfTheSameJourneyArrives() {
        // given
        repository.saveKeepingCheapest(List.of(priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00"))));
        PricedItinerary cheaperOffer = priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.BETA, "120.00"));

        // when
        int changedRows = repository.saveKeepingCheapest(List.of(cheaperOffer));

        // then
        assertThat(changedRows).isEqualTo(1);
        assertThat(storedBasePrice(cheaperOffer)).isEqualByComparingTo("120.00");
        assertThat(storedProvider(cheaperOffer)).isEqualTo("BETA");
        assertThat(rowCount()).isEqualTo(1);
    }

    @Test
    void replacesARowWhenACheaperFinalPriceArrivesEvenIfItsBasePriceIsHigher() {
        // given
        repository.saveKeepingCheapest(List.of(
                new MarkupPolicy(new BigDecimal("10")).price(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "100.00"))));
        PricedItinerary betaOfferWithLowerFinalPrice = new MarkupPolicy(new BigDecimal("5"))
                .price(TestItineraries.madridToAmsterdamViaParis(ProviderName.BETA, "102.00"));

        // when
        int changedRows = repository.saveKeepingCheapest(List.of(betaOfferWithLowerFinalPrice));

        // then
        assertThat(changedRows).isEqualTo(1);
        assertThat(storedProvider(betaOfferWithLowerFinalPrice)).isEqualTo("BETA");
        assertThat(storedFinalPrice(betaOfferWithLowerFinalPrice)).isEqualByComparingTo("107.10");
    }

    @Test
    void neverRaisesTheStoredPriceWhenAMoreExpensiveOfferArrives() {
        // given
        PricedItinerary cheapOffer = priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.GAMMA, "99.00"));
        repository.saveKeepingCheapest(List.of(cheapOffer));
        PricedItinerary expensiveOffer = priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "180.00"));

        // when
        int changedRows = repository.saveKeepingCheapest(List.of(expensiveOffer));

        // then
        assertThat(changedRows).isZero();
        assertThat(storedBasePrice(cheapOffer)).isEqualByComparingTo("99.00");
        assertThat(storedProvider(cheapOffer)).isEqualTo("GAMMA");
    }

    @Test
    void savesManyItinerariesSplitIntoSeveralBatches() {
        // given
        PricedItinerary direct = priced(TestItineraries.directMadridToParis(ProviderName.ALPHA, "80.00"));
        PricedItinerary withConnection = priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "150.00"));
        PricedItinerary otherCarrier = priced(TestItineraries.itinerary(ProviderName.BETA, "IB", "60.00", List.of(
                TestItineraries.segment("IB3456", "MAD", "BCN", TestItineraries.MADRID_DEPARTURE, TestItineraries.PARIS_ARRIVAL))));

        // when
        int changedRows = repository.saveKeepingCheapest(List.of(direct, withConnection, otherCarrier));

        // then
        assertThat(changedRows).isEqualTo(3);
        assertThat(rowCount()).isEqualTo(3);
    }

    @Test
    void repricingOneProviderChangesOnlyItsRowsAndRoundsLikeTheJavaPolicy() {
        // given
        PricedItinerary smallAlphaOffer = priced(TestItineraries.madridToAmsterdamViaParis(ProviderName.ALPHA, "0.10"));
        PricedItinerary largeAlphaOffer = priced(TestItineraries.directMadridToParis(ProviderName.ALPHA, "123.45"));
        PricedItinerary betaOffer = priced(TestItineraries.itinerary(ProviderName.BETA, "IB", "60.00", List.of(
                TestItineraries.segment("IB3456", "MAD", "BCN", TestItineraries.MADRID_DEPARTURE, TestItineraries.PARIS_ARRIVAL))));
        repository.saveKeepingCheapest(List.of(smallAlphaOffer, largeAlphaOffer, betaOffer));
        MarkupPolicy eightPercent = new MarkupPolicy(new BigDecimal("8"));

        // when
        int repricedRows = repository.repriceFinalPrices(ProviderName.ALPHA, eightPercent);

        // then
        assertThat(repricedRows).isEqualTo(2);
        assertThat(storedFinalPrice(smallAlphaOffer)).isEqualByComparingTo(eightPercent.applyTo(smallAlphaOffer.basePrice()).amount());
        assertThat(storedFinalPrice(largeAlphaOffer)).isEqualByComparingTo(eightPercent.applyTo(largeAlphaOffer.basePrice()).amount());
        assertThat(storedFinalPrice(betaOffer)).isEqualByComparingTo("63.00");
    }

    @Test
    void secondRepricingOfTheSameMarkupChangesNothing() {
        // given
        repository.saveKeepingCheapest(List.of(priced(TestItineraries.directMadridToParis(ProviderName.ALPHA, "80.00"))));
        repository.repriceFinalPrices(ProviderName.ALPHA, new MarkupPolicy(new BigDecimal("8")));

        // when
        int repricedRows = repository.repriceFinalPrices(ProviderName.ALPHA, new MarkupPolicy(new BigDecimal("8")));

        // then
        assertThat(repricedRows).isZero();
    }

    @Test
    void remembersTheAppliedMarkupWithItsExactDecimals() {
        // given
        repository.rememberAppliedMarkup(ProviderName.GAMMA, new BigDecimal("12.345"));

        // when
        Optional<BigDecimal> appliedMarkup = repository.appliedMarkupPercentage(ProviderName.GAMMA);

        // then
        assertThat(appliedMarkup).contains(new BigDecimal("12.345"));
        assertThat(repository.appliedMarkupPercentage(ProviderName.BETA)).isEmpty();
    }

    private PricedItinerary priced(Itinerary itinerary) {
        return markupPolicy.price(itinerary);
    }

    private BigDecimal storedBasePrice(PricedItinerary itinerary) {
        return jdbcTemplate.queryForObject(
                "SELECT base_price FROM itinerary WHERE dedup_key = ?", BigDecimal.class, itinerary.dedupKey().value());
    }

    private BigDecimal storedFinalPrice(PricedItinerary itinerary) {
        return jdbcTemplate.queryForObject(
                "SELECT final_price FROM itinerary WHERE dedup_key = ?", BigDecimal.class, itinerary.dedupKey().value());
    }

    private String storedProvider(PricedItinerary itinerary) {
        return jdbcTemplate.queryForObject(
                "SELECT provider FROM itinerary WHERE dedup_key = ?", String.class, itinerary.dedupKey().value());
    }

    private int rowCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM itinerary", Integer.class);
    }

    private static DriverManagerDataSource dataSourceFor(String username, String password) {
        return new DriverManagerDataSource(postgres.getJdbcUrl(), username, password);
    }
}
