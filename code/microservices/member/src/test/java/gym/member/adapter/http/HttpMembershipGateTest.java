package gym.member.adapter.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import gym.member.domain.NotFoundException;
import gym.member.port.out.MembershipGate.CurrentMembership;
import gym.member.port.out.ServiceUnavailableException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpMembershipGateTest {

    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 2, 11, 0);

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://membership");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HttpMembershipGate gate = new HttpMembershipGate(builder.build());

    @Test
    void findsTheCurrentMembershipAndItsAccessDecision() {
        server.expect(requestTo("http://membership/memberships?memberId=m-1")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"membershipId": "ms-old", "memberId": "m-1", "status": "CANCELLED"},
                         {"membershipId": "ms-1", "memberId": "m-1", "status": "ACTIVE"}]""", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://membership/memberships/ms-1/access?at=2026-11-02T11:00"))
                .andRespond(withSuccess("{\"canCheckIn\": true}", MediaType.APPLICATION_JSON));

        assertEquals(new CurrentMembership("ms-1", true), gate.currentMembership("m-1", AT));
        server.verify();
    }

    @Test
    void aMemberWithOnlyACancelledMembershipHasNoCurrentOne() {
        server.expect(requestTo("http://membership/memberships?memberId=m-1"))
                .andRespond(withSuccess("[{\"membershipId\": \"ms-old\", \"memberId\": \"m-1\", \"status\": \"CANCELLED\"}]",
                        MediaType.APPLICATION_JSON));

        assertThrows(NotFoundException.class, () -> gate.currentMembership("m-1", AT));
    }

    @Test
    void aMembershipServiceThatFailsIsUnavailable() {
        server.expect(requestTo("http://membership/memberships?memberId=m-1")).andRespond(withServerError());

        assertThrows(ServiceUnavailableException.class, () -> gate.currentMembership("m-1", AT));
    }
}
