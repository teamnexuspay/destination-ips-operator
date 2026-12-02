package com.nexuspay.destips.domestic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nexuspay.destips.config.DestIpsProperties;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SimulatedBankTest {

    private static final DestIpsProperties.Account TAN = new DestIpsProperties.Account("DSTPSGSGXXX", "1234567890", "Tan Wei Ling", null, "MBNO", "+65-91234567", null);
    private static final DestIpsProperties.Account SHUT = new DestIpsProperties.Account("DSTPSGSGXXX", "9999999999", "Shut Ltd", "Shut", null, null, "CLOSED");
    private static final SimulatedBank BANK = new SimulatedBank(new DestIpsProperties("DIPSSGSGXXX", "FST", "SGD", null, null, null, Map.of(),
            new DestIpsProperties.Simulation(Map.of(), List.of(TAN, SHUT))));

    @Test
    void masksAsTheSpecShows() {
        assertEquals("W** L***", SimulatedBank.mask("Wei Ling"));
        assertEquals("T** W** L***", SimulatedBank.displayName(TAN));
        assertEquals("Shut", SimulatedBank.displayName(SHUT));
        assertEquals("A*", SimulatedBank.mask("A"));
    }

    @Test
    void proxiesMatchWithoutSpacesOrDashes() {
        assertTrue(BANK.byProxy("MBNO", "+65 9123 4567").isPresent());
        assertFalse(BANK.byProxy("EMAL", "+65 9123 4567").isPresent());
        assertFalse(BANK.byProxy("MBNO", null).isPresent());
    }

    @Test
    void accountsAreFoundAtTheirPsp() {
        assertTrue(BANK.byAccount("DSTPSGSGXXX", "1234567890").isPresent());
        assertTrue(BANK.byAccount(null, "1234567890").isPresent());
        assertFalse(BANK.byAccount("OTHPSGSGXXX", "1234567890").isPresent());
        assertFalse(BANK.byAccount("DSTPSGSGXXX", "9999999999").orElseThrow().open());
    }
}
