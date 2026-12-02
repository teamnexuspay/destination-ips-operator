package com.nexuspay.destips.domestic;

import com.nexuspay.destips.gatewayclient.NexusGatewayClient;
import com.nexuspay.destips.translation.XmlDoc;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Calls a real Destination SAP or PSP, the same way source-ips-operator calls its SAP:
 *
 * <ul>
 *   <li>{@code POST <url>/iso20022/pacs008}, synchronous: a 2xx accepts unless the body is a pacs.002 with
 *       {@code TxSts} RJCT (its reason code is used); a non-2xx, or no answer within the timeout, rejects with
 *       the given timeout reason;</li>
 *   <li>{@code POST <url>/iso20022/pacs002}: the final status, in the background (best effort).</li>
 * </ul>
 */
@Component
public class DomesticClient {

    private static final Logger log = LoggerFactory.getLogger(DomesticClient.class);

    /** A participant's decision; {@code reason} is set when it rejects. */
    public record Decision(boolean accepted, String reason) {
        public static final Decision ACCEPTED = new Decision(true, null);

        public static Decision rejected(String reason) {
            return new Decision(false, reason);
        }
    }

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();

    public Decision decide(String url, byte[] pacs008, boolean demo, Duration timeout, String timeoutReason) {
        try {
            HttpResponse<byte[]> r = http.send(request(url, "/iso20022/pacs008", pacs008, demo, timeout), HttpResponse.BodyHandlers.ofByteArray());
            if (r.statusCode() / 100 != 2) {
                log.info("{} answered {}", host(url), r.statusCode());
                return Decision.rejected(timeoutReason);
            }
            String body = new String(r.body(), StandardCharsets.UTF_8);
            if (body.contains("<TxSts>RJCT</TxSts>")) {
                String reason = null;
                try {
                    reason = XmlDoc.parse(r.body()).text("StsRsnInf", "Rsn", "Cd");
                } catch (IllegalArgumentException e) {
                    // not parseable: fall back below
                }
                return Decision.rejected(reason == null ? timeoutReason : reason);
            }
            return Decision.ACCEPTED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Decision.rejected(timeoutReason);
        } catch (Exception e) {
            log.info("{} did not answer: {}", host(url), e.getClass().getSimpleName());
            return Decision.rejected(timeoutReason);
        }
    }

    /** Tells a participant the final status; failures are logged, never retried into the payment's time window. */
    public void notifyStatus(String url, byte[] pacs002, boolean demo) {
        try {
            http.send(request(url, "/iso20022/pacs002", pacs002, demo, Duration.ofSeconds(5)), HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.info("{} was not told the final status: {}", host(url), e.getClass().getSimpleName());
        }
    }

    private static HttpRequest request(String url, String path, byte[] xml, boolean demo, Duration timeout) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url.trim().replaceAll("/+$", "") + path)).timeout(timeout)
                .header("Content-Type", "application/xml").POST(HttpRequest.BodyPublishers.ofByteArray(xml));
        if (demo) {
            b.header(NexusGatewayClient.DEMO_MODE, "true");
        }
        return b.build();
    }

    private static String host(String url) {
        return URI.create(url.trim()).getHost();
    }
}
