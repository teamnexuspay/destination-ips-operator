package com.nexuspay.destips.settlement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.nexuspay.destips.config.DestIpsProperties;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SettlementLedgerTest {

    private static SettlementLedger ledger() {
        return new SettlementLedger(new DestIpsProperties("DIPSSGSGXXX", "FST", "SGD", null, null, null, Map.of(),
                new DestIpsProperties.Simulation(Map.of("FXP1", new BigDecimal("200.00")), null)));
    }

    @Test
    void reserveSettleAndRelease() {
        SettlementLedger.Book b = ledger().book(false);
        assertEquals(SettlementLedger.Outcome.RESERVED, b.reserve("u1", "FXP1", new BigDecimal("135.67")));
        assertEquals(SettlementLedger.Outcome.ALREADY_RESERVED, b.reserve("u1", "FXP1", new BigDecimal("135.67")));
        assertEquals(SettlementLedger.Outcome.INSUFFICIENT_FUNDS, b.reserve("u2", "FXP1", new BigDecimal("100.00")));
        assertEquals(SettlementLedger.Outcome.NO_SUCH_ACCOUNT, b.reserve("u3", "FXP9", BigDecimal.ONE));
        b.settle("u1", "SAP", "PSP", "123", new BigDecimal("135.67"));
        assertEquals(new BigDecimal("64.33"), b.fxpBalance("FXP1"));
        assertEquals(new BigDecimal("-135.67"), b.positions().get("SAP"));
        assertEquals(new BigDecimal("135.67"), b.positions().get("PSP"));
        assertEquals(new BigDecimal("135.67"), b.recipients().get("PSP/123"));
        assertFalse(b.reserved("u1"));
        assertEquals(SettlementLedger.Outcome.RESERVED, b.reserve("u4", "FXP1", new BigDecimal("64.33")));
        b.release("u4");
        b.release("u4");
        assertEquals(new BigDecimal("64.33"), b.fxpBalance("FXP1"));
    }

    @Test
    void demoBookIsSeparate() {
        SettlementLedger l = ledger();
        l.book(true).reserve("u1", "FXP1", new BigDecimal("50.00"));
        assertEquals(new BigDecimal("200.00"), l.book(false).fxpBalance("FXP1"));
        assertEquals(new BigDecimal("150.00"), l.book(true).fxpBalance("FXP1"));
    }
}
