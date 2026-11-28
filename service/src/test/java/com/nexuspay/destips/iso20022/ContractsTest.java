package com.nexuspay.destips.iso20022;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ContractsTest {

    private static final XsdValidator VALIDATOR = XsdValidator.load();
    private static final Path SAMPLES = Path.of(System.getProperty("nexus.samples", "../contracts/samples"));

    private static byte[] sample(NexusMessage m) throws IOException {
        String name = m.messageName() + "_" + m.direction().name().toLowerCase() + ".xml";
        return Files.readAllBytes(SAMPLES.resolve(name));
    }

    @Test
    void everySampleIsValidAgainstItsXsd() throws IOException {
        for (NexusMessage m : NexusMessage.values()) {
            ValidationResult r = VALIDATOR.validate(sample(m), m.direction());
            assertTrue(r.valid(), m + " " + r.errors());
            assertEquals(m, r.message().orElseThrow());
        }
    }

    @Test
    void brokenMessageIsRejectedWithLineNumbers() throws IOException {
        String xml = new String(sample(NexusMessage.PACS_008_INBOUND), StandardCharsets.UTF_8)
                .replace("<ChrgBr>DEBT</ChrgBr>", "<ChrgBr>XXXX</ChrgBr>");
        ValidationResult r = VALIDATOR.validate(xml.getBytes(StandardCharsets.UTF_8), Direction.INBOUND);
        assertFalse(r.valid());
        assertTrue(r.errors().getFirst().line() > 0);
    }

    @Test
    void unknownNamespaceHasNoProfile() {
        byte[] xml = "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:pacs.009.001.10\"/>"
                .getBytes(StandardCharsets.UTF_8);
        ValidationResult r = VALIDATOR.validate(xml, Direction.INBOUND);
        assertFalse(r.valid());
        assertTrue(r.message().isEmpty());
    }

    @Test
    void doctypeIsNotProcessed() {
        byte[] xml = ("<?xml version=\"1.0\"?><!DOCTYPE d [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>"
                + "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:pacs.008.001.13\">&x;</Document>")
                .getBytes(StandardCharsets.UTF_8);
        assertFalse(VALIDATOR.validate(xml, NexusMessage.PACS_008_INBOUND).valid());
    }

    @Test
    void messageIdsInSamplesAreWellFormed() throws IOException {
        // pacs/acmt/camt.054 carry it in MsgId; camt.029 and camt.056 in Assgnmt/Id.
        for (NexusMessage m : NexusMessage.values()) {
            if (m.idType().isEmpty()) continue;
            Pattern msgId = Pattern.compile("<(?:MsgId|Id)>(\\d{8}NX" + m.idType().get() + "[^<]*)</");
            Matcher x = msgId.matcher(new String(sample(m), StandardCharsets.UTF_8));
            assertTrue(x.find(), m + " has a MsgId");
            assertTrue(MessageIds.isWellFormed(x.group(1)), m + " " + x.group(1));
        }
    }

    @Test
    void buildsMessageIds() {
        String id = MessageIds.build(LocalDate.of(2026, 11, 28), NexusMessage.PACS_008_INBOUND,
                MessageIds.Purpose.DEFAULT, 1, "SIPSDEFFXXX");
        assertEquals("20261128NXPS08100000001SIPSDEFFXXXX", id);
        assertEquals(MessageIds.LENGTH, id.length());

        Clock today = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneOffset.UTC);
        Clock later = Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC);
        assertTrue(MessageIds.isAcceptable(id, today));
        assertFalse(MessageIds.isAcceptable(id, later));

        String av = MessageIds.build(LocalDate.of(2026, 11, 28), NexusMessage.ACMT_023_INBOUND,
                MessageIds.Purpose.ACCOUNT_VERIFICATION, 42, "SRCPDEFFXXX");
        assertEquals("AC23", MessageIds.parse(av).type());
        assertEquals('2', MessageIds.parse(av).purpose());

        assertThrows(IllegalArgumentException.class, () -> MessageIds.build(LocalDate.now(),
                NexusMessage.ADMI_002_INBOUND, MessageIds.Purpose.DEFAULT, 1, "SIPSDEFFXXX"));
        assertThrows(IllegalArgumentException.class, () -> MessageIds.build(LocalDate.now(),
                NexusMessage.PACS_008_INBOUND, MessageIds.Purpose.DEFAULT, 1, "SHORT"));
    }

    @Test
    void buildsVerificationIds() {
        String id = VerificationIds.build(LocalDate.of(2026, 11, 28), "SIPSDEFFXXX", "SRCPDEFFXXX", 1);
        assertEquals("20261128SIPSDEFFXXXSRCPDEFFXXX00001", id);
        assertEquals(35, id.length());
        assertTrue(VerificationIds.isWellFormed(id));
    }

    @Test
    void exchangeRateNeedsExactlyEightDecimals() {
        assertTrue(ExchangeRates.isValidRate("1.37740000"));
        assertFalse(ExchangeRates.isValidRate("1.3774"));
        assertFalse(ExchangeRates.isValidRate("1.3774000000"));   // passes the XSD, Nexus rejects it
        assertEquals("1.37740000", ExchangeRates.format(new BigDecimal("1.3774")));
        assertThrows(ArithmeticException.class, () -> ExchangeRates.format(new BigDecimal("1.377400001")));
    }

    @Test
    void destinationAmountRoundsHalfUp() {
        BigDecimal sgd = ExchangeRates.destinationAmount(new BigDecimal("98.50"), new BigDecimal("1.37740000"),
                Currency.getInstance("SGD"));
        assertEquals(new BigDecimal("135.67"), sgd);
        assertEquals(new BigDecimal("0.13"),
                ExchangeRates.destinationAmount(new BigDecimal("0.25"), new BigDecimal("0.50000000"), 2));
    }

    @Test
    void timestampsAreUtcMillis() {
        assertEquals("2026-11-28T11:15:04.120Z", NexusTime.format(Instant.parse("2026-11-28T11:15:04.12Z")));
        assertTrue(NexusTime.isValid("2026-11-28T11:15:04Z"));
        assertTrue(NexusTime.isValid("2026-11-28T11:15:04.1"));
        assertFalse(NexusTime.isValid("2026-11-28T16:45:04.120+05:30"));
        assertThrows(IllegalArgumentException.class, () -> NexusTime.parse("2026-11-28T16:45:04+05:30"));
    }

    @Test
    void uetrIsUuidV4() {
        String u = Uetrs.random();
        assertTrue(Uetrs.isValid(u));
        assertFalse(Uetrs.isValid("3F2B1C9E-7A4D-4E8B-9C1A-5D6E7F8A9B0C"));
        assertFalse(Uetrs.isValid("3f2b1c9e-7a4d-1e8b-9c1a-5d6e7f8a9b0c"));
    }

    @Test
    void statusMappingTowardsSource() {
        assertEquals(PaymentStatus.ACCC, PaymentStatus.ACWP.forwardedToSource().orElseThrow());
        assertTrue(PaymentStatus.PDNG.forwardedToSource().isEmpty());
        assertEquals(PaymentStatus.RJCT, PaymentStatus.RJCT.forwardedToSource().orElseThrow());
    }

    @Test
    void jaxbPackagesFollowTheXsdNames() {
        assertEquals("pacs.008.001.13_Nexus_inbound.xsd", NexusMessage.PACS_008_INBOUND.xsdFileName());
        assertEquals("com.nexuspay.destips.iso20022.pacs008.inbound", NexusMessage.PACS_008_INBOUND.jaxbPackage());
        assertEquals("com.nexuspay.destips.iso20022.camt056.outbound", NexusMessage.CAMT_056_OUTBOUND.jaxbPackage());
    }
}
