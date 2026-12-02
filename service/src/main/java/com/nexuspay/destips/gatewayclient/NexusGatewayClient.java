package com.nexuspay.destips.gatewayclient;

import com.nexuspay.destips.config.DestIpsProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Calls the NexusPay destination gateway: {@code POST /v1/iso20022/pacs002|acmt024|camt029|admi002} and the heartbeat.
 * Retries 429, 502, 503, 504 and no answer with backoff; NexusPay deduplicates by Message ID, so a repeat is safe.
 *
 * <p>Prototype security: plain HTTP, or mutual TLS when {@code nexuspay.gateway.ssl-bundle} names a bundle (the hub
 * identifies the operator by its client certificate). OAuth2 and RFC 9421 signatures are left out of the prototype.
 */
@Component
public class NexusGatewayClient {

    private static final Logger log = LoggerFactory.getLogger(NexusGatewayClient.class);

    /** Marks demo traffic. No header: live. */
    public static final String DEMO_MODE = "X-Demo-Mode";

    /** What the gateway answered. */
    public record Response(int status, String body) {
        public boolean ok() { return status / 100 == 2; }
    }

    /** The gateway could not be reached, or is not configured. */
    public static class UnavailableException extends RuntimeException {
        public UnavailableException(String message, Throwable cause) { super(message, cause); }
    }

    private final DestIpsProperties.Gateway gateway;
    private final HttpClient http;

    @Autowired
    public NexusGatewayClient(DestIpsProperties properties, ObjectProvider<SslBundles> sslBundles) {
        this(properties, sslBundles::getObject);
    }

    public NexusGatewayClient(DestIpsProperties properties, Supplier<SslBundles> sslBundles) {
        this.gateway = properties.gateway();
        HttpClient.Builder b = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(gateway.timeout());
        if (StringUtils.hasText(gateway.sslBundle())) {
            b.sslContext(sslBundles.get().getBundle(gateway.sslBundle()).createSslContext());
        }
        this.http = b.build();
    }

    public boolean configured() {
        return gateway.configured();
    }

    /** Sends one ISO 20022 message, e.g. {@code post("pacs002", xml, false)}. */
    public Response post(String kind, byte[] xml, boolean demo) {
        if (!kind.matches("[a-z]{4}[0-9]{3}")) {
            throw new IllegalArgumentException("not a message kind: " + kind);
        }
        return exchange("POST", "/v1/iso20022/" + kind, xml, demo);
    }

    public Response heartbeat() {
        return exchange("GET", "/v1/connectivity/heartbeat", null, false);
    }

    private Response exchange(String method, String path, byte[] body, boolean demo) {
        if (!configured()) {
            throw new UnavailableException("NexusPay gateway URL not configured", null);
        }
        URI uri = URI.create(gateway.baseUrl().toString().replaceAll("/+$", "") + path);
        int attempts = Math.max(0, gateway.retries()) + 1;
        for (int attempt = 1; ; attempt++) {
            HttpRequest.Builder b = HttpRequest.newBuilder(uri).timeout(gateway.timeout())
                    .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
            if (body != null) {
                b.header("Content-Type", "application/xml");
            }
            if (demo) {
                b.header(DEMO_MODE, "true");
            }
            try {
                HttpResponse<String> r = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int s = r.statusCode();
                if (attempt < attempts && (s == 429 || s == 502 || s == 503 || s == 504)) {
                    log.info("NexusPay answered {} to {}; retrying", s, path);
                    pause(attempt);
                    continue;
                }
                return new Response(s, r.body());
            } catch (IOException e) {
                if (attempt >= attempts) {
                    throw new UnavailableException("NexusPay gateway unreachable: " + e.getMessage(), e);
                }
                pause(attempt);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new UnavailableException("interrupted", e);
            }
        }
    }

    private static void pause(int attempt) {
        try {
            Thread.sleep(Duration.ofMillis(250L << (attempt - 1)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
