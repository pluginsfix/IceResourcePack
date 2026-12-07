package pluginsfix.iceresourcepack.http;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import pluginsfix.iceresourcepack.domain.PackSnapshot;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

public final class PackHttpServer {
    private final Logger logger;
    private final AtomicReference<PackSnapshot> snapshotRef = new AtomicReference<>();

    private HttpServer server;
    private ExecutorService executor;
    private String activeBindHost = "";
    private int activePort = -1;

    public PackHttpServer(Logger logger) {
        this.logger = logger;
    }

    public synchronized void configure(boolean enabled, String bindHost, int port) throws IOException {
        if (!enabled) {
            stop();
            return;
        }
        if (server != null && activeBindHost.equals(bindHost) && activePort == port) {
            return;
        }
        stop();

        InetSocketAddress address = new InetSocketAddress(bindHost, port);
        HttpServer created = HttpServer.create(address, 64);
        ExecutorService createdExecutor = Executors.newVirtualThreadPerTaskExecutor();
        created.setExecutor(createdExecutor);
        created.createContext("/pack/", this::handleRequest);
        created.start();

        this.server = created;
        this.executor = createdExecutor;
        this.activeBindHost = bindHost;
        this.activePort = port;
        logger.info("HTTP resource pack server started on " + bindHost + ":" + port);
    }

    public synchronized void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (executor != null) {
            executor.close();
            executor = null;
        }
        activeBindHost = "";
        activePort = -1;
    }

    public void updateSnapshot(PackSnapshot snapshot) {
        snapshotRef.set(snapshot);
    }

    public Optional<PackSnapshot> currentSnapshot() {
        return Optional.ofNullable(snapshotRef.get());
    }

    public synchronized boolean isRunning() {
        return server != null;
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try (exchange) {
            String method = exchange.getRequestMethod();
            if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            PackSnapshot snapshot = snapshotRef.get();
            if (snapshot == null) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            String path = exchange.getRequestURI().getPath();
            String expectedPath = "/pack/" + snapshot.sha1Hex() + ".zip";
            if (!expectedPath.equals(path)) {
                exchange.sendResponseHeaders(404, -1);
                return;
            }

            Headers headers = exchange.getResponseHeaders();
            headers.set("Content-Type", "application/zip");
            headers.set("Cache-Control", "public, max-age=31536000, immutable");
            headers.set("Content-Disposition", "attachment; filename=\"" + snapshot.fileName() + "\"");

            if ("HEAD".equalsIgnoreCase(method)) {
                exchange.sendResponseHeaders(200, -1);
                return;
            }

            exchange.sendResponseHeaders(200, snapshot.sizeBytes());
            try (OutputStream out = exchange.getResponseBody()) {
                snapshot.writeTo(out);
            }
        }
    }
}
