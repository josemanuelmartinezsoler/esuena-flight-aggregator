package com.esuena.search.infrastructure.messaging;

import com.esuena.search.domain.status.IngestionOutcome;
import com.esuena.search.domain.status.ProviderFetchStatus;
import com.esuena.search.domain.status.ProviderStatus;
import com.esuena.search.domain.status.ProviderStatusSnapshot;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class IngestionCompletedMessageParser {

    private final ObjectReader messageReader;

    IngestionCompletedMessageParser(ObjectMapper objectMapper) {
        this.messageReader = objectMapper
                .readerFor(IngestionCompletedMessage.class)
                .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    ProviderStatusSnapshot parse(String payloadJson) {
        IngestionCompletedMessage message = readMessage(payloadJson);
        try {
            return new ProviderStatusSnapshot(
                    message.ingestionId(),
                    Instant.parse(message.startedAt()),
                    Instant.parse(message.finishedAt()),
                    IngestionOutcome.fromContractValue(message.outcome()),
                    message.itinerariesReceived(),
                    message.itinerariesRejected(),
                    message.uniqueItineraries(),
                    message.itinerariesStored(),
                    toProviderStatuses(message.providers()));
        } catch (RuntimeException missingOrInvalidField) {
            throw new IllegalArgumentException(
                    "The IngestionCompleted report is incomplete: " + missingOrInvalidField.getMessage(), missingOrInvalidField);
        }
    }

    private IngestionCompletedMessage readMessage(String payloadJson) {
        try {
            return messageReader.readValue(payloadJson);
        } catch (JsonProcessingException unreadableJson) {
            throw new IllegalArgumentException("The IngestionCompleted report is not valid JSON", unreadableJson);
        }
    }

    private List<ProviderStatus> toProviderStatuses(List<ProviderStatusMessage> providerMessages) {
        List<ProviderStatus> providerStatuses = new ArrayList<>();
        if (providerMessages == null) {
            return providerStatuses;
        }
        for (ProviderStatusMessage providerMessage : providerMessages) {
            providerStatuses.add(new ProviderStatus(
                    providerMessage.provider(),
                    ProviderFetchStatus.fromContractValue(providerMessage.status()),
                    providerMessage.itineraryCount(),
                    providerMessage.durationMs(),
                    providerMessage.failureDetail()));
        }
        return providerStatuses;
    }
}
