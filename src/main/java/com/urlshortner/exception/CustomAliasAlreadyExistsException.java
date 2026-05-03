package com.urlshortner.exception;

public class CustomAliasAlreadyExistsException extends RuntimeException {

    public CustomAliasAlreadyExistsException(String alias) {
        super("The custom alias '" + alias + "' is already taken. Please choose a different one.");
    }
}
