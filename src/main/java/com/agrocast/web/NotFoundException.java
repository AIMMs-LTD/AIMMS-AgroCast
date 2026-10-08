package com.agrocast.web;

/** Thrown by controllers when a lookup fails; translated to HTTP 404 by GlobalExceptionHandler. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}
