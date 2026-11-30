package com.esuena.search.api;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SseHeartbeatScheduler {

    private final SseSubscriberRegistry sseSubscriberRegistry;

    public SseHeartbeatScheduler(SseSubscriberRegistry sseSubscriberRegistry) {
        this.sseSubscriberRegistry = sseSubscriberRegistry;
    }

    @Scheduled(fixedRateString = "${search.sse.heartbeat-interval:PT15S}")
    public void sendHeartbeat() {
        sseSubscriberRegistry.sendHeartbeatToEverySubscriber();
    }
}
