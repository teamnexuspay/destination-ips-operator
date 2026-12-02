package com.nexuspay.destips.journal;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Every ISO 20022 message received or sent, in {@code message_log} (V1, in-memory database). A received Message ID is
 * recorded once: a repeat delivery (NexusPay retries on 5xx and timeouts) is recognised and not processed twice.
 */
@Component
public class MessageJournal {

    private final JdbcClient jdbc;

    public MessageJournal(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Records a received message; false if this Message ID was already received. */
    public synchronized boolean received(String messageName, String msgId, String uetr, byte[] xml) {
        if (seen("RECEIVED", msgId)) {
            return false;
        }
        insert("RECEIVED", messageName, msgId, uetr, xml);
        return true;
    }

    public synchronized void sent(String messageName, String msgId, String uetr, byte[] xml) {
        if (!seen("SENT", msgId)) {
            insert("SENT", messageName, msgId, uetr, xml);
        }
    }

    public int count(String direction) {
        return jdbc.sql("select count(*) from message_log where direction = ?").param(direction).query(Integer.class).single();
    }

    private boolean seen(String direction, String msgId) {
        return jdbc.sql("select count(*) from message_log where direction = ? and msg_id = ?").param(direction).param(msgId)
                .query(Integer.class).single() > 0;
    }

    private void insert(String direction, String messageName, String msgId, String uetr, byte[] xml) {
        jdbc.sql("insert into message_log (direction, message_name, msg_id, uetr, xml) values (?, ?, ?, ?, ?)")
                .param(direction).param(messageName).param(msgId.length() > 35 ? msgId.substring(0, 35) : msgId)
                .param(uuid(uetr)).param(new String(xml, StandardCharsets.UTF_8)).update();
    }

    private static UUID uuid(String s) {
        try {
            return s == null ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
