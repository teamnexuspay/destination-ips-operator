package com.nexuspay.destips;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Starts the whole service on the in-memory database, as every mode runs (no NexusPay gateway configured). */
@SpringBootTest
class DestinationIpsOperatorApplicationTests {

    @Autowired
    JdbcClient jdbc;

    @Test
    void startsWithItsMigration() {
        assertEquals(0, jdbc.sql("select count(*) from message_log where msg_id = 'none'").query(Integer.class).single());
    }
}
