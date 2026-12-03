package com.esuena.ingestion.domain.pricing;

import com.esuena.ingestion.domain.model.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarkupPolicyTest {

    @Test
    void addsTheConfiguredFivePercentAndRoundsToTwoDecimals() {
        // given
        MarkupPolicy markupPolicy = new MarkupPolicy(new BigDecimal("5"));

        // when
        Money finalPrice = markupPolicy.applyTo(Money.of("123.45", "EUR"));

        // then
        assertThat(finalPrice.amount()).isEqualTo(new BigDecimal("129.62"));
        assertThat(finalPrice.currency()).isEqualTo("EUR");
    }

    @Test
    void roundsHalfCentsUpLikeACustomerExpects() {
        // given
        MarkupPolicy markupPolicy = new MarkupPolicy(new BigDecimal("5"));

        // when
        Money finalPrice = markupPolicy.applyTo(Money.of("0.10", "EUR"));

        // then
        assertThat(finalPrice.amount()).isEqualTo(new BigDecimal("0.11"));
    }

    @Test
    void usesTheConfiguredPercentage() {
        // given
        MarkupPolicy markupPolicy = new MarkupPolicy(new BigDecimal("12.5"));

        // when
        Money finalPrice = markupPolicy.applyTo(Money.of("80.00", "EUR"));

        // then
        assertThat(finalPrice.amount()).isEqualTo(new BigDecimal("90.00"));
    }

    @Test
    void exposesThePriceMultiplierUsedByRepricing() {
        // given
        MarkupPolicy markupPolicy = new MarkupPolicy(new BigDecimal("12.345"));

        // when
        BigDecimal priceMultiplier = markupPolicy.priceMultiplier();

        // then
        assertThat(priceMultiplier).isEqualByComparingTo("1.12345");
    }

    @Test
    void refusesANegativeMarkup() {
        // given
        BigDecimal negativePercentage = new BigDecimal("-1");

        // when / then
        assertThatThrownBy(() -> new MarkupPolicy(negativePercentage))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refusesAMarkupAboveOneHundredPercent() {
        // given
        BigDecimal tooHighPercentage = new BigDecimal("100.5");

        // when / then
        assertThatThrownBy(() -> new MarkupPolicy(tooHighPercentage))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
