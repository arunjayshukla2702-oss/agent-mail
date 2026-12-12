package com.bank.mail.banking.domain;

/** Masked card status returned by banking tools (§7.4). cardLast4 only — never full PAN. */
public record CardStatus(String cardLast4, String network, String status, String asOf) { }
