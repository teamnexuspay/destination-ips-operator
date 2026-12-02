package com.nexuspay.destips.endpoints;

import com.nexuspay.destips.gatewayclient.NexusGatewayClient;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Connectivity checks NexusPay and the operators call (spec 11.7). */
@RestController
public class ConnectivityController {

    private final NexusGatewayClient nexus;

    public ConnectivityController(NexusGatewayClient nexus) {
        this.nexus = nexus;
    }

    /** 200 UP; DEGRADED (still 200) when NexusPay is configured but does not answer, NOT_CONFIGURED without a gateway. */
    @GetMapping("/v1/connectivity/heartbeat")
    public ResponseEntity<Map<String, String>> heartbeat() {
        String state;
        if (!nexus.configured()) {
            state = "NOT_CONFIGURED";
        } else {
            try {
                state = nexus.heartbeat().ok() ? "UP" : "DOWN";
            } catch (NexusGatewayClient.UnavailableException e) {
                state = "DOWN";
            }
        }
        Map<String, String> body = new LinkedHashMap<>();
        body.put("status", "DOWN".equals(state) ? "DEGRADED" : "UP");
        body.put("nexus", state);
        body.put("time", Instant.now().truncatedTo(ChronoUnit.MILLIS).toString());
        return ResponseEntity.ok(body);
    }

    /** Echoes the message back: proves the chain up to here works. */
    @PostMapping("/v1/connectivity/health")
    public Map<String, Object> health(@RequestBody(required = false) Map<String, Object> request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", request == null ? null : request.get("message"));
        body.put("time", Instant.now().truncatedTo(ChronoUnit.MILLIS).toString());
        return body;
    }
}
