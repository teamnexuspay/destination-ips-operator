package com.nexuspay.destips.proxy;

import com.nexuspay.destips.config.DestIpsProperties;
import com.nexuspay.destips.domestic.SimulatedBank;
import com.nexuspay.destips.payments.NexusSender;
import com.nexuspay.destips.translation.MessageBuilder;
import com.nexuspay.destips.translation.XmlDoc;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Answers an acmt.023 from NexusPay with an acmt.024 (spec 11.2.4, steps 3-4 of payment setup):
 *
 * <ul>
 *   <li>proxy resolution (Message ID purpose 1): the proxy directory finds the account, its PSP and the holder's name;
 *       not found: {@code BE23}; account closed: {@code AC04};</li>
 *   <li>account verification (purpose 2): the account at the named PSP; not found: {@code AC01}; closed: {@code AC04}.</li>
 * </ul>
 *
 * A positive answer carries the real name (Pty/Nm, for the Source PSP's screening only) and a display name for the
 * Sender (Acct/Nm), masked unless the account holder set one. The prototype's directory is {@link SimulatedBank}.
 */
@Service
public class LookupService {

    private static final Logger log = LoggerFactory.getLogger(LookupService.class);

    private final SimulatedBank bank;
    private final MessageBuilder messages;
    private final NexusSender nexus;

    public LookupService(SimulatedBank bank, MessageBuilder messages, NexusSender nexus) {
        this.bank = bank;
        this.messages = messages;
        this.nexus = nexus;
    }

    /** Builds the answer (sent by {@link #answer}). */
    public byte[] resolve(byte[] acmt023) {
        XmlDoc d = XmlDoc.parse(acmt023);
        String msgId = d.text("Assgnmt", "MsgId");
        boolean verification = msgId != null && msgId.length() > 14 && msgId.charAt(14) == '2';
        String orgnlId = d.text("Vrfctn", "Id");
        String nexusBic = d.text("Assgnmt", "Assgnr", "Agt", "FinInstnId", "BICFI");
        String proxyType = d.text("PtyAndAcctId", "Acct", "Prxy", "Tp", "Cd");
        String proxy = d.text("PtyAndAcctId", "Acct", "Prxy", "Id");
        Optional<DestIpsProperties.Account> found;
        String notFound;
        if (proxy != null) {
            found = bank.byProxy(proxyType, proxy);
            notFound = "BE23";
        } else {
            String account = Optional.ofNullable(d.text("PtyAndAcctId", "Acct", "Id", "Othr", "Id")).orElse(d.text("PtyAndAcctId", "Acct", "Id", "IBAN"));
            String psp = d.text("PtyAndAcctId", "Agt", "FinInstnId", "BICFI");
            found = bank.byAccount(psp, account);
            notFound = "AC01";
        }
        if (found.isEmpty()) {
            return messages.acmt024NotFound(orgnlId, nexusBic, verification, notFound);
        }
        DestIpsProperties.Account a = found.get();
        if (!a.open()) {
            return messages.acmt024NotFound(orgnlId, nexusBic, verification, "AC04");
        }
        return messages.acmt024Found(orgnlId, nexusBic, verification, a.name(), a.account(), SimulatedBank.displayName(a), a.psp());
    }

    public void answer(byte[] acmt023, boolean demo) {
        byte[] acmt024 = resolve(acmt023);
        String result = nexus.send("acmt024", acmt024, null, demo);
        log.info("Answered a lookup: {}", result);
    }
}
