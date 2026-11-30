package com.esuena.search.api;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/events")
public class IngestionEventsController {

    static final String NGINX_BUFFERING_HEADER = "X-Accel-Buffering";

    private final SseSubscriberRegistry sseSubscriberRegistry;

    public IngestionEventsController(SseSubscriberRegistry sseSubscriberRegistry) {
        this.sseSubscriberRegistry = sseSubscriberRegistry;
    }

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> subscribeToIngestionEvents() {
        SseEmitter subscriber = sseSubscriberRegistry.subscribe();
        return ResponseEntity.ok()
                .header(NGINX_BUFFERING_HEADER, "no")
                .cacheControl(CacheControl.noCache())
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .body(subscriber);
    }
}
