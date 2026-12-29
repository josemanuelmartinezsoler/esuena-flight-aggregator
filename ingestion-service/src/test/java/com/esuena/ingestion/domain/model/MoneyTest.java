package com.esuena.ingestion.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void acceptsAnOrdinaryPriceInCents() {
        // given
        Money price = Money.of("129.95", "EUR");

        // then
        assertThat(price.amount()).isEqualByComparingTo("129.95");
    }

    @Test
    void rejectsAnAmountWhoseExponentWouldExpandIntoAGiganticNumber() {
        // when / then
        assertThatThrownBy(() -> Money.of("1e999999999", "EUR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("digits");
    }

    @Test
    void rejectsAnAmountWithAbsurdlyManyDecimals() {
        // when / then
        assertThatThrownBy(() -> Money.of("1e-999999999", "EUR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("digits");
    }
}
