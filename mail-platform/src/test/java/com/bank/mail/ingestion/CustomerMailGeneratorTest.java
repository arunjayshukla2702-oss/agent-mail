package com.bank.mail.ingestion;

import com.bank.mail.ingestion.mailbox.CustomerMailGenerator;
import com.bank.mail.ingestion.mailbox.StubMailMessage;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerMailGeneratorTest {

    private final CustomerMailGenerator generator = new CustomerMailGenerator();

    @Test
    void generatesExactlyRequestedCount() {
        assertThat(generator.generate(100, 42L)).hasSize(100);
    }

    @Test
    void coversAllThirtyTwoCategories() {
        List<StubMailMessage> mails = generator.generate(100, 42L);
        long distinct = mails.stream().map(StubMailMessage::getIntendedCategory).distinct().count();
        assertThat(distinct).isEqualTo(32);
    }

    @Test
    void includesDuplicatesForDedupTesting() {
        List<StubMailMessage> mails = generator.generate(100, 42L);
        Map<String, Long> byId = mails.stream().collect(
                Collectors.groupingBy(StubMailMessage::getInternetMessageId, Collectors.counting()));
        long duplicated = byId.values().stream().filter(c -> c > 1).count();
        assertThat(duplicated).isGreaterThanOrEqualTo(1);
    }

    @Test
    void includesThreadRepliesSharingConversation() {
        List<StubMailMessage> mails = generator.generate(100, 42L);
        Map<String, Long> byConv = mails.stream().collect(
                Collectors.groupingBy(StubMailMessage::getConversationId, Collectors.counting()));
        // duplicates share a conversation too, so require at least one conv with >1
        // message where the message ids differ (a true reply, not a dup)
        boolean hasReply = mails.stream()
                .collect(Collectors.groupingBy(StubMailMessage::getConversationId))
                .values().stream()
                .anyMatch(group -> group.stream().map(StubMailMessage::getInternetMessageId).distinct().count() > 1);
        assertThat(hasReply).isTrue();
        assertThat(byConv.size()).isLessThan(100);
    }

    @Test
    void includesHindiMailForLanguageDetection() {
        List<StubMailMessage> mails = generator.generate(100, 42L);
        boolean hindi = mails.stream().anyMatch(m -> m.getBody().codePoints()
                .anyMatch(cp -> Character.UnicodeBlock.of(cp) == Character.UnicodeBlock.DEVANAGARI));
        assertThat(hindi).isTrue();
    }

    @Test
    void deterministicForSameSeed() {
        List<String> a = generator.generate(50, 7L).stream().map(StubMailMessage::getSubject).toList();
        List<String> b = generator.generate(50, 7L).stream().map(StubMailMessage::getSubject).toList();
        assertThat(a).isEqualTo(b);
    }

    @Test
    void everyMailAddressedToSharedMailbox() {
        assertThat(generator.generate(40, 1L))
                .allSatisfy(m -> assertThat(m.getTo()).isEqualTo("support.cards@pnb.bank"));
    }
}
