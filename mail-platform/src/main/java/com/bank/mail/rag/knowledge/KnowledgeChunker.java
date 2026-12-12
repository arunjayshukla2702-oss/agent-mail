package com.bank.mail.rag.knowledge;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a document into overlapping retrieval chunks (§7.3). Paragraph-aware: it
 * packs whole paragraphs up to {@code maxChars}, carrying a small overlap so a fact
 * that straddles a boundary is still retrievable. Deterministic and dependency-free.
 */
@Component
public class KnowledgeChunker {

    private static final int MAX_CHARS = 900;
    private static final int OVERLAP_CHARS = 150;

    public List<String> chunk(String content) {
        return chunk(content, MAX_CHARS, OVERLAP_CHARS);
    }

    public List<String> chunk(String content, int maxChars, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return chunks;
        }
        String normalised = content.replace("\r\n", "\n").replace('\r', '\n').strip();
        String[] paragraphs = normalised.split("\n\\s*\n");

        StringBuilder current = new StringBuilder();
        for (String para : paragraphs) {
            String p = para.strip();
            if (p.isEmpty()) {
                continue;
            }
            // A single paragraph larger than the window is hard-split.
            if (p.length() > maxChars) {
                flush(chunks, current);
                current.setLength(0);
                chunks.addAll(hardSplit(p, maxChars, overlap));
                continue;
            }
            if (current.length() + p.length() + 2 > maxChars && current.length() > 0) {
                flush(chunks, current);
                String tail = overlapTail(current.toString(), overlap);
                current.setLength(0);
                current.append(tail);
            }
            if (current.length() > 0) {
                current.append("\n\n");
            }
            current.append(p);
        }
        flush(chunks, current);
        return chunks;
    }

    private List<String> hardSplit(String text, int maxChars, int overlap) {
        List<String> out = new ArrayList<>();
        int step = Math.max(1, maxChars - overlap);
        for (int i = 0; i < text.length(); i += step) {
            out.add(text.substring(i, Math.min(text.length(), i + maxChars)).strip());
        }
        return out;
    }

    private String overlapTail(String s, int overlap) {
        if (overlap <= 0 || s.length() <= overlap) {
            return "";
        }
        return s.substring(s.length() - overlap);
    }

    private void flush(List<String> chunks, StringBuilder current) {
        String c = current.toString().strip();
        if (!c.isEmpty()) {
            chunks.add(c);
        }
    }
}
