package com.bank.mail.banking.domain;

import java.math.BigDecimal;

/** Credit limit / available balance (§7.4). */
public record LimitInfo(String cardLast4, BigDecimal creditLimit, BigDecimal availableLimit, String asOf) { }
