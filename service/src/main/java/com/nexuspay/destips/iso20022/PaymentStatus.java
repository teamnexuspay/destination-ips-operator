package com.nexuspay.destips.iso20022;

import java.util.Optional;

/**
 * pacs.002 transaction statuses used by Nexus, and how Nexus forwards them to the source side.
 */
public enum PaymentStatus {
    /** Accepted, settlement completed. */
    ACCC,
    /** Accepted without posting; 5-leg flow only. Forwarded to the source side as {@code ACCC}. */
    ACWP,
    /** Blocked, e.g. by sanctions screening. */
    BLCK,
    /** Rejected; carries a reason code. */
    RJCT,
    /** Pending; NORM priority only. Not forwarded to the source side. */
    PDNG;

    /** The status Nexus sends to the Source IPS for this destination status, if any. */
    public Optional<PaymentStatus> forwardedToSource() {
        return switch (this) {
            case ACWP -> Optional.of(ACCC);
            case PDNG -> Optional.empty();
            default -> Optional.of(this);
        };
    }

    /** True if no further status follows for the payment. */
    public boolean isFinal() {
        return this != PDNG;
    }
}
