package com.nexuspay.destips.payments;

import com.nexuspay.destips.config.DestIpsProperties;
import com.nexuspay.destips.domestic.DomesticClient;
import com.nexuspay.destips.domestic.SimulatedBank;
import com.nexuspay.destips.settlement.SettlementLedger;
import com.nexuspay.destips.translation.MessageBuilder;
import com.nexuspay.destips.translation.PaymentFacts;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The destination leg of a payment (spec steps 7-13), for a pacs.008 NexusPay delivered:
 *
 * <ol>
 *   <li>checks: our clearing system and currency, a member PSP (else RJCT);</li>
 *   <li>step 7-8: the Destination SAP reviews it for the FX provider; the simulated SAP reserves the FX provider's
 *       funds (no account: AC03, too little: AM04);</li>
 *   <li>step 9-10: the Destination PSP accepts it; the simulated PSP checks the creditor account (unknown AC03,
 *       closed AC04);</li>
 *   <li>step 11-12: settles, SAP to PSP, and credits the recipient;</li>
 *   <li>step 13: sends the pacs.002 (ACCC, or RJCT with the reason and who decided) to NexusPay, and the final
 *       status to the SAP and PSP that have a URL.</li>
 * </ol>
 *
 * A rejection or cancellation at any point moves no money (reservations are released). Timeouts: a SAP that does
 * not answer in time rejects with AB06, a PSP with AB05, well inside NexusPay's 60-second window.
 */
@Service
public class PaymentProcessor {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessor.class);

    private final DestIpsProperties properties;
    private final PaymentBook book;
    private final SettlementLedger ledger;
    private final SimulatedBank bank;
    private final DomesticClient domestic;
    private final MessageBuilder messages;
    private final NexusSender nexus;
    private final Clock clock;

    public PaymentProcessor(DestIpsProperties properties, PaymentBook book, SettlementLedger ledger, SimulatedBank bank,
                            DomesticClient domestic, MessageBuilder messages, NexusSender nexus, Clock clock) {
        this.properties = properties;
        this.book = book;
        this.ledger = ledger;
        this.bank = bank;
        this.domestic = domestic;
        this.messages = messages;
        this.nexus = nexus;
        this.clock = clock;
    }

    public void process(Payment p) {
        PaymentFacts f = p.facts();
        String sap = properties.sap().bic();
        // 1. Our clearing system, currency and PSP.
        if (!properties.currency().equals(f.currency())) {
            reject(p, "AM03", sap);
            return;
        }
        if (!properties.isMember(f.pspBic())) {
            reject(p, "AGNT", sap);
            return;
        }
        // 2. SAP review (steps 7-8).
        if (!p.move(Payment.State.RECEIVED, Payment.State.SAP_REVIEW)) {
            return;
        }
        DomesticClient.Decision sapDecision = sapReview(p);
        if (!sapDecision.accepted()) {
            reject(p, sapDecision.reason(), sap);
            return;
        }
        // 3. PSP acceptance (steps 9-10).
        if (!p.move(Payment.State.SAP_REVIEW, Payment.State.PSP_ACCEPTANCE)) {
            release(p); // cancelled while the SAP reviewed it
            return;
        }
        DomesticClient.Decision pspDecision = pspAcceptance(p);
        if (!pspDecision.accepted()) {
            reject(p, pspDecision.reason(), f.pspBic());
            return;
        }
        // 4. Settle (steps 11-12), unless a cancellation came first.
        if (!p.finish(Payment.State.SETTLED, "ACCC", null, f.pspBic(), clock.instant())) {
            release(p);
            return;
        }
        ledger.book(p.demo()).settle(f.uetr(), sap, f.pspBic(), f.creditorAccount(), f.amount());
        log.info("Settled {} {} to {} ({})", f.currency(), f.amount(), f.pspBic(), p.demo() ? "demo" : "live");
        // 5. Step 13.
        answer(p, messages.pacs002(f, "ACCC", null, f.pspBic()));
    }

    private DomesticClient.Decision sapReview(Payment p) {
        PaymentFacts f = p.facts();
        if (!properties.sap().simulated()) {
            return domestic.decide(properties.sap().url(), p.xml(), p.demo(), properties.sap().timeout(), "AB06");
        }
        if (!properties.sap().bic().equals(f.sapBic())) {
            return DomesticClient.Decision.rejected("AGNT");
        }
        return switch (ledger.book(p.demo()).reserve(f.uetr(), f.fxpAccount(), f.amount())) {
            case RESERVED, ALREADY_RESERVED -> DomesticClient.Decision.ACCEPTED;
            case NO_SUCH_ACCOUNT -> DomesticClient.Decision.rejected("AC03");
            case INSUFFICIENT_FUNDS -> DomesticClient.Decision.rejected("AM04");
        };
    }

    private DomesticClient.Decision pspAcceptance(Payment p) {
        PaymentFacts f = p.facts();
        String url = properties.pspUrl(f.pspBic());
        if (!url.isEmpty()) {
            return domestic.decide(url, p.xml(), p.demo(), properties.pspTimeout(), "AB05");
        }
        return bank.byAccount(f.pspBic(), f.creditorAccount())
                .map(a -> a.open() ? DomesticClient.Decision.ACCEPTED : DomesticClient.Decision.rejected("AC04"))
                .orElse(DomesticClient.Decision.rejected("AC03"));
    }

    private void reject(Payment p, String reason, String decidedBy) {
        if (!p.finish(Payment.State.REJECTED, "RJCT", reason, decidedBy, clock.instant())) {
            return;
        }
        release(p);
        log.info("Rejected {} with {} (decided by {})", p.facts().uetr(), reason, decidedBy);
        answer(p, messages.pacs002(p.facts(), "RJCT", reason, decidedBy));
    }

    private void release(Payment p) {
        ledger.book(p.demo()).release(p.facts().uetr());
    }

    /** Sends the final pacs.002 to NexusPay, then tells the SAP and PSP that have a URL. */
    private void answer(Payment p, byte[] pacs002) {
        String msgId = NexusSender.msgId("pacs002", pacs002);
        p.statusMessage(msgId, pacs002);
        book.indexStatus(msgId, p.facts().uetr());
        p.delivery(nexus.send("pacs002", pacs002, p.facts().uetr(), p.demo()));
        if (!properties.sap().simulated()) {
            domestic.notifyStatus(properties.sap().url(), pacs002, p.demo());
        }
        String psp = properties.pspUrl(p.facts().pspBic());
        if (!psp.isEmpty()) {
            domestic.notifyStatus(psp, pacs002, p.demo());
        }
    }

    /** camt.056: stops the payment if it has not ended; true if it was stopped (CNCL), false otherwise (RJCR). */
    public boolean cancel(Payment p) {
        if (!p.finish(Payment.State.CANCELLED, null, "DS24", properties.operatorBic(), clock.instant())) {
            return false;
        }
        release(p);
        log.info("Cancelled {} (camt.056)", p.facts().uetr());
        return true;
    }
}
