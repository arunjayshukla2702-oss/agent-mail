package com.bank.mail.rag.knowledge;

import com.bank.mail.shared.exception.BusinessException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Extracts plain text from an uploaded knowledge document. Supports the formats a
 * bank's policy/FAQ corpus actually arrives in: PDF (Apache PDFBox), plus text /
 * markdown / CSV. Unknown types are rejected rather than silently mis-parsed.
 */
@Component
public class DocumentTextExtractor {

    public String extract(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        try {
            if (name.endsWith(".pdf") || "application/pdf".equalsIgnoreCase(file.getContentType())) {
                try (PDDocument pdf = Loader.loadPDF(file.getBytes())) {
                    return new PDFTextStripper().getText(pdf).strip();
                }
            }
            if (name.endsWith(".txt") || name.endsWith(".md") || name.endsWith(".markdown")
                    || name.endsWith(".csv") || name.endsWith(".text") || isTextLike(file.getContentType())) {
                return new String(file.getBytes(), StandardCharsets.UTF_8).strip();
            }
        } catch (IOException e) {
            throw new BusinessException("Could not read the uploaded file: " + e.getMessage());
        }
        throw new BusinessException("Unsupported file type: " + name
                + " (supported: .pdf, .txt, .md, .csv)");
    }

    private boolean isTextLike(String contentType) {
        return contentType != null && contentType.startsWith("text/");
    }
}
