package com.nexuspay.destips.endpoints;

import com.nexuspay.destips.gatewayclient.NexusGatewayClient;
import com.nexuspay.destips.iso20022.NexusMessage;
import com.nexuspay.destips.iso20022.ValidationResult;
import com.nexuspay.destips.iso20022.XsdValidator;
import com.nexuspay.destips.journal.MessageJournal;
import com.nexuspay.destips.operations.AvailabilityLog;
import com.nexuspay.destips.payments.NexusSender;
import com.nexuspay.destips.payments.Payment;
import com.nexuspay.destips.payments.PaymentBook;
import com.nexuspay.destips.payments.PaymentProcessor;
import com.nexuspay.destips.proxy.LookupService;
import com.nexuspay.destips.translation.MessageBuilder;
import com.nexuspay.destips.translation.PaymentFacts;
import com.nexuspay.destips.translation.XmlDoc;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The endpoints NexusPay delivers to (spec 11.7: {@code /iso20022/<message>}). Each message is checked against its
 * Nexus outbound XSD (HTTP 400 otherwise), recorded once by Message ID (a repeat gets 202 and is not processed again),
 * answered 202 at once, and processed in the background; the business answer goes back to NexusPay as its own message.
 */
@RestController
@RequestMapping(path = "/iso20022", consumes = {MediaType.APPLICATION_XML_VALUE, MediaType.TEXT_XML_VALUE})
public class NexusDeliveriesController {

    private static final Logger log = LoggerFactory.getLogger(NexusDeliveriesController.class);

    private final XsdValidator validator;
    private final MessageJournal journal;
    private final PaymentBook book;
    private final PaymentProcessor processor;
    private final LookupService lookups;
    private final MessageBuilder messages;
    private final NexusSender nexus;
    private final AvailabilityLog availability;
    private final Executor executor;
    private final Clock clock;

    public NexusDeliveriesController(XsdValidator validator, MessageJournal journal, PaymentBook book, PaymentProcessor processor,
                                     LookupService lookups, MessageBuilder messages, NexusSender nexus, AvailabilityLog availability,
                                     @Qualifier("processing") Executor executor, Clock clock) {
        this.validator = validator;
        this.journal = journal;
        this.book = book;
        this.processor = processor;
        this.lookups = lookups;
        this.messages = messages;
        this.nexus = nexus;
        this.availability = availability;
        this.executor = executor;
        this.clock = clock;
    }

    /** Step 6: the transformed payment. Processed through SAP review, PSP acceptance and settlement to a pacs.002. */
    @PostMapping("/pacs008")
    public ResponseEntity<Object> pacs008(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.PACS_008_OUTBOUND, xml);
        PaymentFacts f = PaymentFacts.read(xml);
        boolean demoMode = demo(demo);
        if (!journal.received("pacs.008", f.msgId(), f.uetr(), xml)) {
            return accepted(f.msgId(), demoMode, "DUPLICATE");
        }
        Payment p = new Payment(f, xml, demoMode, clock.instant());
        if (!book.add(p)) {
            // Same UETR under another Message ID: never a second credit.
            log.warn("A second pacs.008 for UETR {} was ignored", f.uetr());
            return accepted(f.msgId(), demoMode, "DUPLICATE_UETR");
        }
        executor.execute(() -> processor.process(p));
        return accepted(f.msgId(), demoMode, null);
    }

    /** Payment setup: proxy resolution or account verification, answered with an acmt.024. */
    @PostMapping("/acmt023")
    public ResponseEntity<Object> acmt023(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.ACMT_023_OUTBOUND, xml);
        String msgId = XmlDoc.parse(xml).text("Assgnmt", "MsgId");
        boolean demoMode = demo(demo);
        if (!journal.received("acmt.023", msgId, null, xml)) {
            return accepted(msgId, demoMode, "DUPLICATE");
        }
        executor.execute(() -> lookups.answer(xml, demoMode));
        return accepted(msgId, demoMode, null);
    }

    /** NexusPay asks for the status of a payment it has not heard about in time (TNNP): re-send it, or PDNG (NORM only). */
    @PostMapping("/pacs028")
    public ResponseEntity<Object> pacs028(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.PACS_028_OUTBOUND, xml);
        XmlDoc d = XmlDoc.parse(xml);
        String msgId = d.text("GrpHdr", "MsgId");
        String uetr = d.text("TxInf", "OrgnlUETR");
        boolean demoMode = demo(demo);
        if (!journal.received("pacs.028", msgId, uetr, xml)) {
            return accepted(msgId, demoMode, "DUPLICATE");
        }
        executor.execute(() -> book.byUetr(uetr).ifPresentOrElse(p -> {
            if (p.statusMessage() != null) {
                p.delivery(nexus.send("pacs002", p.statusMessage(), uetr, p.demo()));
            } else if (!p.state().isFinal() && !p.facts().high()) {
                nexus.send("pacs002", messages.pacs002(p.facts(), "PDNG", null, p.facts().pspBic()), uetr, p.demo());
            }
        }, () -> nexus.send("admi002", messages.admi002(msgId, "AG09", "No payment with UETR " + uetr), uetr, demoMode)));
        return accepted(msgId, demoMode, null);
    }

    /** A HIGH-priority payment ran out of time (DS24): stop it if it has not ended, and confirm with a camt.029. */
    @PostMapping("/camt056")
    public ResponseEntity<Object> camt056(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.CAMT_056_OUTBOUND, xml);
        XmlDoc d = XmlDoc.parse(xml);
        String id = d.text("Assgnmt", "Id");
        String uetr = d.text("TxInf", "OrgnlUETR");
        String nexusBic = d.text("Assgnmt", "Assgnr", "Agt", "FinInstnId", "BICFI");
        boolean demoMode = demo(demo);
        if (!journal.received("camt.056", id, uetr, xml)) {
            return accepted(id, demoMode, "DUPLICATE");
        }
        executor.execute(() -> book.byUetr(uetr).ifPresentOrElse(
                p -> nexus.send("camt029", messages.camt029(uetr, nexusBic, processor.cancel(p) ? "CNCL" : "RJCR"), uetr, p.demo()),
                () -> nexus.send("admi002", messages.admi002(id, "AG09", "No payment with UETR " + uetr), uetr, demoMode)));
        return accepted(id, demoMode, null);
    }

    /** A status from NexusPay (the 5-step flow's leg 5): recorded. */
    @PostMapping("/pacs002")
    public ResponseEntity<Object> pacs002(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.PACS_002_OUTBOUND, xml);
        XmlDoc d = XmlDoc.parse(xml);
        String msgId = d.text("GrpHdr", "MsgId");
        journal.received("pacs.002", msgId, d.text("TxInfAndSts", "OrgnlUETR"), xml);
        return accepted(msgId, demo(demo), null);
    }

    /** NexusPay rejected one of our messages (FF02, AG09, DS28): recorded on the payment. */
    @PostMapping("/admi002")
    public ResponseEntity<Object> admi002(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.ADMI_002_OUTBOUND, xml);
        XmlDoc d = XmlDoc.parse(xml);
        String ref = d.text("RltdRef", "Ref");
        String reason = d.text("Rsn", "RjctgPtyRsn");
        if (journal.received("admi.002", "A2" + hash(xml), null, xml)) {
            book.byStatusMsgId(ref).ifPresent(p -> p.delivery("REJECTED_BY_NEXUS_" + reason));
            log.warn("NexusPay rejected our message {} with {}", ref, reason);
        }
        return accepted(ref, demo(demo), null);
    }

    /** A system event broadcast by NexusPay (downtime of NexusPay or of a destination). */
    @PostMapping("/admi004")
    public ResponseEntity<Object> admi004(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.ADMI_004_OUTBOUND, xml);
        String id = "A4" + hash(xml);
        if (journal.received("admi.004", id, null, xml)) {
            AvailabilityLog.Event e = availability.record(xml, clock.instant());
            log.info("NexusPay event {} {}", e.code(), e.params());
        }
        return accepted(id, demo(demo), null);
    }

    /** The daily reconciliation report: recorded (the operations view lists it). */
    @PostMapping("/camt054")
    public ResponseEntity<Object> camt054(@RequestBody byte[] xml, @RequestHeader(value = NexusGatewayClient.DEMO_MODE, required = false) String demo) {
        check(NexusMessage.CAMT_054_OUTBOUND, xml);
        String msgId = XmlDoc.parse(xml).text("GrpHdr", "MsgId");
        journal.received("camt.054", msgId, null, xml);
        return accepted(msgId, demo(demo), null);
    }

    private void check(NexusMessage expected, byte[] xml) {
        ValidationResult r = validator.validate(xml, expected);
        if (!r.valid()) {
            String first = r.errors().isEmpty() ? "not a " + expected.messageName() : r.errors().getFirst().toString();
            throw new ApiException(HttpStatus.BAD_REQUEST, "TE001", "INVALID_REQUEST",
                    expected.messageName() + " outbound fails its Nexus XSD: " + first);
        }
    }

    private static boolean demo(String header) {
        return "true".equalsIgnoreCase(header);
    }

    private static ResponseEntity<Object> accepted(String reference, boolean demo, String note) {
        Map<String, String> body = note == null ? Map.of("status", "ACCEPTED_FOR_PROCESSING", "reference", reference)
                : Map.of("status", "ACCEPTED_FOR_PROCESSING", "reference", reference, "note", note);
        return ResponseEntity.status(HttpStatus.ACCEPTED).contentType(MediaType.APPLICATION_JSON)
                .header(NexusGatewayClient.DEMO_MODE, String.valueOf(demo)).body(body);
    }

    private static String hash(byte[] xml) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(xml)).substring(0, 32).toUpperCase();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String text(byte[] xml) {
        return new String(xml, StandardCharsets.UTF_8);
    }
}
