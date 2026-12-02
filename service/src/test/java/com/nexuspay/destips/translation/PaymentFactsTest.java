package com.nexuspay.destips.translation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PaymentFactsTest {

    @Test
    void readsTheWorkedExample() throws IOException {
        PaymentFacts f = PaymentFacts.read(Files.readAllBytes(Path.of("../contracts/samples/pacs.008.001.13_outbound.xml")));
        assertEquals("20261128NXPS08100000001NXGWSGSGXXXX", f.msgId());
        assertEquals("3f2b1c9e-7a4d-4e8b-9c1a-5d6e7f8a9b0c", f.uetr());
        assertEquals(new BigDecimal("135.67"), f.amount());
        assertEquals("SGD", f.currency());
        assertEquals("FST", f.clearingSystem());
        assertEquals("DSTSSGSGXXX", f.sapBic());
        assertEquals("FXPSGD0001", f.fxpAccount());
        assertEquals("DSTPSGSGXXX", f.pspBic());
        assertEquals("1234567890", f.creditorAccount());
        assertEquals("SRCPDEFFXXX", f.sourcePspBic());
        assertFalse(f.high());
    }
}
