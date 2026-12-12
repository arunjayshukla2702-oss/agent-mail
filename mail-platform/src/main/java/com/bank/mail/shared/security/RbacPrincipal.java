package com.bank.mail.shared.security;

import java.util.UUID;

/**
 * The authenticated operator resolved from a GENIUSMAIL token. {@code role} is one
 * of MONITORING / SEMI_TECH / TECH / COMPLIANCE / ADMIN / AUDITOR (§16.6);
 * {@code level} is the operational approval tier (null for non-approver roles).
 */
public record RbacPrincipal(UUID userId, String username, String role, String level) {

    public boolean isApproverRole() {
        return "MONITORING".equals(role) || "SEMI_TECH".equals(role)
                || "TECH".equals(role) || "ADMIN".equals(role);
    }
}
