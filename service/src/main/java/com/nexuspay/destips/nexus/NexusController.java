package com.nexuspay.destips.nexus;

import com.nexuspay.destips.iso20022.NexusMessage;
import java.util.Arrays;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lists the Nexus message profiles this service can validate. Doubles as a smoke test of the wiring. */
@RestController
@RequestMapping("/api/nexus")
public class NexusController {

    /** One Nexus message profile. */
    public record MessageProfile(String message, String direction, String xsd, String description) { }

    @GetMapping("/messages")
    public List<MessageProfile> messages() {
        return Arrays.stream(NexusMessage.values())
                .map(m -> new MessageProfile(m.messageName(), m.direction().name(), m.xsdFileName(), m.description()))
                .toList();
    }
}
