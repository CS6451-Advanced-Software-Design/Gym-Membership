package gym.member;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * The whole service on a random port, with its JSON file in a temporary folder: a member registered over HTTP
 * can be read back over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MemberApplicationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("gym.persistence.directory", data::toString);
    }

    @LocalServerPort
    int port;

    @Test
    void aRegisteredMemberCanBeReadBack() {
        RestTestClient client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        String memberId = client.post().uri("/members").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\"}")
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class).returnResult().getResponseBody()
                .replaceAll(".*\"memberId\":\"([^\"]+)\".*", "$1");

        client.get().uri("/members/" + memberId).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.email").isEqualTo("ann@example.com");
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
        assertTrue(data.resolve("members.json").toFile().exists());
    }
}
