package com.esuena.search.infrastructure.cursor;

import com.esuena.search.domain.model.PageCursor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

// Opaque cursor = Base64 of "price|id", so its content can change without breaking clients.
public final class PageCursorCodec {

    private static final String SEPARATOR = "|";

    private static final int MAXIMUM_ENCODED_LENGTH = 100;

    private static final Base64.Encoder URL_SAFE_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_SAFE_DECODER = Base64.getUrlDecoder();

    public String encode(PageCursor cursor) {
        String plainCursor = cursor.lastFinalPrice().toPlainString() + SEPARATOR + cursor.lastId();
        return URL_SAFE_ENCODER.encodeToString(plainCursor.getBytes(StandardCharsets.UTF_8));
    }

    public PageCursor decode(String encodedCursor) {
        requireReasonableLength(encodedCursor);
        String plainCursor = decodeBase64(encodedCursor);
        int separatorPosition = plainCursor.indexOf(SEPARATOR);
        boolean hasExactlyOneSeparator = separatorPosition > 0
                && plainCursor.indexOf(SEPARATOR, separatorPosition + 1) == -1;
        if (!hasExactlyOneSeparator) {
            throw invalidCursor();
        }
        BigDecimal lastFinalPrice = parsePrice(plainCursor.substring(0, separatorPosition));
        long lastId = parseId(plainCursor.substring(separatorPosition + 1));
        return buildCursor(lastFinalPrice, lastId);
    }

    private void requireReasonableLength(String encodedCursor) {
        if (encodedCursor == null || encodedCursor.isBlank() || encodedCursor.length() > MAXIMUM_ENCODED_LENGTH) {
            throw invalidCursor();
        }
    }

    private String decodeBase64(String encodedCursor) {
        try {
            byte[] cursorBytes = URL_SAFE_DECODER.decode(encodedCursor);
            return new String(cursorBytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException notBase64) {
            throw invalidCursor();
        }
    }

    private BigDecimal parsePrice(String priceText) {
        try {
            return new BigDecimal(priceText);
        } catch (NumberFormatException notANumber) {
            throw invalidCursor();
        }
    }

    private long parseId(String idText) {
        try {
            return Long.parseLong(idText);
        } catch (NumberFormatException notANumber) {
            throw invalidCursor();
        }
    }

    private PageCursor buildCursor(BigDecimal lastFinalPrice, long lastId) {
        try {
            return new PageCursor(lastFinalPrice, lastId);
        } catch (IllegalArgumentException outOfRange) {
            throw invalidCursor();
        }
    }

    private InvalidPageCursorException invalidCursor() {
        return new InvalidPageCursorException(
                "The cursor is not valid: use the 'nextCursor' of the previous response as is");
    }
}
