package com.bank.mail.ticket.domain;

/** Escalation tiers (§6.3). Order matters: next() walks up the ladder. */
public enum Level {
    MONITORING, SEMI_TECH, TECH;

    /** The next level up, or TECH if already at the top. */
    public Level next() {
        return switch (this) {
            case MONITORING -> SEMI_TECH;
            case SEMI_TECH -> TECH;
            case TECH -> TECH;
        };
    }

    /** True if this level is at least as senior as {@code required}. */
    public boolean isAtLeast(Level required) {
        return this.ordinal() >= required.ordinal();
    }
}
