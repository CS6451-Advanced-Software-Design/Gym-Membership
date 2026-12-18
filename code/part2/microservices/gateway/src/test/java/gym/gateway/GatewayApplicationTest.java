package gym.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * The gateway on a random port in front of services that are asleep, as on Railway: a read waits for its service
 * to wake, and a write is answered with 503 at once instead of being sent twice.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayApplicationTest {

    static final Duration WAKE = Duration.ofMillis(1500);

    /**
     * Membership starts listening only after {@link #WAKE}, like a service waking from sleep.
     */
    static final int MEMBERSHIP = freePort();

    /**
     * Billing never starts.
     */
    static final int BILLING = freePort();

    static HttpServer membership;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("gym.services.membership", () -> "http://localhost:" + MEMBERSHIP);
        registry.add("gym.services.billing", () -> "http://localhost:" + BILLING);
        registry.add("gym.wake-timeout", () -> "10s");
    }

    @AfterAll
    static void stop() {
        if (membership != null) {
            membership.stop(0);
        }
    }

    @LocalServerPort
    int port;

    @Test
    void aReadWaitsForASleepingServiceToWake() {
        Thread.ofVirtual().start(GatewayApplicationTest::wakeMembership);

        client().get().uri("/plans")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals("X-Gateway-Route", "membership")
                .expectBody().jsonPath("$[0].planId").isEqualTo("p-1");
    }

    @Test
    void aWriteToAServiceThatIsDownIsNotRepeated() {
        long start = System.nanoTime();

        client().post().uri("/billing-runs")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().valueEquals("X-Gateway-Route", "billing");

        assertTrue(Duration.ofNanos(System.nanoTime() - start).compareTo(Duration.ofSeconds(1)) < 0);
    }

    @Test
    void theRootShowsTheSameSwaggerUiAsTheMonolith() {
        client().get().uri("/")
                .exchange()
                .expectStatus().is3xxRedirection()
                .expectHeader().value("Location", location -> assertTrue(location.contains("swagger-ui")));
        client().get().uri("/openapi.yaml")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void theSpecIsTheMonolithsWithTheGatewaysServers() throws IOException {
        String gateway = Files.readString(Path.of("src/main/resources/static/openapi.yaml"));
        String monolith = Files.readString(Path.of("../../../postman/specs/openapi.yaml"));

        assertEquals(withoutServers(monolith), withoutServers(gateway));
        assertTrue(gateway.contains("https://gym-microservices.appwrite.network"));
    }

    private static String withoutServers(String spec) {
        return spec.substring(0, spec.indexOf("servers:\n")) + spec.substring(spec.indexOf("tags:\n"));
    }

    private RestTestClient client() {
        return RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    private static void wakeMembership() {
        try {
            Thread.sleep(WAKE);
            membership = HttpServer.create(new InetSocketAddress("localhost", MEMBERSHIP), 0);
            membership.createContext("/plans", exchange -> {
                byte[] body = "[{\"planId\": \"p-1\"}]".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            membership.start();
        } catch (IOException | InterruptedException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
