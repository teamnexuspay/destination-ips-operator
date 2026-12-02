package com.nexuspay.destips.iso20022;

/** Which side of the Nexus gateway a message is on. */
public enum Direction {
    /** IPSO to Nexus: what an IPS operator sends (validated by the Nexus gateway). */
    INBOUND,
    /** Nexus to IPSO: what an IPS operator receives (built by Nexus). */
    OUTBOUND;

    String xsdSuffix() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
