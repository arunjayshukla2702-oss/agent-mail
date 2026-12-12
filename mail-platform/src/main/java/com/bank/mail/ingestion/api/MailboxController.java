package com.bank.mail.ingestion.api;

import com.bank.mail.ingestion.mailbox.MailboxService;
import com.bank.mail.ingestion.mailbox.MailboxStore;
import com.bank.mail.ingestion.mailbox.StubMailMessage;
import com.bank.mail.shared.web.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Dummy Outlook mailbox API (test harness). Seed customer mail, inspect INBOX/SENT
 * with standard filters (read state, category, search, sort) + pagination, and
 * force-process everything synchronously.
 */
@RestController
@RequestMapping("/api/v1/mailbox")
public class MailboxController {

    private final MailboxStore store;
    private final MailboxService service;

    public MailboxController(MailboxStore store, MailboxService service) {
        this.store = store;
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> counts() {
        return store.counts();
    }

    @GetMapping("/inbox")
    public PageResult<MailView> inbox(@RequestParam(required = false) String read,
                                      @RequestParam(required = false) String category,
                                      @RequestParam(required = false) String q,
                                      @RequestParam(defaultValue = "newest") String sort,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "50") int size) {
        Stream<StubMailMessage> s = store.inbox().stream();
        if ("read".equalsIgnoreCase(read)) {
            s = s.filter(StubMailMessage::isRead);
        } else if ("unread".equalsIgnoreCase(read)) {
            s = s.filter(m -> !m.isRead());
        }
        if (category != null && !category.isBlank()) {
            s = s.filter(m -> category.equalsIgnoreCase(m.getIntendedCategory()));
        }
        return paginate(applySearchSort(s, q, sort), page, size);
    }

    @GetMapping("/sent")
    public PageResult<MailView> sent(@RequestParam(required = false) String q,
                                     @RequestParam(defaultValue = "newest") String sort,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "50") int size) {
        return paginate(applySearchSort(store.sent().stream(), q, sort), page, size);
    }

    /** Distinct intended categories present in the inbox (for the filter dropdown). */
    @GetMapping("/facets")
    public Map<String, List<String>> facets() {
        List<String> cats = store.inbox().stream()
                .map(StubMailMessage::getIntendedCategory)
                .filter(c -> c != null && !c.isBlank())
                .distinct().sorted().toList();
        return Map.of("categories", cats);
    }

    @PostMapping("/seed")
    public Map<String, Object> seed(@RequestParam(defaultValue = "100") int count,
                                    @RequestParam(defaultValue = "42") long seed) {
        int added = service.seed(Math.min(count, 500), seed);
        return Map.of("seeded", added, "mailbox", store.counts());
    }

    @PostMapping("/pump")
    public Map<String, Object> pump(@RequestParam(defaultValue = "200") int max) {
        return service.pump(max);
    }

    @PostMapping("/clear")
    public Map<String, Object> clear() {
        store.clear();
        return Map.of("cleared", true);
    }

    private Stream<StubMailMessage> applySearchSort(Stream<StubMailMessage> s, String q, String sort) {
        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase();
            s = s.filter(m -> contains(m.getFrom(), needle) || contains(m.getSubject(), needle)
                    || contains(m.getFromName(), needle) || contains(m.getBody(), needle));
        }
        Comparator<StubMailMessage> byTime = Comparator.comparing(StubMailMessage::getReceivedAt,
                Comparator.nullsLast(Comparator.naturalOrder()));
        return s.sorted("oldest".equalsIgnoreCase(sort) ? byTime : byTime.reversed());
    }

    private PageResult<MailView> paginate(Stream<StubMailMessage> s, int page, int size) {
        List<MailView> all = s.map(MailView::of).toList();
        int p = Math.max(page, 0);
        int sz = Math.min(Math.max(size, 1), 200);
        int fromIdx = Math.min(p * sz, all.size());
        int toIdx = Math.min(fromIdx + sz, all.size());
        return PageResult.of(all.subList(fromIdx, toIdx), all.size(), p, sz);
    }

    private boolean contains(String s, String needle) {
        return s != null && s.toLowerCase().contains(needle);
    }

    /** Slim projection for the UI. */
    public record MailView(String id, String from, String fromName, String subject, String preview,
                           String receivedAt, boolean read, String intendedCategory, String to) {
        static MailView of(StubMailMessage m) {
            String body = m.getBody() == null ? "" : m.getBody();
            return new MailView(
                    m.getInternetMessageId(), m.getFrom(), m.getFromName(), m.getSubject(),
                    body.length() > 140 ? body.substring(0, 140) + "…" : body,
                    String.valueOf(m.getReceivedAt()), m.isRead(), m.getIntendedCategory(), m.getTo());
        }
    }
}
