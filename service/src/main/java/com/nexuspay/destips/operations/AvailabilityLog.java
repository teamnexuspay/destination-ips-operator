package com.nexuspay.destips.operations;

import com.nexuspay.destips.translation.XmlDoc;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** System events NexusPay broadcast (admi.004), newest last: downtime of NexusPay itself or of a destination IPS. */
@Component
public class AvailabilityLog {

    /** One event: code (e.g. PNDN, PDDN), its parameters and description, when it happens and when it was received. */
    public record Event(String code, List<String> params, String description, String eventTime, Instant receivedAt) { }

    private final List<Event> events = new ArrayList<>();

    public synchronized Event record(byte[] admi004, Instant at) {
        XmlDoc d = XmlDoc.parse(admi004);
        List<String> params = d.all("EvtParam").stream().map(e -> e.getTextContent().trim()).toList();
        Event e = new Event(d.text("EvtInf", "EvtCd"), params, d.text("EvtInf", "EvtDesc"), d.text("EvtInf", "EvtTm"), at);
        events.add(e);
        return e;
    }

    public synchronized List<Event> events() {
        return new ArrayList<>(events);
    }
}
