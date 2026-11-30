package com.esuena.search.infrastructure.config;

import com.esuena.search.api.SseSubscriberRegistry;
import com.esuena.search.application.IngestionCompletedListener;
import com.esuena.search.application.IngestionNotificationService;
import com.esuena.search.application.SearchItinerariesUseCase;
import com.esuena.search.domain.port.ItinerarySearchRepository;
import com.esuena.search.domain.port.SearchCache;
import com.esuena.search.infrastructure.cursor.PageCursorCodec;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@EnableConfigurationProperties(SearchProperties.class)
public class SearchUseCaseConfiguration {

    @Bean
    SearchItinerariesUseCase searchItinerariesUseCase(SearchCache searchCache, ItinerarySearchRepository itinerarySearchRepository) {
        return new SearchItinerariesUseCase(searchCache, itinerarySearchRepository);
    }

    @Bean
    PageCursorCodec pageCursorCodec() {
        return new PageCursorCodec();
    }

    @Bean
    SseSubscriberRegistry sseSubscriberRegistry(SearchProperties properties) {
        return new SseSubscriberRegistry(properties.sse().connectionTimeout());
    }

    @Bean
    IngestionNotificationService ingestionNotificationService(
            SearchCache searchCache, List<IngestionCompletedListener> ingestionCompletedListeners) {
        return new IngestionNotificationService(searchCache, ingestionCompletedListeners);
    }
}
