package com.nexuspay.destips.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nexuspay.destips.settlement.SettlementLedger;
import com.nexuspay.destips.support.DestinationTestBase;
import com.nexuspay.destips.support.FakeHttp;
import com.nexuspay.destips.translation.XmlDoc;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * With a real Destination SAP and PSP (fakes over HTTP), as destination-sap and destination-psp will be called:
 * synchronous review and acceptance, timeouts, final status notices, and a cancellation racing the PSP.
 */
class RealParticipantsTest extends DestinationTestBase {

    static final FakeHttp SAP = new FakeHttp();
    static final FakeHttp PSP = new FakeHttp();

    @DynamicPropertySource
    static void participants(DynamicPropertyRegistry r) {
        r.add("nexuspay.sap.url", SAP::url);
        r.add("nexuspay.sap.timeout", () -> "PT1S");
        r.add("nexuspay.psps.DSTPSGSGXXX", PSP::url);
        r.add("nexuspay.psp-timeout", () -> "PT1S");
    }

    @Autowired
    SettlementLedger ledger;

    @BeforeEach
    void resetParticipants() {
        SAP.reset();
        PSP.reset();
    }

    private static String rjct(String reason) {
        return "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:pacs.002.001.15\"><FIToFIPmtStsRpt><TxInfAndSts><TxSts>RJCT</TxSts>"
                + "<StsRsnInf><Rsn><Cd>" + reason + "</Cd></Rsn></StsRsnInf></TxInfAndSts></FIToFIPmtStsRpt></Document>";
    }

    private static XmlDoc doc(FakeHttp.Request r) {
        return XmlDoc.parse(r.body().getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void sapAndPspAcceptThenBothAreToldTheFinalStatus() {
        UUID uetr = UUID.randomUUID();
        post("/iso20022/pacs008", pacs008(nextSeq(), uetr), Map.of("X-Demo-Mode", "true"));
        assertEquals("ACCC", doc(toNexus("pacs002", uetr.toString())).text("TxInfAndSts", "TxSts"));
        FakeHttp.Request review = SAP.await(FakeHttp.path("/iso20022/pacs008", uetr.toString()));
        assertEquals("true", review.header("X-Demo-Mode"));
        PSP.await(FakeHttp.path("/iso20022/pacs008", uetr.toString()));
        SAP.await(FakeHttp.path("/iso20022/pacs002", "ACCC"));
        PSP.await(FakeHttp.path("/iso20022/pacs002", "ACCC"));
        // The real SAP keeps the FX provider's balance: settlement here moves only the participants' positions.
        assertTrue(ledger.book(true).positions().get("DSTPSGSGXXX").compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    void sapRejectionStopsThePaymentBeforeThePsp() {
        SAP.route("/iso20022/pacs008", new FakeHttp.Answer(200, rjct("RR04"), "application/xml", Map.of()));
        UUID uetr = UUID.randomUUID();
        post("/iso20022/pacs008", pacs008(nextSeq(), uetr));
        XmlDoc st = doc(toNexus("pacs002", uetr.toString()));
        assertEquals("RR04", st.text("StsRsnInf", "Rsn", "Cd"));
        assertEquals("DSTSSGSGXXX", st.text("TxInfAndSts", "InstgAgt", "FinInstnId", "BICFI"));
        PSP.none(FakeHttp.path("/iso20022/pacs008", uetr.toString()), 200);
    }

    @Test
    void silentParticipantsRejectWithTheirTimeoutCodes() {
        SAP.route("/iso20022/pacs008", FakeHttp.Answer.json(500, "{}"));
        UUID sapDown = UUID.randomUUID();
        post("/iso20022/pacs008", pacs008(nextSeq(), sapDown));
        assertEquals("AB06", doc(toNexus("pacs002", sapDown.toString())).text("StsRsnInf", "Rsn", "Cd"));
        SAP.reset();
        PSP.down = true;
        UUID pspDown = UUID.randomUUID();
        post("/iso20022/pacs008", pacs008(nextSeq(), pspDown));
        XmlDoc st = doc(toNexus("pacs002", pspDown.toString()));
        assertEquals("AB05", st.text("StsRsnInf", "Rsn", "Cd"));
        assertEquals("DSTPSGSGXXX", st.text("TxInfAndSts", "InstgAgt", "FinInstnId", "BICFI"));
    }

    @Test
    void cancellationWhileThePspDecidesStopsThePayment() {
        PSP.delayMillis = 700;
        int seq = nextSeq();
        UUID uetr = UUID.randomUUID();
        BigDecimal pspBefore = ledger.book(false).positions().getOrDefault("DSTPSGSGXXX", BigDecimal.ZERO);
        post("/iso20022/pacs008", pacs008(seq, uetr));
        PSP.await(FakeHttp.path("/iso20022/pacs008", uetr.toString()));
        post("/iso20022/camt056", sample("camt.056.001.11_outbound.xml", seq, uetr));
        assertEquals("CNCL", doc(toNexus("camt029", uetr.toString())).text("Sts", "Conf"));
        HUB.none(FakeHttp.path("/v1/iso20022/pacs002", uetr.toString()), 1200);
        assertEquals(pspBefore, ledger.book(false).positions().getOrDefault("DSTPSGSGXXX", BigDecimal.ZERO));
        assertTrue(get("/ops/payments/" + uetr).body().contains("\"state\":\"CANCELLED\""));
    }
}
