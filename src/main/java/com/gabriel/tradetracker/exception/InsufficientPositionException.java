package com.gabriel.tradetracker.exception;

public class InsufficientPositionException extends RuntimeException {

    public InsufficientPositionException(String message) {
        super(message);
    }
}
