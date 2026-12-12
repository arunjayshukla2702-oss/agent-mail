package com.bank.mail.shared.exception;

/** 404 — a requested resource does not exist. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
