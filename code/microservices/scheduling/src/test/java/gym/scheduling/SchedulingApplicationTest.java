package gym.scheduling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * The whole Scheduling service on a random port, calling stand-ins for the Membership and Billing services over
 * real HTTP: booking, cancelling and marking attendance each cross a service boundary, as they will in Compose.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SchedulingApplicationTest {

    record ClassJson(String classId) {
    }

    record BookingJson(String bookingId) {
    }

    @TempDir
    static Path data;

    static final List<String> REQUESTS = new ArrayList<>();
    static final HttpServer OTHER_SERVICES = otherServices();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String address = "http://localhost:" + OTHER_SERVICES.getAddress().getPort();
        registry.add("gym.persistence.directory", data::toString);
        registry.add("gym.services.membership", () -> address);
        registry.add("gym.services.billing", () -> address);
    }

    @AfterAll
    static void stop() {
        OTHER_SERVICES.stop(0);
    }

    @LocalServerPort
    int port;

    @Test
    void bookingAndCancellingAskMembershipAndBilling() {
        RestTestClient client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        ClassJson gymClass = client.post().uri("/classes").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\": \"Spin\", \"startTime\": \"2030-01-01T18:00:00\", \"capacity\": 1, \"premium\": true}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody(ClassJson.class)
                .returnResult().getResponseBody();

        BookingJson booking = client.post().uri("/classes/{classId}/bookings", gymClass.classId())
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"memberId\": \"m-1\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody(BookingJson.class)
                .returnResult().getResponseBody();
        String bookingId = booking.bookingId();

        client.get().uri("/classes")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].placesLeft").isEqualTo(0);

        client.post().uri("/bookings/{bookingId}/cancel", bookingId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CANCELLED");

        assertEquals(List.of("GET /memberships", "GET /memberships/ms-1/access",
                "POST /memberships/ms-1/bookings", "POST /charges"), REQUESTS);
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    /**
     * Answers the requests booking and cancelling make, as the real Membership and Billing services would.
     */
    private static HttpServer otherServices() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/memberships", exchange -> answer(exchange,
                    exchange.getRequestURI().getPath().endsWith("/access")
                            ? "{\"membershipId\": \"ms-1\", \"memberId\": \"m-1\", \"plan\": \"MONTHLY\", "
                                    + "\"status\": \"ACTIVE\", \"canBook\": true, \"paysLateCancellationFee\": true}"
                            : "[{\"membershipId\": \"ms-1\", \"status\": \"ACTIVE\"}]"));
            server.createContext("/charges", exchange -> answer(exchange, "{}"));
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void answer(HttpExchange exchange, String json) throws IOException {
        REQUESTS.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
        exchange.getRequestBody().readAllBytes();
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(exchange.getRequestMethod().equals("POST") ? 201 : 200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
