package com.esuena.mockproviders.domain.catalog;

import com.esuena.mockproviders.domain.ProviderName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderCatalogGeneratorTest {

    private static final LocalDate REFERENCE_DATE = LocalDate.of(2026, 11, 27);
    private static final long SEED = 20261127L;
    private static final int ITINERARIES_PER_PROVIDER = 2000;

    @Test
    void generatesExactlyTheSameCatalogsWhenSeedAndReferenceDateAreTheSame() {
        // given
        CatalogGenerationSettings settings = new CatalogGenerationSettings(ITINERARIES_PER_PROVIDER, SEED, REFERENCE_DATE);

        // when
        ProviderCatalogs firstRun = new ProviderCatalogGenerator(settings).generateAllCatalogs();
        ProviderCatalogs secondRun = new ProviderCatalogGenerator(settings).generateAllCatalogs();

        // then
        for (ProviderName provider : ProviderName.values()) {
            assertThat(secondRun.catalogOf(provider)).isEqualTo(firstRun.catalogOf(provider));
        }
    }

    @Test
    void generatesDifferentCatalogsWhenTheSeedChanges() {
        // given
        CatalogGenerationSettings originalSettings = new CatalogGenerationSettings(100, SEED, REFERENCE_DATE);
        CatalogGenerationSettings otherSeedSettings = new CatalogGenerationSettings(100, SEED + 1, REFERENCE_DATE);

        // when
        ProviderCatalogs originalCatalogs = new ProviderCatalogGenerator(originalSettings).generateAllCatalogs();
        ProviderCatalogs otherSeedCatalogs = new ProviderCatalogGenerator(otherSeedSettings).generateAllCatalogs();

        // then
        assertThat(otherSeedCatalogs.catalogOf(ProviderName.ALPHA))
                .isNotEqualTo(originalCatalogs.catalogOf(ProviderName.ALPHA));
    }

    @Test
    void generatesTheConfiguredNumberOfItinerariesForEveryProvider() {
        // given
        CatalogGenerationSettings settings = new CatalogGenerationSettings(357, SEED, REFERENCE_DATE);

        // when
        ProviderCatalogs catalogs = new ProviderCatalogGenerator(settings).generateAllCatalogs();

        // then
        for (ProviderName provider : ProviderName.values()) {
            List<ProviderItinerary> catalog = catalogs.catalogOf(provider);
            assertThat(catalog).hasSize(357);
            for (ProviderItinerary itinerary : catalog) {
                assertThat(itinerary.provider()).isEqualTo(provider);
                assertThat(itinerary.providerItineraryId()).startsWith(provider.itineraryIdPrefix() + "-");
            }
        }
        assertThat(catalogs.totalItineraryCount()).isEqualTo(3 * 357);
    }

    @Test
    void sharesIdenticalFlightsBetweenProvidersButWithDifferentPrices() {
        // given
        ProviderCatalogs catalogs = generateDefaultCatalogs();
        Map<String, BigDecimal> alphaPriceByFingerprint = priceByFingerprint(catalogs.catalogOf(ProviderName.ALPHA));
        Set<String> gammaFingerprints = priceByFingerprint(catalogs.catalogOf(ProviderName.GAMMA)).keySet();

        // when
        int flightsSharedByAlphaAndBeta = 0;
        int sharedFlightsWithDifferentPrice = 0;
        int flightsSharedByAllThree = 0;
        for (ProviderItinerary betaItinerary : catalogs.catalogOf(ProviderName.BETA)) {
            String fingerprint = ItineraryInspector.sameFlightsFingerprint(betaItinerary);
            BigDecimal alphaPrice = alphaPriceByFingerprint.get(fingerprint);
            if (alphaPrice != null) {
                flightsSharedByAlphaAndBeta++;
                if (alphaPrice.compareTo(betaItinerary.totalPrice()) != 0) {
                    sharedFlightsWithDifferentPrice++;
                }
                if (gammaFingerprints.contains(fingerprint)) {
                    flightsSharedByAllThree++;
                }
            }
        }

        // then
        assertThat(flightsSharedByAlphaAndBeta).isGreaterThan(ITINERARIES_PER_PROVIDER / 5);
        assertThat(sharedFlightsWithDifferentPrice).isGreaterThan(flightsSharedByAlphaAndBeta * 9 / 10);
        assertThat(flightsSharedByAllThree).isGreaterThan(ITINERARIES_PER_PROVIDER / 10);
    }

    @Test
    void includesSomeDeadLegsWhereTheNextFlightLeavesFromAnotherAirport() {
        // given
        ProviderCatalogs catalogs = generateDefaultCatalogs();

        // when
        int itinerariesWithDeadLeg = 0;
        for (ProviderItinerary itinerary : catalogs.catalogOf(ProviderName.ALPHA)) {
            if (ItineraryInspector.hasDeadLeg(itinerary)) {
                itinerariesWithDeadLeg++;
            }
        }

        // then
        assertThat(itinerariesWithDeadLeg).isGreaterThan(10);
    }

    @Test
    void includesNegativeTooShortAndTooLongConnections() {
        // given
        ProviderCatalogs catalogs = generateDefaultCatalogs();

        // when
        int negativeConnections = 0;
        int tooShortConnections = 0;
        int tooLongConnections = 0;
        for (ProviderItinerary itinerary : catalogs.catalogOf(ProviderName.BETA)) {
            if (ItineraryInspector.hasNegativeConnection(itinerary)) {
                negativeConnections++;
            }
            if (ItineraryInspector.hasTooShortConnection(itinerary)) {
                tooShortConnections++;
            }
            if (ItineraryInspector.hasTooLongConnection(itinerary)) {
                tooLongConnections++;
            }
        }

        // then
        assertThat(negativeConnections).isGreaterThan(5);
        assertThat(tooShortConnections).isGreaterThan(5);
        assertThat(tooLongConnections).isGreaterThan(5);
    }

    @Test
    void keepsMostItinerariesFreeOfDefects() {
        // given
        ProviderCatalogs catalogs = generateDefaultCatalogs();

        // when
        int defectiveItineraries = 0;
        for (ProviderItinerary itinerary : catalogs.catalogOf(ProviderName.GAMMA)) {
            if (isDefective(itinerary)) {
                defectiveItineraries++;
            }
        }

        // then
        assertThat(defectiveItineraries).isLessThan(ITINERARIES_PER_PROVIDER / 5);
    }

    @Test
    void buildsItinerariesOfOneToThreeSegmentsWithRealEuropeanAirportsAndCarriers() {
        // given
        ProviderCatalogs catalogs = generateDefaultCatalogs();

        // when
        Set<Integer> segmentCountsSeen = new HashSet<>();
        for (ProviderItinerary itinerary : catalogs.catalogOf(ProviderName.ALPHA)) {
            segmentCountsSeen.add(itinerary.segments().size());
            assertThat(EuropeanTravelReferenceData.CARRIER_CODES).contains(itinerary.carrierCode());
            for (FlightSegment segment : itinerary.segments()) {
                // then
                assertThat(segment.carrierCode()).isEqualTo(itinerary.carrierCode());
                assertThat(segment.flightNumber()).startsWith(itinerary.carrierCode());
                assertThat(EuropeanTravelReferenceData.AIRPORT_CODES).contains(segment.originAirport());
                assertThat(EuropeanTravelReferenceData.AIRPORT_CODES).contains(segment.destinationAirport());
                assertThat(segment.originAirport()).isNotEqualTo(segment.destinationAirport());
                assertThat(segment.flightDuration()).isPositive();
            }
        }

        // then
        assertThat(segmentCountsSeen).containsExactlyInAnyOrder(1, 2, 3);
    }

    @Test
    void schedulesEveryFirstDepartureWithinTheNextThirtyDays() {
        // given
        ProviderCatalogs catalogs = generateDefaultCatalogs();
        Instant startOfTomorrow = REFERENCE_DATE.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant endOfLastDay = REFERENCE_DATE.plusDays(31).atStartOfDay().toInstant(ZoneOffset.UTC);

        // when / then
        for (ProviderItinerary itinerary : catalogs.catalogOf(ProviderName.BETA)) {
            Instant firstDeparture = itinerary.segments().get(0).departureTime();
            assertThat(firstDeparture).isAfterOrEqualTo(startOfTomorrow).isBefore(endOfLastDay);
        }
    }

    private static ProviderCatalogs generateDefaultCatalogs() {
        CatalogGenerationSettings settings = new CatalogGenerationSettings(ITINERARIES_PER_PROVIDER, SEED, REFERENCE_DATE);
        return new ProviderCatalogGenerator(settings).generateAllCatalogs();
    }

    private static Map<String, BigDecimal> priceByFingerprint(List<ProviderItinerary> catalog) {
        Map<String, BigDecimal> priceByFingerprint = new HashMap<>();
        for (ProviderItinerary itinerary : catalog) {
            priceByFingerprint.put(ItineraryInspector.sameFlightsFingerprint(itinerary), itinerary.totalPrice());
        }
        return priceByFingerprint;
    }

    private static boolean isDefective(ProviderItinerary itinerary) {
        return ItineraryInspector.hasDeadLeg(itinerary)
                || ItineraryInspector.hasNegativeConnection(itinerary)
                || ItineraryInspector.hasTooShortConnection(itinerary)
                || ItineraryInspector.hasTooLongConnection(itinerary);
    }
}
