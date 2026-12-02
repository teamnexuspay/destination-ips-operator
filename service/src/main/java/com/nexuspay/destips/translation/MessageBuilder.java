package com.nexuspay.destips.translation;

import com.nexuspay.destips.iso20022.MessageIds;
import com.nexuspay.destips.iso20022.NexusMessage;
import com.nexuspay.destips.iso20022.NexusTime;
import com.nexuspay.destips.journal.MessageSequence;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Builds the messages this operator sends to NexusPay (Nexus inbound format) from the templates in
 * {@code resources/templates}. Every output is checked against its XSD by MessageBuilderTest; values are XML-escaped.
 */
@Component
public class MessageBuilder {

    private static final String REASON = "\n      <StsRsnInf>\n        <Rsn>\n          <Cd>%s</Cd>\n        </Rsn>\n      </StsRsnInf>";
    private static final String SETTLED = "\n      <FctvIntrBkSttlmDt>\n        <Dt>%s</Dt>\n      </FctvIntrBkSttlmDt>";
    private static final String FOUND = "\n      <UpdtdPtyAndAcctId>\n        <Pty>\n          <Nm>%s</Nm>\n        </Pty>\n        <Acct>\n"
            + "          <Id>\n            <Othr>\n              <Id>%s</Id>\n            </Othr>\n          </Id>\n          <Nm>%s</Nm>\n"
            + "        </Acct>\n        <Agt>\n          <FinInstnId>\n            <BICFI>%s</BICFI>\n          </FinInstnId>\n"
            + "        </Agt>\n      </UpdtdPtyAndAcctId>";
    private static final String NOT_FOUND = "\n      <Rsn>\n        <Cd>%s</Cd>\n      </Rsn>";

    private final String operatorBic;
    private final MessageSequence sequence;
    private final Clock clock;
    private final Map<String, String> templates = new HashMap<>();

    public MessageBuilder(com.nexuspay.destips.config.DestIpsProperties properties, MessageSequence sequence, Clock clock) {
        this.operatorBic = properties.operatorBic();
        this.sequence = sequence;
        this.clock = clock;
    }

    /** A payment status for NexusPay. {@code reason} only for RJCT; the settlement date only for ACCC. */
    public byte[] pacs002(PaymentFacts p, String status, String reason, String decidedBy) {
        Map<String, String> v = new HashMap<>();
        v.put("msgId", id(NexusMessage.PACS_002_INBOUND, MessageIds.Purpose.DEFAULT));
        v.put("created", now());
        v.put("orgnlMsgId", p.msgId());
        v.put("endToEndId", p.endToEndId());
        v.put("uetr", p.uetr());
        v.put("status", status);
        v.put("reason", reason == null ? "" : REASON.formatted(XmlDoc.escape(reason)));
        v.put("settled", "ACCC".equals(status) ? SETTLED.formatted(LocalDate.now(clock.withZone(ZoneOffset.UTC))) : "");
        v.put("instgAgt", decidedBy);
        v.put("instdAgt", p.sourcePspBic());
        return render("pacs002.xml", v);
    }

    /** A positive proxy resolution or account verification. */
    public byte[] acmt024Found(String orgnlId, String assignee, boolean accountVerification, String name, String account,
                               String displayName, String pspBic) {
        Map<String, String> v = acmt024(orgnlId, assignee, accountVerification);
        v.put("verified", "true");
        v.put("result", FOUND.formatted(XmlDoc.escape(name), XmlDoc.escape(account), XmlDoc.escape(displayName), pspBic));
        return render("acmt024.xml", v);
    }

    /** A negative answer with its reason (e.g. BE23 unknown proxy, AC01 wrong account, AC04 closed). */
    public byte[] acmt024NotFound(String orgnlId, String assignee, boolean accountVerification, String reason) {
        Map<String, String> v = acmt024(orgnlId, assignee, accountVerification);
        v.put("verified", "false");
        v.put("result", NOT_FOUND.formatted(reason));
        return render("acmt024.xml", v);
    }

    private Map<String, String> acmt024(String orgnlId, String assignee, boolean accountVerification) {
        Map<String, String> v = new HashMap<>();
        v.put("msgId", id(NexusMessage.ACMT_024_INBOUND, accountVerification ? MessageIds.Purpose.ACCOUNT_VERIFICATION : MessageIds.Purpose.DEFAULT));
        v.put("created", now());
        v.put("assigner", operatorBic);
        v.put("assignee", assignee);
        v.put("orgnlId", XmlDoc.escape(orgnlId));
        return v;
    }

    /** The answer to a camt.056: CNCL (stopped) or RJCR (could not be stopped: already settled or rejected). */
    public byte[] camt029(String uetr, String assignee, String confirmation) {
        Map<String, String> v = new HashMap<>();
        v.put("msgId", id(NexusMessage.CAMT_029_INBOUND, MessageIds.Purpose.DEFAULT));
        v.put("assigner", operatorBic);
        v.put("assignee", assignee);
        v.put("created", now());
        v.put("confirmation", confirmation);
        v.put("uetr", uetr);
        return render("camt029.xml", v);
    }

    /** A technical reject of a message NexusPay sent (AG09: cannot correlate it). */
    public byte[] admi002(String ref, String reason, String description) {
        Map<String, String> v = new HashMap<>();
        v.put("ref", XmlDoc.escape(ref));
        v.put("reason", reason);
        v.put("created", now());
        v.put("description", XmlDoc.escape(description.length() > 105 ? description.substring(0, 105) : description));
        return render("admi002.xml", v);
    }

    private String id(NexusMessage m, MessageIds.Purpose purpose) {
        return MessageIds.build(clock, m, purpose, sequence.next(m), operatorBic);
    }

    private String now() {
        return NexusTime.format(clock.instant());
    }

    private byte[] render(String name, Map<String, String> values) {
        String s = templates.computeIfAbsent(name, MessageBuilder::load);
        for (Map.Entry<String, String> e : values.entrySet()) {
            s = s.replace("${" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
        }
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static String load(String name) {
        try (InputStream in = MessageBuilder.class.getResourceAsStream("/templates/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | NullPointerException e) {
            throw new IllegalStateException("missing template " + name, e);
        }
    }
}
