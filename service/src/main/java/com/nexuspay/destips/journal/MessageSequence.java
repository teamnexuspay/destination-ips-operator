package com.nexuspay.destips.journal;

import com.nexuspay.destips.iso20022.NexusMessage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/** The 8-digit sender sequence in Message IDs, one counter per message type (in memory, like everything here). */
@Component
public class MessageSequence {

    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();

    public long next(NexusMessage message) {
        return counters.computeIfAbsent(message.messageName(), k -> new AtomicLong()).updateAndGet(n -> n >= 99_999_999L ? 1 : n + 1);
    }
}
