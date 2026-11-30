package com.esuena.ingestion.domain.validation;

public enum RejectionReason {

    NO_SEGMENTS,

    DEAD_LEG,

    NEGATIVE_CONNECTION,

    CONNECTION_TOO_SHORT,

    CONNECTION_TOO_LONG
}
