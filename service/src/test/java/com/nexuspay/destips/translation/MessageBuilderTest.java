package com.nexuspay.destips.translation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nexuspay.destips.config.DestIpsProperties;
import com.nexuspay.destips.iso20022.MessageIds;
import com.nexuspay.destips.iso20022.NexusMessage;
import com.nexuspay.destips.iso20022.XsdValidator;
import com.nexuspay.destips.journal.MessageSequence;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Every message this operator builds passes its Nexus inbound XSD and follows the Nexus rules for its fields. */
class MessageBuilderTest {

    private static final XsdValidator XSD = XsdValidator.load();
    private static final MessageBuilder B = new MessageBuilder(
            new DestIpsProperties("DIPSSGSGXXX", "FST", "SGD", null, null, null, Map.of(), null),
            new MessageSequence(), Clock.fixed(Instant.parse("2026-11-28T09:30:01.234Z"), ZoneOffset.UTC));
    private static final PaymentFacts P = new PaymentFacts("20261128NXPS08100000001NXGWSGSGXXXX", "3f2b1c9e-7a4d-4e8b-9c1a-5d6e7f8a9b0c",
            "E2E-20261128-0001", new BigDecimal("135.67"), "SGD", "NORM", "FST", "DSTSSGSGXXX", "FXPSGD0001", "DSTPSGSGXXX",
            "1234567890", "SRCPDEFFXXX");

    private static XmlDoc valid(byte[] xml, NexusMessage m) {
        assertTrue(XSD.validate(xml, m).valid(), () -> XSD.validate(xml, m).errors() + "\n" + new String(xml));
        return XmlDoc.parse(xml);
    }

    @Test
    void pacs002Statuses() {
        XmlDoc accc = valid(B.pacs002(P, "ACCC", null, "DSTPSGSGXXX"), NexusMessage.PACS_002_INBOUND);
        assertEquals("2026-11-28", accc.text("FctvIntrBkSttlmDt", "Dt"));
        assertEquals(null, accc.text("StsRsnInf", "Rsn", "Cd"));
        assertTrue(MessageIds.isWellFormed(accc.text("GrpHdr", "MsgId")));
        assertTrue(accc.text("GrpHdr", "MsgId").endsWith("DIPSSGSGXXXX"));
        XmlDoc rjct = valid(B.pacs002(P, "RJCT", "AM04", "DSTSSGSGXXX"), NexusMessage.PACS_002_INBOUND);
        assertEquals("AM04", rjct.text("StsRsnInf", "Rsn", "Cd"));
        assertEquals(null, rjct.text("FctvIntrBkSttlmDt", "Dt"));
        valid(B.pacs002(P, "PDNG", null, "DSTPSGSGXXX"), NexusMessage.PACS_002_INBOUND);
    }

    @Test
    void acmt024Answers() {
        XmlDoc found = valid(B.acmt024Found("20261128SIPSDEFFXXXSRCPDEFFXXX00001", "NXGWSGSGXXX", false, "Tan Wei Ling & Co",
                "1234567890", "T** W** L***", "DSTPSGSGXXX"), NexusMessage.ACMT_024_INBOUND);
        assertEquals("Tan Wei Ling & Co", found.text("UpdtdPtyAndAcctId", "Pty", "Nm"));
        XmlDoc verification = valid(B.acmt024NotFound("20261128SIPSDEFFXXXSRCPDEFFXXX00002", "NXGWSGSGXXX", true, "AC01"),
                NexusMessage.ACMT_024_INBOUND);
        assertEquals('2', verification.text("Assgnmt", "MsgId").charAt(14));
        assertEquals("AC01", verification.text("Rpt", "Rsn", "Cd"));
    }

    @Test
    void camt029AndAdmi002() {
        for (String conf : List.of("CNCL", "RJCR")) {
            assertEquals(conf, valid(B.camt029(P.uetr(), "NXGWSGSGXXX", conf), NexusMessage.CAMT_029_INBOUND).text("Sts", "Conf"));
        }
        XmlDoc admi = valid(B.admi002("20261128NXPS28100000001NXGWSGSGXXXX", "AG09", "No payment with UETR " + P.uetr() + " ".repeat(200)),
                NexusMessage.ADMI_002_INBOUND);
        assertEquals("AG09", admi.text("Rsn", "RjctgPtyRsn"));
    }

    @Test
    void messageIdsAreUniquePerMessage() {
        String a = XmlDoc.parse(B.pacs002(P, "ACCC", null, "DSTPSGSGXXX")).text("GrpHdr", "MsgId");
        String b = XmlDoc.parse(B.pacs002(P, "ACCC", null, "DSTPSGSGXXX")).text("GrpHdr", "MsgId");
        assertTrue(!a.equals(b));
    }
}
