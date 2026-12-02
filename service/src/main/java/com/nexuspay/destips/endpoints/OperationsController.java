package com.nexuspay.destips.endpoints;

import com.nexuspay.destips.operations.AvailabilityLog;
import com.nexuspay.destips.payments.NexusSender;
import com.nexuspay.destips.payments.Payment;
import com.nexuspay.destips.payments.PaymentBook;
import com.nexuspay.destips.settlement.SettlementLedger;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The operator's own view (no personal data): payments and their outcome, balances, NexusPay events, unsent messages. */
@RestController
@RequestMapping("/ops")
public class OperationsController {

    /** A payment's outcome. {@code delivery}: whether NexusPay took the pacs.002. */
    public record PaymentView(String uetr, String msgId, String state, String status, String reason, String decidedBy,
                              String amount, String currency, String priority, String psp, String mode, String delivery,
                              String receivedAt, String finishedAt) {
        static PaymentView of(Payment p) {
            return new PaymentView(p.facts().uetr(), p.facts().msgId(), p.state().name(), p.status(), p.reason(), p.decidedBy(),
                    p.facts().amount() == null ? null : p.facts().amount().toPlainString(), p.facts().currency(), p.facts().priority(),
                    p.facts().pspBic(), p.demo() ? "DEMO" : "LIVE", p.delivery(), p.receivedAt().toString(),
                    p.finishedAt() == null ? null : p.finishedAt().toString());
        }
    }

    private final PaymentBook book;
    private final SettlementLedger ledger;
    private final AvailabilityLog availability;
    private final NexusSender nexus;

    public OperationsController(PaymentBook book, SettlementLedger ledger, AvailabilityLog availability, NexusSender nexus) {
        this.book = book;
        this.ledger = ledger;
        this.availability = availability;
        this.nexus = nexus;
    }

    @GetMapping("/payments")
    public List<PaymentView> payments(@RequestParam(defaultValue = "50") int limit) {
        return book.recent(Math.max(1, Math.min(limit, 500))).stream().map(PaymentView::of).toList();
    }

    @GetMapping("/payments/{uetr}")
    public PaymentView payment(@PathVariable String uetr) {
        return book.byUetr(uetr).map(PaymentView::of)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "TE005", "NOT_FOUND", "no payment with that UETR"));
    }

    /** FX provider balances at the simulated SAP, participants' settlement positions and recipient credits. */
    @GetMapping("/settlement/accounts")
    public Map<String, Map<String, BigDecimal>> accounts(@RequestParam(defaultValue = "LIVE") String mode) {
        SettlementLedger.Book b = ledger.book("DEMO".equalsIgnoreCase(mode));
        Map<String, Map<String, BigDecimal>> out = new LinkedHashMap<>();
        out.put("fxpAccounts", b.fxpAccounts());
        out.put("positions", b.positions());
        out.put("recipients", b.recipients());
        return out;
    }

    @GetMapping("/availability")
    public List<AvailabilityLog.Event> availability() {
        return availability.events();
    }

    /** Messages NexusPay has not taken (gateway not configured, unreachable or refused). */
    @GetMapping("/outbox")
    public List<NexusSender.Undelivered> outbox() {
        return nexus.outbox();
    }
}
