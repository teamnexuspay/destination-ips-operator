package com.nexuspay.destips.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * The whole operator over real HTTP on the in-memory database, with a fake NexusPay gateway. The Destination SAP and
 * PSP are simulated (application.yaml's prototype data) unless a test points them at {@link #SAP} / {@link #PSP} (see
 * {@code RealParticipantsTest}). Samples are the worked example from contracts/samples with fresh IDs per test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class DestinationTestBase {

    protected static final FakeHttp HUB = new FakeHttp();
    private static final AtomicInteger SEQ = new AtomicInteger(100);

    @DynamicPropertySource
    static void hub(DynamicPropertyRegistry r) {
        r.add("nexuspay.gateway.base-url", HUB::url);
        r.add("nexuspay.gateway.retries", () -> "0");
    }

    @Autowired
    protected Environment env;

    protected final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @BeforeEach
    void resetHub() {
        HUB.reset();
    }

    protected static int nextSeq() {
        return SEQ.incrementAndGet();
    }

    /** A contracts/samples message with this test's own Message IDs, Verification ID and UETR. */
    public static String sample(String name, int seq, UUID uetr) {
        try {
            return Files.readString(Path.of("../contracts/samples", name))
                    .replace("00000001", String.format("%08d", seq))
                    .replace("XXX00001", "XXX" + String.format("%05d", seq))
                    .replace("3f2b1c9e-7a4d-4e8b-9c1a-5d6e7f8a9b0c", uetr.toString());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The worked-example payment (SGD 135.67 to account 1234567890 at DSTPSGSGXXX) with optional edits. */
    protected static String pacs008(int seq, UUID uetr, String... edits) {
        String s = sample("pacs.008.001.13_outbound.xml", seq, uetr);
        for (int i = 0; i + 1 < edits.length; i += 2) {
            s = s.replace(edits[i], edits[i + 1]);
        }
        return s;
    }

    protected String base() {
        return "http://127.0.0.1:" + env.getProperty("local.server.port");
    }

    protected HttpResponse<String> post(String path, String body) {
        return post(path, body, Map.of());
    }

    protected HttpResponse<String> post(String path, String body, Map<String, String> headers) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base() + path))
                .header("Content-Type", "application/xml").POST(HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(b::header);
        return send(b.build());
    }

    protected HttpResponse<String> get(String path) {
        return send(HttpRequest.newBuilder(URI.create(base() + path)).GET().build());
    }

    private HttpResponse<String> send(HttpRequest r) {
        try {
            return http.send(r, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** Waits for NexusPay to receive a message on this path for this UETR / reference. */
    protected static FakeHttp.Request toNexus(String kind, String contains) {
        return HUB.await(FakeHttp.path("/v1/iso20022/" + kind, contains));
    }
}
