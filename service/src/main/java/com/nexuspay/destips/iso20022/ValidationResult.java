package com.nexuspay.destips.iso20022;

import java.util.List;
import java.util.Optional;

/**
 * Result of an XSD check. An invalid inbound message is refused with HTTP 400 at the Nexus
 * gateway, with no ISO 20022 answer.
 *
 * @param message the profile that was applied; empty if the namespace has no Nexus XSD
 * @param errors  schema errors, empty when valid
 */
public record ValidationResult(Optional<NexusMessage> message, List<Error> errors) {

    public ValidationResult {
        errors = List.copyOf(errors);
    }

    public boolean valid() { return message.isPresent() && errors.isEmpty(); }

    /** One schema error with its position in the document. */
    public record Error(int line, int column, String text) {
        @Override public String toString() { return "line " + line + ":" + column + " " + text; }
    }
}
