package gym.membership;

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
 * The whole Membership service on a random port, calling a stand-in for the Member and Billing services over
 * real HTTP: a sign-up crosses all three, as it will in Compose.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MembershipApplicationTest {

    @TempDir
    static Path data;

    static final List<String> REQUESTS = new ArrayList<>();
    static final HttpServer OTHER_SERVICES = otherServices();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String address = "http://localhost:" + OTHER_SERVICES.getAddress().getPort();
        registry.add("gym.persistence.directory", data::toString);
        registry.add("gym.services.member", () -> address);
        registry.add("gym.services.billing", () -> address);
    }

    @AfterAll
    static void stop() {
        OTHER_SERVICES.stop(0);
    }

    @LocalServerPort
    int port;

    @Test
    void aSignUpRegistersTheMemberWithTheMemberServiceAndIsBilledByTheBillingService() {
        RestTestClient client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        client.post().uri("/memberships").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\", \"plan\": \"MONTHLY\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.membership.memberId").isEqualTo("m-1")
                .jsonPath("$.membership.status").isEqualTo("TRIAL")
                .jsonPath("$.firstInvoice.total").isEqualTo(43.5)
                .jsonPath("$.firstInvoice.status").isEqualTo("PAID");

        assertEquals(List.of("GET /members", "POST /members", "POST /invoices/first-month"), REQUESTS);
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    /**
     * Answers the three requests a sign-up makes, as the real services would.
     */
    private static HttpServer otherServices() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/members", exchange -> answer(exchange, "GET".equals(exchange.getRequestMethod())
                    ? "[]"
                    : "{\"memberId\": \"m-1\", \"name\": \"Ann Byrne\", \"email\": \"ann@example.com\"}"));
            server.createContext("/invoices/first-month", exchange -> answer(exchange, """
                    {"id": "i-1", "membershipId": "ms-1", "period": "2026-11",
                     "charges": [{"type": "PLAN_FEE", "amount": 43.50, "date": "2026-11-02"}],
                     "discount": 0, "total": 43.50, "status": "PAID"}"""));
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
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
