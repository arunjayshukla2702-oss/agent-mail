package com.bank.mail.banking.tools;

import com.bank.mail.banking.domain.CardStatus;
import com.bank.mail.banking.domain.LimitInfo;
import com.bank.mail.banking.domain.Transaction;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Read-only "live data" tools the generation step grounds replies on (§7.4).
 * In Phase 2 these become {@code @Tool} methods backed by Feign clients to the
 * card systems; here they return deterministic, already-masked data so drafts
 * are grounded and the pipeline runs without core-banking access.
 *
 * <p>All returns are PII-safe: card identified by last 4 only; no PAN/CVV.
 */
@Service
public class CardBankingService {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'IST'");

    private String now() {
        return OffsetDateTime.now(ZoneOffset.ofHoursMinutes(5, 30)).format(STAMP);
    }

    public CardStatus getCardStatus(String cardLast4) {
        String last4 = cardLast4 == null ? "0000" : cardLast4;
        return new CardStatus(last4, "Visa Platinum", "ACTIVE", now());
    }

    public LimitInfo getCreditLimit(String cardLast4) {
        String last4 = cardLast4 == null ? "0000" : cardLast4;
        return new LimitInfo(last4, new BigDecimal("200000.00"), new BigDecimal("143500.00"), now());
    }

    public List<Transaction> getRecentTransactions(String cardLast4, int days) {
        LocalDate today = LocalDate.now();
        return List.of(
                new Transaction("TXN10481", today.minusDays(1).toString(), "AMAZON IN", new BigDecimal("2499.00"), "POSTED"),
                new Transaction("TXN10477", today.minusDays(2).toString(), "SWIGGY", new BigDecimal("612.00"), "POSTED"),
                new Transaction("TXN10460", today.minusDays(4).toString(), "IRCTC", new BigDecimal("1840.00"), "POSTED"));
    }
}
