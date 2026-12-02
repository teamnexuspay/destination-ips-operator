package com.nexuspay.destips.payments;

import com.nexuspay.destips.translation.PaymentFacts;
import java.time.Instant;

/**
 * One payment NexusPay delivered, and where it stands. State changes are atomic (synchronized), so a camt.056
 * cancellation and the processing thread can never both win.
 */
public final class Payment {

    /** RECEIVED → SAP_REVIEW → PSP_ACCEPTANCE → SETTLED, or REJECTED / CANCELLED on the way. */
    public enum State {
        RECEIVED, SAP_REVIEW, PSP_ACCEPTANCE, SETTLED, REJECTED, CANCELLED;

        public boolean isFinal() {
            return this == SETTLED || this == REJECTED || this == CANCELLED;
        }
    }

    private final PaymentFacts facts;
    private final byte[] xml;
    private final boolean demo;
    private final Instant receivedAt;
    private State state = State.RECEIVED;
    private String status;
    private String reason;
    private String decidedBy;
    private byte[] statusMessage;
    private String statusMsgId;
    private String delivery = "NOT_SENT";
    private Instant finishedAt;

    public Payment(PaymentFacts facts, byte[] xml, boolean demo, Instant receivedAt) {
        this.facts = facts;
        this.xml = xml;
        this.demo = demo;
        this.receivedAt = receivedAt;
    }

    /** Moves on only from {@code from}; false if something else (e.g. a cancellation) got there first. */
    public synchronized boolean move(State from, State to) {
        if (state != from) {
            return false;
        }
        state = to;
        return true;
    }

    /** Ends the payment unless it already ended. */
    public synchronized boolean finish(State to, String status, String reason, String decidedBy, Instant at) {
        if (state.isFinal()) {
            return false;
        }
        this.state = to;
        this.status = status;
        this.reason = reason;
        this.decidedBy = decidedBy;
        this.finishedAt = at;
        return true;
    }

    public synchronized void statusMessage(String msgId, byte[] xml) {
        this.statusMsgId = msgId;
        this.statusMessage = xml;
    }

    public synchronized void delivery(String delivery) {
        this.delivery = delivery;
    }

    public PaymentFacts facts() { return facts; }
    public byte[] xml() { return xml; }
    public boolean demo() { return demo; }
    public Instant receivedAt() { return receivedAt; }
    public synchronized State state() { return state; }
    public synchronized String status() { return status; }
    public synchronized String reason() { return reason; }
    public synchronized String decidedBy() { return decidedBy; }
    public synchronized byte[] statusMessage() { return statusMessage; }
    public synchronized String statusMsgId() { return statusMsgId; }
    public synchronized String delivery() { return delivery; }
    public synchronized Instant finishedAt() { return finishedAt; }
}
