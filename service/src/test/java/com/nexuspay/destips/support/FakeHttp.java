package com.nexuspay.destips.support;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

/** A tiny HTTP(S) server that records requests and answers by path prefix, a one-shot queue or a default. */
public final class FakeHttp implements AutoCloseable {

    public record Request(String method, String path, Map<String, String> headers, String body) {
        public String header(String name) { return headers.get(name.toLowerCase()); }
    }

    public record Answer(int status, String body, String contentType, Map<String, String> headers) {
        public static Answer json(int status, String body) { return new Answer(status, body, "application/json", Map.of()); }
    }

    private final HttpServer server;
    private final List<Request> received = new CopyOnWriteArrayList<>();
    private final Map<String, Answer> routes = new java.util.concurrent.ConcurrentHashMap<>();
    private final Deque<Answer> queue = new ConcurrentLinkedDeque<>();
    private volatile Answer fallback = Answer.json(202, "{\"status\":\"ACCEPTED_FOR_PROCESSING\"}");
    /** When true, connections are dropped without an answer, like a server that is down. */
    public volatile boolean down;
    /** Wait this long before answering (a slow participant). */
    public volatile long delayMillis;

    public FakeHttp() {
        this(null);
    }

    /** With an SSL context: HTTPS that requires a client certificate. */
    public FakeHttp(SSLContext tls) {
        try {
            if (tls == null) {
                server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } else {
                HttpsServer s = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
                s.setHttpsConfigurator(new HttpsConfigurator(tls) {
                    @Override
                    public void configure(HttpsParameters params) {
                        SSLParameters p = getSSLContext().getDefaultSSLParameters();
                        p.setNeedClientAuth(true);
                        params.setSSLParameters(p);
                    }
                });
                server = s;
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", ex -> {
            if (down) {
                ex.close();
                return;
            }
            Map<String, String> h = new HashMap<>();
            ex.getRequestHeaders().forEach((k, v) -> h.put(k.toLowerCase(), v.getFirst()));
            String path = ex.getRequestURI().toString();
            received.add(new Request(ex.getRequestMethod(), path, h, new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
            if (delayMillis > 0) {
                sleep(delayMillis);
            }
            Answer a = queue.poll();
            if (a == null) {
                a = routes.entrySet().stream().filter(e -> path.startsWith(e.getKey()))
                        .max(java.util.Comparator.comparingInt(e -> e.getKey().length())).map(Map.Entry::getValue).orElse(fallback);
            }
            byte[] out = a.body().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", a.contentType());
            a.headers().forEach((k, v) -> ex.getResponseHeaders().add(k, v));
            ex.sendResponseHeaders(a.status(), out.length == 0 ? -1 : out.length);
            if (out.length > 0) {
                ex.getResponseBody().write(out);
            }
            ex.close();
        });
        server.start();
    }

    public String url() {
        return (server instanceof HttpsServer ? "https" : "http") + "://127.0.0.1:" + server.getAddress().getPort();
    }

    public void reset() {
        received.clear();
        routes.clear();
        queue.clear();
        down = false;
        delayMillis = 0;
        fallback = Answer.json(202, "{\"status\":\"ACCEPTED_FOR_PROCESSING\"}");
    }

    public void fallback(Answer a) { fallback = a; }

    public void route(String pathPrefix, Answer a) { routes.put(pathPrefix, a); }

    /** Answers the next request with this, before routes and the default. */
    public void once(Answer a) { queue.add(a); }

    public List<Request> received() { return new ArrayList<>(received); }

    /** Waits up to 10 s for a request that matches. */
    public Request await(Predicate<Request> match) {
        long until = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < until) {
            for (Request r : received) {
                if (match.test(r)) {
                    return r;
                }
            }
            sleep(50);
        }
        fail("no matching request; got " + received.stream().map(Request::path).toList());
        return null;
    }

    /** Asserts that no matching request arrives within {@code millis}. */
    public void none(Predicate<Request> match, long millis) {
        sleep(millis);
        assertTrue(received.stream().noneMatch(match), () -> "unexpected request among " + received.stream().map(Request::path).toList());
    }

    public long count(Predicate<Request> match) {
        return received.stream().filter(match).count();
    }

    public static Predicate<Request> path(String p) {
        return r -> r.path().startsWith(p);
    }

    public static Predicate<Request> path(String p, String bodyContains) {
        return r -> r.path().startsWith(p) && r.body().contains(bodyContains);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
