package com.bank.mail.banking.domain;

import java.math.BigDecimal;

/** A recent transaction (§7.4). Amounts only; no PAN/CVV. */
public record Transaction(String txnId, String date, String merchant, BigDecimal amount, String status) { }
