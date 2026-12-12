package com.bank.mail.approval.mode;

/** Per-category operation mode (§11A). Ordered MANUAL &lt; SEMI_AUTO &lt; AUTO. */
public enum OperationMode {
    MANUAL, SEMI_AUTO, AUTO;

    /** True if this mode is at most as autonomous as the policy ceiling. */
    public boolean withinCeiling(OperationMode ceiling) {
        return this.ordinal() <= ceiling.ordinal();
    }
}
