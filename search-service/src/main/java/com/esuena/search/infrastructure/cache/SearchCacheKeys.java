package com.esuena.search.infrastructure.cache;

import com.esuena.search.domain.model.PageCursor;
import com.esuena.search.domain.model.SearchCriteria;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

// Key = search:v{version}:{sha256(filters+limit+cursor)}.
// Invalidation is one INCR of the version; old keys are orphaned and expire by TTL (no SCAN+DEL).
final class SearchCacheKeys {

    static final String VERSION_KEY = "search:version";

    private static final String PAGE_KEY_PREFIX = "search:v";
    private static final String NO_FILTER = "*";

    String pageKey(long cacheVersion, SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        return PAGE_KEY_PREFIX + cacheVersion + ":" + sha256Hex(describe(criteria, afterCursor));
    }

    String describe(SearchCriteria criteria, Optional<PageCursor> afterCursor) {
        StringBuilder description = new StringBuilder();
        description.append("origin=").append(valueOrNoFilter(criteria.origin()));
        description.append("|destination=").append(valueOrNoFilter(criteria.destination()));
        description.append("|carrier=").append(valueOrNoFilter(criteria.carrier()));
        description.append("|maxPrice=").append(priceOrNoFilter(criteria.maxPrice()));
        description.append("|limit=").append(criteria.limit());
        description.append("|after=");
        if (afterCursor.isPresent()) {
            description.append(normalizedPrice(afterCursor.get().lastFinalPrice()));
            description.append(':').append(afterCursor.get().lastId());
        } else {
            description.append("first-page");
        }
        return description.toString();
    }

    private String valueOrNoFilter(String value) {
        if (value == null) {
            return NO_FILTER;
        }
        return value;
    }

    private String priceOrNoFilter(BigDecimal price) {
        if (price == null) {
            return NO_FILTER;
        }
        return normalizedPrice(price);
    }

    private String normalizedPrice(BigDecimal price) {
        return price.stripTrailingZeros().toPlainString();
    }

    private String sha256Hex(String text) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] digest = sha256.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("The JVM does not have SHA-256", impossible);
        }
    }
}
