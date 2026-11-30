package com.esuena.search.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "search")
public record SearchProperties(Cache cache, Events events, Sse sse) {

    public record Cache(Duration timeToLive) {
    }

    public record Events(Duration pollInterval, int maximumEntriesPerPoll) {
    }

    public record Sse(Duration heartbeatInterval, Duration connectionTimeout) {
    }
}
