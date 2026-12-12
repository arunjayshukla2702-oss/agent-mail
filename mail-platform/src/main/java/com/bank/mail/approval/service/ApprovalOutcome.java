package com.bank.mail.approval.service;

/**
 * Result of an approval action returned to the UI.
 *
 * @param status            the ticket's new status
 * @param undoToken         non-null when a send is pending in the undo window (§11.4)
 * @param twoEyeRequired    a second approver must co-sign (§11.3)
 * @param message           human-readable note for the UI
 */
public record ApprovalOutcome(String status, String undoToken, boolean twoEyeRequired, String message) { }
