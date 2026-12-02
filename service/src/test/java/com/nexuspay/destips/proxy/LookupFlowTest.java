package com.nexuspay.destips.proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nexuspay.destips.iso20022.NexusMessage;
import com.nexuspay.destips.iso20022.XsdValidator;
import com.nexuspay.destips.support.DestinationTestBase;
import com.nexuspay.destips.translation.XmlDoc;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** acmt.023 from NexusPay answered with an acmt.024 from the (simulated) proxy directory. */
class LookupFlowTest extends DestinationTestBase {

    private static final XsdValidator XSD = XsdValidator.load();

    private XmlDoc lookup(String acmt023, String verificationId) {
        assertEquals(202, post("/iso20022/acmt023", acmt023).statusCode());
        byte[] xml = toNexus("acmt024", verificationId).body().getBytes(StandardCharsets.UTF_8);
        assertTrue(XSD.validate(xml, NexusMessage.ACMT_024_INBOUND).valid(), () -> XSD.validate(xml, NexusMessage.ACMT_024_INBOUND).errors().toString());
        return XmlDoc.parse(xml);
    }

    private static String verificationId(int seq) {
        return "20261128SIPSDEFFXXXSRCPDEFFXXX" + String.format("%05d", seq);
    }

    @Test
    void knownProxyResolvesWithRealAndDisplayName() {
        int seq = nextSeq();
        XmlDoc r = lookup(sample("acmt.023.001.04_outbound.xml", seq, UUID.randomUUID()), verificationId(seq));
        assertEquals("true", r.text("Rpt", "Vrfctn"));
        assertEquals("Tan Wei Ling", r.text("UpdtdPtyAndAcctId", "Pty", "Nm"));
        assertEquals("Wei Ling T.", r.text("UpdtdPtyAndAcctId", "Acct", "Nm"));
        assertEquals("1234567890", r.text("UpdtdPtyAndAcctId", "Acct", "Id", "Othr", "Id"));
        assertEquals("DSTPSGSGXXX", r.text("UpdtdPtyAndAcctId", "Agt", "FinInstnId", "BICFI"));
        assertEquals("NXGWSGSGXXX", r.text("Assgnmt", "Assgne", "Agt", "FinInstnId", "BICFI"));
        assertEquals('1', r.text("Assgnmt", "MsgId").charAt(14));
    }

    @Test
    void displayNameIsMaskedWhenTheHolderSetNone() {
        int seq = nextSeq();
        String req = sample("acmt.023.001.04_outbound.xml", seq, UUID.randomUUID()).replace("+65-91234567", "+65 8123 4567");
        assertEquals("L** A* K**", lookup(req, verificationId(seq)).text("UpdtdPtyAndAcctId", "Acct", "Nm"));
    }

    @Test
    void unknownProxyIsANegativeAnswer() {
        int seq = nextSeq();
        String req = sample("acmt.023.001.04_outbound.xml", seq, UUID.randomUUID()).replace("+65-91234567", "+65-90000000");
        XmlDoc r = lookup(req, verificationId(seq));
        assertEquals("false", r.text("Rpt", "Vrfctn"));
        assertEquals("BE23", r.text("Rpt", "Rsn", "Cd"));
        assertNull(r.text("UpdtdPtyAndAcctId", "Pty", "Nm"));
    }
}
