package com.esuena.mockproviders.domain;

public enum ProviderName {

    ALPHA("ALPHA"),
    BETA("BETA"),
    GAMMA("GAMMA");

    private final String itineraryIdPrefix;

    ProviderName(String itineraryIdPrefix) {
        this.itineraryIdPrefix = itineraryIdPrefix;
    }

    public String itineraryIdPrefix() {
        return itineraryIdPrefix;
    }
}
