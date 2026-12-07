package pluginsfix.iceresourcepack.http;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import pluginsfix.iceresourcepack.domain.PackSnapshot;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;

final class PackHttpServerTest {
    private PackHttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void servesPackArchiveOverHttpAndRejectsInvalidPathsAndMethods() throws Exception {
        int port = findFreePort();
        server = new PackHttpServer(Logger.getLogger("PackHttpServerTest"));
        server.configure(true, "127.0.0.1", port);

        byte[] payload = "PK\u0003\u0004dummy-pack".getBytes(StandardCharsets.UTF_8);
        String hex = "0123456789abcdef0123456789abcdef01234567";
        PackSnapshot snapshot = new PackSnapshot(UUID.randomUUID(), "pack.zip", new byte[20], hex, payload);
        server.updateSnapshot(snapshot);

        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<byte[]> getResponse = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/pack/" + hex + ".zip")).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray()
        );
        assertThat(getResponse.statusCode()).isEqualTo(200);
        assertThat(getResponse.body()).isEqualTo(payload);
        assertThat(getResponse.headers().firstValue("Content-Type")).contains("application/zip");

        HttpResponse<Void> headResponse = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/pack/" + hex + ".zip"))
                        .method("HEAD", HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.discarding()
        );
        assertThat(headResponse.statusCode()).isEqualTo(200);

        HttpResponse<Void> notFoundResponse = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/pack/wrong.zip")).GET().build(),
                HttpResponse.BodyHandlers.discarding()
        );
        assertThat(notFoundResponse.statusCode()).isEqualTo(404);

        HttpResponse<Void> postResponse = client.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/pack/" + hex + ".zip"))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.discarding()
        );
        assertThat(postResponse.statusCode()).isEqualTo(405);
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
