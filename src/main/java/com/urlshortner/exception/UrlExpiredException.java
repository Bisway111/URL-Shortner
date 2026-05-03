package com.urlshortner.exception;

public class UrlExpiredException extends RuntimeException {

    public UrlExpiredException(String shortCode) {
        super("The URL associated with short code '" + shortCode + "' has expired.");
    }
}
