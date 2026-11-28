package com.nexuspay.contracts;

import java.util.Arrays;
import java.util.Optional;

/**
 * The 17 Nexus message profiles, one per restrictive XSD in {@code src/main/resources/nexus/xsd}.
 * {@code idType} is the 4-character type used in the 35-character Message ID
 * ({@code YYYYMMDD NX <type> <purpose> <seq8> <sender11> X}); admi messages have none.
 */
public enum NexusMessage {
    ACMT_023_INBOUND("acmt.023.001.04", Direction.INBOUND, "AC23", "Proxy resolution or account verification request"),
    ACMT_023_OUTBOUND("acmt.023.001.04", Direction.OUTBOUND, "AC23", "Request forwarded to the Destination IPS"),
    ACMT_024_INBOUND("acmt.024.001.04", Direction.INBOUND, "AC24", "Proxy resolution or account verification response"),
    ACMT_024_OUTBOUND("acmt.024.001.04", Direction.OUTBOUND, "AC24", "Response returned to the Source IPS"),
    ADMI_002_INBOUND("admi.002.001.01", Direction.INBOUND, null, "Message reject sent by an IPSO"),
    ADMI_002_OUTBOUND("admi.002.001.01", Direction.OUTBOUND, null, "Message reject sent by Nexus (FF02, AG09, DS28)"),
    ADMI_004_INBOUND("admi.004.001.02", Direction.INBOUND, null, "System event notification from an IPSO"),
    ADMI_004_OUTBOUND("admi.004.001.02", Direction.OUTBOUND, null, "System event notification from Nexus"),
    CAMT_029_INBOUND("camt.029.001.13", Direction.INBOUND, "CA29", "Resolution of investigation (optional, Destination IPSO)"),
    CAMT_054_OUTBOUND("camt.054.001.13", Direction.OUTBOUND, "CA54", "Debit/credit notification for reconciliation"),
    CAMT_056_OUTBOUND("camt.056.001.11", Direction.OUTBOUND, "CA56", "Cancellation request sent by Nexus on TNHP expiry"),
    PACS_002_INBOUND("pacs.002.001.15", Direction.INBOUND, "PS02", "Payment status report from the Destination IPS"),
    PACS_002_OUTBOUND("pacs.002.001.15", Direction.OUTBOUND, "PS02", "Payment status report from Nexus"),
    PACS_008_INBOUND("pacs.008.001.13", Direction.INBOUND, "PS08", "Customer credit transfer from the Source IPS"),
    PACS_008_OUTBOUND("pacs.008.001.13", Direction.OUTBOUND, "PS08", "Customer credit transfer to the Destination IPS"),
    PACS_028_INBOUND("pacs.028.001.06", Direction.INBOUND, "PS28", "Payment status request from an IPSO"),
    PACS_028_OUTBOUND("pacs.028.001.06", Direction.OUTBOUND, "PS28", "Payment status request from Nexus (TNNP expiry)");

    private static final String NS_PREFIX = "urn:iso:std:iso:20022:tech:xsd:";

    private final String messageName;
    private final Direction direction;
    private final String idType;
    private final String description;

    NexusMessage(String messageName, Direction direction, String idType, String description) {
        this.messageName = messageName;
        this.direction = direction;
        this.idType = idType;
        this.description = description;
    }

    /** ISO 20022 message name and version, e.g. {@code pacs.008.001.13}. */
    public String messageName() { return messageName; }

    public Direction direction() { return direction; }

    /** Message ID type code, e.g. {@code PS08}; empty for admi messages. */
    public Optional<String> idType() { return Optional.ofNullable(idType); }

    public String description() { return description; }

    /** XML namespace of the {@code Document} root, e.g. {@code urn:iso:std:iso:20022:tech:xsd:pacs.008.001.13}. */
    public String namespace() { return NS_PREFIX + messageName; }

    /** File name of the restrictive XSD, e.g. {@code pacs.008.001.13_Nexus_inbound.xsd}. */
    public String xsdFileName() { return messageName + "_Nexus_" + direction.xsdSuffix() + ".xsd"; }

    /** Java package of the JAXB classes generated from this XSD. */
    public String jaxbPackage() {
        String[] p = messageName.split("\\.");
        return "com.nexuspay.contracts.iso." + p[0] + p[1] + "." + direction.xsdSuffix();
    }

    /** The profile for a document namespace and direction, if Nexus defines one. */
    public static Optional<NexusMessage> of(String namespace, Direction direction) {
        return Arrays.stream(values())
                .filter(m -> m.direction == direction && m.namespace().equals(namespace))
                .findFirst();
    }
}
