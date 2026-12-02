package com.nexuspay.destips.payments;

import com.nexuspay.destips.gatewayclient.NexusGatewayClient;
import com.nexuspay.destips.journal.MessageJournal;
import com.nexuspay.destips.translation.XmlDoc;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Sends this operator's answers to NexusPay and journals them. What NexusPay did not take (gateway not configured,
 * unreachable, or a refusal) stays in the outbox for the operations view; a pacs.028 re-sends a payment's status.
 */
@Component
public class NexusSender {

    private static final Logger log = LoggerFactory.getLogger(NexusSender.class);

    /** One message NexusPay has not accepted, and why. */
    public record Undelivered(String kind, String msgId, String uetr, String problem, Instant at) { }

    private final NexusGatewayClient nexus;
    private final MessageJournal journal;
    private final List<Undelivered> outbox = new ArrayList<>();

    public NexusSender(NexusGatewayClient nexus, MessageJournal journal) {
        this.nexus = nexus;
        this.journal = journal;
    }

    /** Sends a message; returns "DELIVERED", "NOT_CONFIGURED", "UNREACHABLE" or "REFUSED_<status>". */
    public String send(String kind, byte[] xml, String uetr, boolean demo) {
        String msgId = msgId(kind, xml);
        journal.sent(kind, msgId, uetr, xml);
        String result;
        if (!nexus.configured()) {
            result = "NOT_CONFIGURED";
        } else {
            try {
                NexusGatewayClient.Response r = nexus.post(kind, xml, demo);
                result = r.ok() ? "DELIVERED" : "REFUSED_" + r.status();
                if (!r.ok()) {
                    log.warn("NexusPay refused {} {}: {}", kind, msgId, r.status());
                }
            } catch (NexusGatewayClient.UnavailableException e) {
                result = "UNREACHABLE";
            }
        }
        if (!"DELIVERED".equals(result)) {
            synchronized (outbox) {
                outbox.add(new Undelivered(kind, msgId, uetr, result, Instant.now()));
            }
        }
        return result;
    }

    public List<Undelivered> outbox() {
        synchronized (outbox) {
            return List.copyOf(outbox);
        }
    }

    /** The Message ID of a message this operator built (admi.002 has none: its reference is used). */
    public static String msgId(String kind, byte[] xml) {
        XmlDoc d = XmlDoc.parse(xml);
        return switch (kind) {
            case "pacs002" -> d.text("GrpHdr", "MsgId");
            case "acmt024" -> d.text("Assgnmt", "MsgId");
            case "camt029" -> d.text("Assgnmt", "Id");
            default -> d.text("RltdRef", "Ref");
        };
    }
}
