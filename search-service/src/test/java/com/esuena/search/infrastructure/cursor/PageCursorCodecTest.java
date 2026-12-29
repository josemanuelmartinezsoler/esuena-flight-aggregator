package com.esuena.search.infrastructure.cursor;

import com.esuena.search.domain.model.PageCursor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageCursorCodecTest {

    private final PageCursorCodec codec = new PageCursorCodec();

    @Test
    void decodesExactlyTheCursorItEncoded() {
        // given
        PageCursor originalCursor = new PageCursor(new BigDecimal("129.62"), 4711);

        // when
        PageCursor decodedCursor = codec.decode(codec.encode(originalCursor));

        // then
        assertThat(decodedCursor.lastFinalPrice()).isEqualByComparingTo("129.62");
        assertThat(decodedCursor.lastId()).isEqualTo(4711);
    }

    @Test
    void encodesPriceAndIdAsUrlSafeBase64WithoutPadding() {
        // given
        PageCursor cursor = new PageCursor(new BigDecimal("129.62"), 4711);

        // when
        String encodedCursor = codec.encode(cursor);

        // then
        assertThat(encodedCursor).isEqualTo("MTI5LjYyfDQ3MTE");
        assertThat(encodedCursor).doesNotContain("=", "+", "/");
    }

    @Test
    void keepsTheExactPriceWithoutScientificNotation() {
        // given
        PageCursor cursor = new PageCursor(new BigDecimal("1E+3"), 1);

        // when
        PageCursor decodedCursor = codec.decode(codec.encode(cursor));

        // then
        assertThat(decodedCursor.lastFinalPrice()).isEqualByComparingTo("1000");
    }

    @Test
    void rejectsTextThatIsNotBase64() {
        // when / then
        assertThatThrownBy(() -> codec.decode("this is not base64!!"))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsBase64WithoutTheSeparator() {
        // given
        String cursorWithoutSeparator = base64("129.62-4711");

        // when / then
        assertThatThrownBy(() -> codec.decode(cursorWithoutSeparator))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsACursorWithMoreThanOneSeparator() {
        // when / then
        assertThatThrownBy(() -> codec.decode(base64("129.62|4711|9")))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsAPriceThatIsNotANumber() {
        // when / then
        assertThatThrownBy(() -> codec.decode(base64("cheap|4711")))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsAnIdThatIsNotANumber() {
        // when / then
        assertThatThrownBy(() -> codec.decode(base64("129.62|DROP TABLE itinerary")))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsANegativePrice() {
        // when / then
        assertThatThrownBy(() -> codec.decode(base64("-5.00|4711")))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsAnIdThatIsNotPositive() {
        // when / then
        assertThatThrownBy(() -> codec.decode(base64("129.62|0")))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsAnAbsurdlyLongCursor() {
        // given
        String hugeCursor = "A".repeat(500);

        // when / then
        assertThatThrownBy(() -> codec.decode(hugeCursor))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    @Test
    void rejectsACursorWhosePriceWouldExpandIntoAGiganticNumber() {
        // given
        String cursorWithHugeExponent = base64("1e999999999|1");

        // when / then
        assertThatThrownBy(() -> codec.decode(cursorWithHugeExponent))
                .isInstanceOf(InvalidPageCursorException.class);
    }

    private static String base64(String plainText) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(plainText.getBytes(StandardCharsets.UTF_8));
    }
}
