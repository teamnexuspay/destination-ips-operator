package com.nexuspay.destips.payments;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** The payments received, in memory, by UETR (one payment per UETR: a second pacs.008 for it is never credited). */
@Component
public class PaymentBook {

    private final Map<String, Payment> byUetr = new ConcurrentHashMap<>();
    private final Map<String, String> byStatusMsgId = new ConcurrentHashMap<>();

    /** Adds the payment; false if its UETR is already known. */
    public boolean add(Payment p) {
        return byUetr.putIfAbsent(p.facts().uetr(), p) == null;
    }

    public Optional<Payment> byUetr(String uetr) {
        return Optional.ofNullable(uetr == null ? null : byUetr.get(uetr));
    }

    /** The payment whose pacs.002 had this Message ID (for an admi.002 from NexusPay). */
    public Optional<Payment> byStatusMsgId(String msgId) {
        return Optional.ofNullable(msgId == null ? null : byStatusMsgId.get(msgId)).flatMap(this::byUetr);
    }

    void indexStatus(String msgId, String uetr) {
        byStatusMsgId.put(msgId, uetr);
    }

    public List<Payment> recent(int limit) {
        return byUetr.values().stream().sorted(Comparator.comparing(Payment::receivedAt).reversed()).limit(limit).toList();
    }
}
