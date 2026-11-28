package com.nexuspay.destips;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nexuspay.contracts.NexusMessage;
import com.nexuspay.contracts.ValidationResult;
import com.nexuspay.contracts.XsdValidator;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Fast check (no Spring, no database) that the contract library and the shared samples agree. */
class ContractSamplesTest {

    private static final Path SAMPLES = Path.of(System.getProperty("nexus.samples", "../contracts/src/test/resources/samples"));

    @Test
    void everySampleValidates() throws Exception {
        XsdValidator validator = XsdValidator.load();
        for (NexusMessage m : NexusMessage.values()) {
            Path file = SAMPLES.resolve(m.messageName() + "_" + m.direction().name().toLowerCase() + ".xml");
            ValidationResult r = validator.validate(Files.readAllBytes(file), m.direction());
            assertTrue(r.valid(), file + " " + r.errors());
        }
    }
}
