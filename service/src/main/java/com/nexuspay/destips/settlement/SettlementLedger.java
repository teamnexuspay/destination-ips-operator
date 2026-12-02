package com.nexuspay.destips.settlement;

import com.nexuspay.destips.config.DestIpsProperties;
import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * The destination leg's money, in memory, with a separate book for demo traffic (the live book is untouched by demos).
 *
 * <ul>
 *   <li>FX provider accounts at the simulated Destination SAP: funds are reserved when the SAP approves a payment,
 *       then either paid out on settlement or released on reject/cancel. Never a partial payment.</li>
 *   <li>Settlement positions of the participants in this IPS: settling moves the amount from the SAP to the PSP.</li>
 *   <li>Recipient accounts at simulated PSPs: credited on settlement (step 12).</li>
 * </ul>
 */
@Component
public class SettlementLedger {

    /** Why a reservation failed. */
    public enum Outcome { RESERVED, ALREADY_RESERVED, NO_SUCH_ACCOUNT, INSUFFICIENT_FUNDS }

    /** One book (LIVE or DEMO). */
    public static final class Book {
        private final Map<String, BigDecimal> fxpAccounts = new ConcurrentHashMap<>();
        private final Map<String, Reservation> reservations = new ConcurrentHashMap<>();
        private final Map<String, BigDecimal> positions = new ConcurrentHashMap<>();
        private final Map<String, BigDecimal> recipients = new ConcurrentHashMap<>();

        record Reservation(String fxpAccount, BigDecimal amount) { }

        Book(Map<String, BigDecimal> seed) {
            fxpAccounts.putAll(seed);
        }

        public synchronized Outcome reserve(String uetr, String fxpAccount, BigDecimal amount) {
            if (reservations.containsKey(uetr)) {
                return Outcome.ALREADY_RESERVED;
            }
            BigDecimal balance = fxpAccount == null ? null : fxpAccounts.get(fxpAccount);
            if (balance == null) {
                return Outcome.NO_SUCH_ACCOUNT;
            }
            if (balance.compareTo(amount) < 0) {
                return Outcome.INSUFFICIENT_FUNDS;
            }
            fxpAccounts.put(fxpAccount, balance.subtract(amount));
            reservations.put(uetr, new Reservation(fxpAccount, amount));
            return Outcome.RESERVED;
        }

        /** Gives a reservation back (reject or cancel). */
        public synchronized void release(String uetr) {
            Reservation r = reservations.remove(uetr);
            if (r != null) {
                fxpAccounts.merge(r.fxpAccount(), r.amount(), BigDecimal::add);
            }
        }

        /** Step 11: SAP pays the PSP; the reservation (if the SAP is simulated) is consumed; the recipient is credited. */
        public synchronized void settle(String uetr, String sapBic, String pspBic, String recipientAccount, BigDecimal amount) {
            reservations.remove(uetr);
            positions.merge(sapBic, amount.negate(), BigDecimal::add);
            positions.merge(pspBic, amount, BigDecimal::add);
            if (recipientAccount != null) {
                recipients.merge(pspBic + "/" + recipientAccount, amount, BigDecimal::add);
            }
        }

        public BigDecimal fxpBalance(String account) {
            return fxpAccounts.get(account);
        }

        public boolean reserved(String uetr) {
            return reservations.containsKey(uetr);
        }

        public Map<String, BigDecimal> fxpAccounts() { return new TreeMap<>(fxpAccounts); }
        public Map<String, BigDecimal> positions() { return new TreeMap<>(positions); }
        public Map<String, BigDecimal> recipients() { return new TreeMap<>(recipients); }
    }

    private final Book live;
    private final Book demo;

    public SettlementLedger(DestIpsProperties properties) {
        this.live = new Book(properties.simulation().fxpAccounts());
        this.demo = new Book(properties.simulation().fxpAccounts());
    }

    public Book book(boolean demoMode) {
        return demoMode ? demo : live;
    }
}
