package com.nexuspay.destips.translation;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * What this operator needs from the transformed pacs.008 NexusPay delivers (Leg 2, Nexus outbound format).
 *
 * @param msgId          NexusPay's Message ID (the pacs.002 answers it as OrgnlMsgId)
 * @param uetr           the payment's UETR
 * @param endToEndId     echoed as OrgnlEndToEndId
 * @param amount         IntrBkSttlmAmt, already in the destination currency
 * @param currency       its currency
 * @param priority       NORM or HIGH (absent means NORM)
 * @param clearingSystem SttlmInf/ClrSys/Cd
 * @param sapBic         InstgAgt (the Destination SAP)
 * @param fxpAccount     IntrmyAgt2Acct: the FX provider's account at the Destination SAP
 * @param pspBic         CdtrAgt (the Destination PSP)
 * @param creditorAccount CdtrAcct (Othr/Id or IBAN)
 * @param sourcePspBic   DbtrAgt (the Source PSP: InstdAgt of the pacs.002)
 */
public record PaymentFacts(String msgId, String uetr, String endToEndId, BigDecimal amount, String currency, String priority,
                           String clearingSystem, String sapBic, String fxpAccount, String pspBic, String creditorAccount,
                           String sourcePspBic) {

    public static PaymentFacts read(byte[] xml) {
        XmlDoc d = XmlDoc.parse(xml);
        String amount = d.text("CdtTrfTxInf", "IntrBkSttlmAmt");
        String currency = d.first("CdtTrfTxInf", "IntrBkSttlmAmt").map(e -> e.getAttribute("Ccy")).orElse(null);
        return new PaymentFacts(
                d.text("GrpHdr", "MsgId"),
                d.text("PmtId", "UETR"),
                d.text("PmtId", "EndToEndId"),
                amount == null ? null : new BigDecimal(amount),
                currency,
                Optional.ofNullable(d.text("PmtTpInf", "InstrPrty")).orElse("NORM"),
                d.text("SttlmInf", "ClrSys", "Cd"),
                d.text("CdtTrfTxInf", "InstgAgt", "FinInstnId", "BICFI"),
                account(d, "IntrmyAgt2Acct"),
                d.text("CdtTrfTxInf", "CdtrAgt", "FinInstnId", "BICFI"),
                account(d, "CdtrAcct"),
                d.text("CdtTrfTxInf", "DbtrAgt", "FinInstnId", "BICFI"));
    }

    private static String account(XmlDoc d, String element) {
        String other = d.text(element, "Id", "Othr", "Id");
        return other != null ? other : d.text(element, "Id", "IBAN");
    }

    public boolean high() {
        return "HIGH".equals(priority);
    }
}
