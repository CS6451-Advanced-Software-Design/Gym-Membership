package gym.billing;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * The whole Billing service on a random port, calling a stand-in for the Membership and Member services over
 * real HTTP, as it will in Compose. The invoices come back in the monolith's JSON.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BillingApplicationTest {

    @TempDir
    static Path data;

    static final List<String> REQUESTS = new ArrayList<>();
    static final HttpServer OTHER_SERVICES = otherServices();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String address = "http://localhost:" + OTHER_SERVICES.getAddress().getPort();
        registry.add("gym.persistence.directory", data::toString);
        registry.add("gym.services.member", () -> address);
        registry.add("gym.services.membership", () -> address);
    }

    @AfterAll
    static void stop() {
        OTHER_SERVICES.stop(0);
    }

    @LocalServerPort
    int port;

    RestTestClient client;

    @BeforeEach
    void connect() {
        client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        REQUESTS.clear();
    }

    @Test
    void theFirstMonthIsBilledFromWhatMembershipAndMemberSay() {
        // Ann joins on 2 Nov at €45 a month: 29 of 30 days is €43.50, minus her 15% corporate discount
        client.post().uri("/invoices/first-month").contentType(MediaType.APPLICATION_JSON)
                .body("{\"membershipId\": \"ms-1\", \"joined\": \"2026-11-02\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.membershipId").isEqualTo("ms-1")
                .jsonPath("$.period").isEqualTo("2026-11")
                .jsonPath("$.charges[0].type").isEqualTo("PLAN_FEE")
                .jsonPath("$.charges[0].amount").isEqualTo(43.5)
                .jsonPath("$.discount").isEqualTo(6.53)
                .jsonPath("$.total").isEqualTo(36.97)
                .jsonPath("$.status").isEqualTo("PAID");

        assertEquals(List.of("GET /memberships/ms-1", "GET /members/m-1", "GET /plans", "GET /memberships"), REQUESTS);

        client.get().uri("/memberships/ms-1/invoices").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$[0].total").isEqualTo(36.97);
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void anUnknownMembershipIsTheMembershipServices404() {
        client.get().uri("/memberships/ms-unknown/invoices").exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.detail").isEqualTo("Membership ms-unknown not found");
    }

    @Test
    void nothingOwedIs422() {
        client.post().uri("/arrears-payments").contentType(MediaType.APPLICATION_JSON)
                .body("{\"membershipId\": \"ms-1\"}")
                .exchange()
                .expectStatus().isEqualTo(422);
    }

    /**
     * Answers as the Membership and Member services would, for one corporate member with one membership.
     */
    private static HttpServer otherServices() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            String membership = """
                    {"membershipId": "ms-1", "memberId": "m-1", "plan": "MONTHLY", "status": "TRIAL",
                     "startDate": "2026-11-02", "endDate": null, "trialEndsOn": "2026-11-09", "trialBookingsLeft": 2,
                     "frozenUntil": null, "lapsedSince": null, "failedPayments": 0}""";
            server.createContext("/memberships", exchange -> {
                String path = exchange.getRequestURI().getPath();
                if ("/memberships".equals(path)) {
                    answer(exchange, 200, "[" + membership + "]");
                } else if ("/memberships/ms-1".equals(path)) {
                    answer(exchange, 200, membership);
                } else {
                    answer(exchange, 404, "{\"status\": 404, \"detail\": \"Membership ms-unknown not found\"}");
                }
            });
            server.createContext("/plans", exchange -> answer(exchange, 200, """
                    [{"plan": "MONTHLY", "price": 45.00, "paidYearly": false, "trialDays": 7, "description": "Any time"},
                     {"plan": "ANNUAL", "price": 450.00, "paidYearly": true, "trialDays": 0, "description": "A year"}]"""));
            server.createContext("/members", exchange -> answer(exchange, 200, """
                    {"memberId": "m-1", "name": "Ann Byrne", "email": "ann@example.com", "studentId": null,
                     "employer": "Stripe", "familyId": "byrne"}"""));
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void answer(HttpExchange exchange, int status, String json) throws IOException {
        REQUESTS.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
        exchange.getRequestBody().readAllBytes();
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", status == 200 ? "application/json" : "application/problem+json");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
