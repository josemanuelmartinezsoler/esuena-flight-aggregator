package com.esuena.search.infrastructure.cursor;

public class InvalidPageCursorException extends RuntimeException {

    public InvalidPageCursorException(String message) {
        super(message);
    }
}
