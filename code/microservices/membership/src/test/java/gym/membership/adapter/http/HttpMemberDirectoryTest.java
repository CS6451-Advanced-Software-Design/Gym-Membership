package gym.membership.adapter.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import gym.membership.domain.Applicant;
import gym.membership.port.out.ServiceUnavailableException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpMemberDirectoryTest {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://member");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HttpMemberDirectory directory = new HttpMemberDirectory(builder.build());

    @Test
    void findsAReturningMembersIdByEmail() {
        server.expect(requestTo("http://member/members?email=ann@example.com")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"memberId\": \"m-1\", \"name\": \"Ann Byrne\"}]", MediaType.APPLICATION_JSON));

        assertEquals(Optional.of("m-1"), directory.findIdByEmail("ann@example.com"));
        server.verify();
    }

    @Test
    void aNewEmailHasNoMember() {
        server.expect(requestTo("http://member/members?email=new@example.com"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertTrue(directory.findIdByEmail("new@example.com").isEmpty());
    }

    @Test
    void registersTheApplicantAndReturnsTheirId() {
        server.expect(requestTo("http://member/members")).andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\", \"studentId\": \"24123456\"}"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{\"memberId\": \"m-7\"}"));

        assertEquals("m-7", directory.register(new Applicant("Ann Byrne", "ann@example.com", "24123456", null, null)));
        server.verify();
    }

    @Test
    void aMemberServiceThatFailsIsUnavailable() {
        server.expect(requestTo("http://member/members?email=ann@example.com")).andRespond(withServerError());

        assertThrows(ServiceUnavailableException.class, () -> directory.findIdByEmail("ann@example.com"));
    }
}
