package gym.member;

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
 * The whole Member service on a random port, calling a stand-in for the Membership service over real HTTP:
 * a check-in crosses both, as it will in Compose.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MemberApplicationTest {

    record MemberJson(String memberId) {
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
        registry.add("gym.services.scheduling", () -> address);
    }

    @AfterAll
    static void stop() {
        OTHER_SERVICES.stop(0);
    }

    @LocalServerPort
    int port;

    @Test
    void aCheckInAsksMembershipForTheCurrentMembershipAndItsAccessDecision() {
        RestTestClient client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        MemberJson member = client.post().uri("/members").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody(MemberJson.class)
                .returnResult().getResponseBody();

        client.post().uri("/members/" + member.memberId() + "/check-ins")
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.memberId").isEqualTo(member.memberId())
                .jsonPath("$.membershipId").isEqualTo("ms-1");

        assertEquals(List.of("GET /memberships", "GET /memberships/ms-1/access"), REQUESTS);
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    /**
     * Answers the requests a check-in makes, as the real Membership service would.
     */
    private static HttpServer otherServices() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/memberships", exchange -> answer(exchange,
                    exchange.getRequestURI().getPath().endsWith("/access")
                            ? "{\"canCheckIn\": true}"
                            : "[{\"membershipId\": \"ms-1\", \"memberId\": \"m-1\", \"status\": \"ACTIVE\"}]"));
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
