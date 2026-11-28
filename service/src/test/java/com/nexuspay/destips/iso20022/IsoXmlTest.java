package com.nexuspay.destips.iso20022;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Round-trips a sample through the generated JAXB classes. */
class IsoXmlTest {

    private static final Path SAMPLES = Path.of(System.getProperty("nexus.samples", "../contracts/samples"));

    @Test
    void pacs008RoundTrip() throws Exception {
        byte[] xml = Files.readAllBytes(SAMPLES.resolve("pacs.008.001.13_inbound.xml"));
        var doc = IsoXml.read(NexusMessage.PACS_008_INBOUND, xml,
                com.nexuspay.destips.iso20022.pacs008.inbound.Document.class);
        var tx = doc.getFIToFICstmrCdtTrf().getCdtTrfTxInf();
        assertEquals("1.37740000", tx.getAgrdRate().getPreAgrdXchgRate().toPlainString());

        byte[] again = IsoXml.write(NexusMessage.PACS_008_INBOUND, doc);
        var doc2 = IsoXml.read(NexusMessage.PACS_008_INBOUND, again,
                com.nexuspay.destips.iso20022.pacs008.inbound.Document.class);
        assertEquals(tx.getPmtId().getUETR(), doc2.getFIToFICstmrCdtTrf().getCdtTrfTxInf().getPmtId().getUETR());
    }

    @Test
    void invalidMessageIsRefused() throws Exception {
        String xml = Files.readString(SAMPLES.resolve("pacs.008.001.13_inbound.xml"), StandardCharsets.UTF_8)
                .replace("<ChrgBr>DEBT</ChrgBr>", "<ChrgBr>XXXX</ChrgBr>");
        assertThrows(IsoXml.InvalidMessageException.class, () -> IsoXml.read(NexusMessage.PACS_008_INBOUND,
                xml.getBytes(StandardCharsets.UTF_8), com.nexuspay.destips.iso20022.pacs008.inbound.Document.class));
    }
}
