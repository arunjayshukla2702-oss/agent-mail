package com.bank.mail.shared.exception;

/** 422 — a request was understood but violates a business rule (policy, state). */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
