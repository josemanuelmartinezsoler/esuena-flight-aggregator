package com.esuena.mockproviders.domain.catalog;

import java.util.List;

public final class EuropeanTravelReferenceData {

    public static final List<String> AIRPORT_CODES = List.of(
            "MAD", "BCN", "LIS", "CDG", "FCO", "LHR", "AMS", "BER", "MUC", "DUB",
            "OPO", "AGP", "PMI", "ORY", "MXP", "VIE", "ZRH", "BRU", "CPH", "ATH",
            "VLC", "SVQ", "BIO", "IBZ", "ALC", "TFS", "LPA", "FAO", "LGW", "STN",
            "MAN", "EDI", "FRA", "HAM", "DUS", "ARN", "OSL", "HEL", "WAW", "PRG");

    public static final List<String> CARRIER_CODES = List.of(
            "IB", "VY", "UX", "AF", "KL", "LH", "FR", "U2", "TP", "BA",
            "LX", "OS", "SN", "SK", "AY", "EI", "DY", "W6");

    public static final String CURRENCY = "EUR";

    private EuropeanTravelReferenceData() {
    }
}
