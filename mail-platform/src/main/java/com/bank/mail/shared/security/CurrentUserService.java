package com.bank.mail.shared.security;

import com.bank.mail.ticket.domain.Level;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Resolves the acting operator for audit/approval records. With builtin RBAC the
 * authenticated {@link RbacPrincipal} wins; in permit-all mode it falls back to
 * the seeded Monitoring operator so dev flows still work.
 */
@Service
public class CurrentUserService {

    /** Seeded system account (V4 migration) — actor for AI/auto actions. */
    public static final UUID SYSTEM_ACTOR = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** Seeded Monitoring operator (V4 migration). */
    public static final UUID DEFAULT_OPERATOR = UUID.fromString("00000000-0000-0000-0000-000000000002");

    public UUID currentUserOr(UUID provided) {
        RbacPrincipal principal = RbacFilter.currentPrincipal();
        if (principal != null) {
            return principal.userId();
        }
        return provided != null ? provided : DEFAULT_OPERATOR;
    }

    /** The authenticated principal, or null (permit-all mode / system context). */
    public RbacPrincipal principal() {
        return RbacFilter.currentPrincipal();
    }

    /**
     * Operational approval tier of the current operator. ADMIN acts at TECH tier;
     * roles without a tier (COMPLIANCE, AUDITOR) return null — they cannot approve.
     * Null when unauthenticated (permit-all dev mode) — treated as unrestricted.
     */
    public Level currentLevel() {
        RbacPrincipal principal = RbacFilter.currentPrincipal();
        if (principal == null) {
            return null;
        }
        if ("ADMIN".equals(principal.role())) {
            return Level.TECH;
        }
        try {
            return principal.level() == null ? null : Level.valueOf(principal.level());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean isAuthenticated() {
        return RbacFilter.currentPrincipal() != null;
    }
}
