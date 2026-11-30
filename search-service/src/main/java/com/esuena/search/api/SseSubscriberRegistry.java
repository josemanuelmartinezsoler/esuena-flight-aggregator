package com.esuena.search.api;

import com.esuena.search.application.IngestionCompletedListener;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class SseSubscriberRegistry implements IngestionCompletedListener {

    static final String INGESTION_COMPLETED_EVENT = "ingestion-completed";
    static final String HEARTBEAT_EVENT = "heartbeat";

    private static final Logger log = LoggerFactory.getLogger(SseSubscriberRegistry.class);

    private final List<SseEmitter> subscribers = new CopyOnWriteArrayList<>();
    private final Duration connectionTimeout;

    public SseSubscriberRegistry(Duration connectionTimeout) {
        this.connectionTimeout = connectionTimeout;
    }

    SseEmitter subscribe() {
        SseEmitter subscriber = new SseEmitter(connectionTimeout.toMillis());
        ForgetSubscriberWhenConnectionEnds forgetSubscriber = new ForgetSubscriberWhenConnectionEnds(subscriber);
        subscriber.onCompletion(forgetSubscriber);
        subscriber.onError(forgetSubscriber);
        subscriber.onTimeout(new CloseSubscriberWhenTimeoutExpires(subscriber));
        subscribers.add(subscriber);
        sendOrForget(subscriber, heartbeatEvent());
        return subscriber;
    }

    @Override
    public void onIngestionCompleted(ProviderStatusSnapshot latestIngestion) {
        IngestionSummaryResponse ingestionSummary = IngestionSummaryResponse.from(latestIngestion);
        for (SseEmitter subscriber : subscribers) {
            sendOrForget(subscriber, ingestionCompletedEvent(ingestionSummary));
        }
    }

    void sendHeartbeatToEverySubscriber() {
        for (SseEmitter subscriber : subscribers) {
            sendOrForget(subscriber, heartbeatEvent());
        }
    }

    int subscriberCount() {
        return subscribers.size();
    }

    private void sendOrForget(SseEmitter subscriber, SseEmitter.SseEventBuilder event) {
        try {
            subscriber.send(event);
        } catch (IOException | IllegalStateException connectionGone) {
            subscribers.remove(subscriber);
            log.debug("Suscriptor SSE desconectado: {}", connectionGone.getMessage());
        }
    }

    private SseEmitter.SseEventBuilder ingestionCompletedEvent(IngestionSummaryResponse ingestionSummary) {
        return SseEmitter.event()
                .id(ingestionSummary.ingestionId())
                .name(INGESTION_COMPLETED_EVENT)
                .data(ingestionSummary, MediaType.APPLICATION_JSON);
    }

    private SseEmitter.SseEventBuilder heartbeatEvent() {
        return SseEmitter.event()
                .name(HEARTBEAT_EVENT)
                .data(Instant.now().toString());
    }

    private final class ForgetSubscriberWhenConnectionEnds implements Runnable, Consumer<Throwable> {

        private final SseEmitter subscriber;

        private ForgetSubscriberWhenConnectionEnds(SseEmitter subscriber) {
            this.subscriber = subscriber;
        }

        @Override
        public void run() {
            subscribers.remove(subscriber);
        }

        @Override
        public void accept(Throwable connectionError) {
            subscribers.remove(subscriber);
        }
    }

    private final class CloseSubscriberWhenTimeoutExpires implements Runnable {

        private final SseEmitter subscriber;

        private CloseSubscriberWhenTimeoutExpires(SseEmitter subscriber) {
            this.subscriber = subscriber;
        }

        @Override
        public void run() {
            subscribers.remove(subscriber);
            subscriber.complete();
        }
    }
}
