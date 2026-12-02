package com.nexuspay.destips.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nexuspay.destips.iso20022.NexusMessage;
import com.nexuspay.destips.iso20022.XsdValidator;
import com.nexuspay.destips.settlement.SettlementLedger;
import com.nexuspay.destips.support.DestinationTestBase;
import com.nexuspay.destips.support.FakeHttp;
import com.nexuspay.destips.translation.XmlDoc;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The destination leg end to end with the simulated SAP and PSP: what NexusPay gets back, and what money moved. */
class PaymentFlowTest extends DestinationTestBase {

    private static final XsdValidator XSD = XsdValidator.load();

    @Autowired
    SettlementLedger ledger;

    private static XmlDoc valid(FakeHttp.Request r, NexusMessage m) {
        byte[] xml = r.body().getBytes(StandardCharsets.UTF_8);
        assertTrue(XSD.validate(xml, m).valid(), () -> XSD.validate(xml, m).errors() + "\n" + r.body());
        return XmlDoc.parse(xml);
    }

    private XmlDoc pay(String body, UUID uetr) {
        HttpResponse<String> r = post("/iso20022/pacs008", body);
        assertEquals(202, r.statusCode(), r.body());
        return valid(toNexus("pacs002", uetr.toString()), NexusMessage.PACS_002_INBOUND);
    }

    @Test
    void workedExampleSettlesAndAnswersAccc() {
        SettlementLedger.Book live = ledger.book(false);
        BigDecimal fxpBefore = live.fxpBalance("FXPSGD0001");
        BigDecimal pspBefore = live.positions().getOrDefault("DSTPSGSGXXX", BigDecimal.ZERO);
        int seq = nextSeq();
        UUID uetr = UUID.randomUUID();
        XmlDoc st = pay(pacs008(seq, uetr), uetr);
        assertEquals("ACCC", st.text("TxInfAndSts", "TxSts"));
        assertEquals("20261128NXPS081" + String.format("%08d", seq) + "NXGWSGSGXXXX", st.text("OrgnlGrpInf", "OrgnlMsgId"));
        assertEquals("DSTPSGSGXXX", st.text("TxInfAndSts", "InstgAgt", "FinInstnId", "BICFI"));
        assertEquals("SRCPDEFFXXX", st.text("TxInfAndSts", "InstdAgt", "FinInstnId", "BICFI"));
        assertTrue(st.text("FctvIntrBkSttlmDt", "Dt") != null);
        assertEquals(35, st.text("GrpHdr", "MsgId").length());
        // Money: the FX provider paid exactly SGD 135.67 to the PSP; the recipient was credited.
        assertEquals(fxpBefore.subtract(new BigDecimal("135.67")), live.fxpBalance("FXPSGD0001"));
        assertEquals(pspBefore.add(new BigDecimal("135.67")), live.positions().get("DSTPSGSGXXX"));
        assertTrue(get("/ops/payments/" + uetr).body().contains("\"state\":\"SETTLED\""));
        assertTrue(get("/ops/payments/" + uetr).body().contains("\"delivery\":\"DELIVERED\""));
    }

    @Test
    void closedOrUnknownCreditorAccountIsRejectedByThePsp() {
        UUID closed = UUID.randomUUID();
        XmlDoc st = pay(pacs008(nextSeq(), closed, "<Id>1234567890</Id>", "<Id>9999999999</Id>"), closed);
        assertEquals("RJCT", st.text("TxInfAndSts", "TxSts"));
        assertEquals("AC04", st.text("StsRsnInf", "Rsn", "Cd"));
        assertEquals("DSTPSGSGXXX", st.text("TxInfAndSts", "InstgAgt", "FinInstnId", "BICFI"));
        assertFalse(ledger.book(false).reserved(closed.toString()));
        UUID unknown = UUID.randomUUID();
        assertEquals("AC03", pay(pacs008(nextSeq(), unknown, "<Id>1234567890</Id>", "<Id>5555555555</Id>"), unknown)
                .text("StsRsnInf", "Rsn", "Cd"));
    }

    @Test
    void rejectionMovesNoMoney() {
        SettlementLedger.Book live = ledger.book(false);
        BigDecimal before = live.fxpBalance("FXPSGD0001");
        UUID uetr = UUID.randomUUID();
        pay(pacs008(nextSeq(), uetr, "<Id>1234567890</Id>", "<Id>9999999999</Id>"), uetr);
        assertEquals(before, live.fxpBalance("FXPSGD0001"));
    }

    @Test
    void fxProviderWithoutFundsOrAccountIsRejectedByTheSap() {
        UUID poor = UUID.randomUUID();
        XmlDoc st = pay(pacs008(nextSeq(), poor, "<Id>FXPSGD0001</Id>", "<Id>FXPSGD0009</Id>"), poor);
        assertEquals("AM04", st.text("StsRsnInf", "Rsn", "Cd"));
        assertEquals("DSTSSGSGXXX", st.text("TxInfAndSts", "InstgAgt", "FinInstnId", "BICFI"));
        assertEquals(new BigDecimal("10.00"), ledger.book(false).fxpBalance("FXPSGD0009"));
        UUID none = UUID.randomUUID();
        assertEquals("AC03", pay(pacs008(nextSeq(), none, "<Id>FXPSGD0001</Id>", "<Id>FXPSGD7777</Id>"), none).text("StsRsnInf", "Rsn", "Cd"));
    }

    @Test
    void wrongCurrencyOrNonMemberPspIsRejected() {
        UUID eur = UUID.randomUUID();
        assertEquals("AM03", pay(pacs008(nextSeq(), eur, "Ccy=\"SGD\">135.67", "Ccy=\"EUR\">135.67"), eur).text("StsRsnInf", "Rsn", "Cd"));
        UUID other = UUID.randomUUID();
        XmlDoc st = pay(pacs008(nextSeq(), other).replace("DSTPSGSGXXX", "OTHPSGSGXXX"), other);
        assertEquals("AGNT", st.text("StsRsnInf", "Rsn", "Cd"));
        assertEquals("DSTSSGSGXXX", st.text("TxInfAndSts", "InstgAgt", "FinInstnId", "BICFI"));
    }

    @Test
    void repeatsAreNeverCreditedTwice() {
        int seq = nextSeq();
        UUID uetr = UUID.randomUUID();
        String body = pacs008(seq, uetr);
        pay(body, uetr);
        HttpResponse<String> again = post("/iso20022/pacs008", body);
        assertEquals(202, again.statusCode());
        assertTrue(again.body().contains("DUPLICATE"));
        // Same UETR under another Message ID.
        HttpResponse<String> sameUetr = post("/iso20022/pacs008", pacs008(nextSeq(), uetr));
        assertTrue(sameUetr.body().contains("DUPLICATE_UETR"));
        HUB.none(r -> false, 300); // give a wrongly processed repeat time to show up
        assertEquals(1, HUB.count(FakeHttp.path("/v1/iso20022/pacs002", uetr.toString())));
    }

    @Test
    void invalidOrMockRequestsAreRefused() {
        HttpResponse<String> bad = post("/iso20022/pacs008", "<Document/>");
        assertEquals(400, bad.statusCode());
        assertTrue(bad.body().contains("TE001"));
        HttpResponse<String> mock = post("/iso20022/pacs008", pacs008(nextSeq(), UUID.randomUUID()), Map.of("X-Test-Mode", "true"));
        assertEquals(400, mock.statusCode());
        assertTrue(mock.body().contains("TE004"));
    }

    @Test
    void demoPaymentsUseTheDemoBookAndStayMarked() {
        BigDecimal liveBefore = ledger.book(false).fxpBalance("FXPSGD0002");
        BigDecimal demoBefore = ledger.book(true).fxpBalance("FXPSGD0002");
        UUID uetr = UUID.randomUUID();
        HttpResponse<String> r = post("/iso20022/pacs008", pacs008(nextSeq(), uetr, "<Id>FXPSGD0001</Id>", "<Id>FXPSGD0002</Id>"),
                Map.of("X-Demo-Mode", "true"));
        assertEquals("true", r.headers().firstValue("X-Demo-Mode").orElseThrow());
        FakeHttp.Request st = toNexus("pacs002", uetr.toString());
        assertEquals("true", st.header("X-Demo-Mode"));
        assertEquals(liveBefore, ledger.book(false).fxpBalance("FXPSGD0002"));
        assertEquals(demoBefore.subtract(new BigDecimal("135.67")), ledger.book(true).fxpBalance("FXPSGD0002"));
        assertTrue(get("/ops/payments/" + uetr).body().contains("\"mode\":\"DEMO\""));
    }

    @Test
    void statusRequestResendsTheStatusOrRejectsAnUnknownPayment() {
        int seq = nextSeq();
        UUID uetr = UUID.randomUUID();
        String msgId = pay(pacs008(seq, uetr), uetr).text("GrpHdr", "MsgId");
        assertEquals(202, post("/iso20022/pacs028", sample("pacs.028.001.06_outbound.xml", seq, uetr)).statusCode());
        HUB.await(r -> r.path().startsWith("/v1/iso20022/pacs002") && r.body().contains(uetr.toString())
                && HUB.count(FakeHttp.path("/v1/iso20022/pacs002", msgId)) == 2);
        UUID unknown = UUID.randomUUID();
        post("/iso20022/pacs028", sample("pacs.028.001.06_outbound.xml", nextSeq(), unknown));
        XmlDoc reject = valid(toNexus("admi002", unknown.toString()), NexusMessage.ADMI_002_INBOUND);
        assertEquals("AG09", reject.text("Rsn", "RjctgPtyRsn"));
    }

    @Test
    void cancellationOfAFinishedOrUnknownPaymentIsRefused() {
        int seq = nextSeq();
        UUID uetr = UUID.randomUUID();
        pay(pacs008(seq, uetr), uetr);
        post("/iso20022/camt056", sample("camt.056.001.11_outbound.xml", seq, uetr));
        XmlDoc res = valid(toNexus("camt029", uetr.toString()), NexusMessage.CAMT_029_INBOUND);
        assertEquals("RJCR", res.text("Sts", "Conf"));
        assertEquals("NXGWSGSGXXX", res.text("Assgnmt", "Assgne", "Agt", "FinInstnId", "BICFI"));
        UUID unknown = UUID.randomUUID();
        post("/iso20022/camt056", sample("camt.056.001.11_outbound.xml", nextSeq(), unknown));
        assertEquals("AG09", XmlDoc.parse(toNexus("admi002", unknown.toString()).body().getBytes(StandardCharsets.UTF_8)).text("Rsn", "RjctgPtyRsn"));
    }

    @Test
    void refusedStatusIsKeptInTheOutbox() {
        HUB.route("/v1/iso20022/pacs002", FakeHttp.Answer.json(400, "{\"reasonCode\":\"TE001\"}"));
        UUID uetr = UUID.randomUUID();
        pay(pacs008(nextSeq(), uetr), uetr);
        String ops = awaitBody("/ops/payments/" + uetr, "REFUSED_400");
        assertTrue(ops.contains("REFUSED_400"));
        assertTrue(get("/ops/outbox").body().contains(uetr.toString()));
    }

    @Test
    void nexusEventsAndRejectsAreRecorded() {
        String admi004 = sample("admi.004.001.02_outbound.xml", nextSeq(), UUID.randomUUID()).replace("PT2H", "PT" + nextSeq() + "M");
        assertEquals(202, post("/iso20022/admi004", admi004).statusCode());
        assertTrue(get("/ops/availability").body().contains("PDDN"));
        UUID uetr = UUID.randomUUID();
        String msgId = pay(pacs008(nextSeq(), uetr), uetr).text("GrpHdr", "MsgId");
        String admi002 = sample("admi.002.001.01_outbound.xml", nextSeq(), uetr);
        admi002 = admi002.replaceFirst("<Ref>[^<]*</Ref>", "<Ref>" + msgId + "</Ref>").replace("<RjctgPtyRsn>FF02", "<RjctgPtyRsn>AG09");
        assertEquals(202, post("/iso20022/admi002", admi002).statusCode());
        assertTrue(awaitBody("/ops/payments/" + uetr, "REJECTED_BY_NEXUS_").contains("REJECTED_BY_NEXUS_"));
    }

    private String awaitBody(String path, String contains) {
        long until = System.currentTimeMillis() + 5000;
        String body = "";
        while (System.currentTimeMillis() < until) {
            body = get(path).body();
            if (body.contains(contains)) {
                return body;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return body;
    }
}
