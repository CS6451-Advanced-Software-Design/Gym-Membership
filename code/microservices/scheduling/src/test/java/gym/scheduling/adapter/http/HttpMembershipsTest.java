package gym.scheduling.adapter.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import gym.scheduling.domain.MembershipAccess;
import gym.scheduling.domain.NotFoundException;
import gym.scheduling.domain.PlanType;
import gym.scheduling.domain.RuleViolationException;
import gym.scheduling.port.out.ServiceUnavailableException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * The requests Scheduling sends the Membership service, and how its answers come back as the port promises.
 */
class HttpMembershipsTest {

    private static final LocalDateTime CLASS_STARTS = LocalDateTime.of(2026, 11, 6, 18, 0);
    private static final String ACCESS_URL = "http://membership/memberships/ms-2/access?at=2026-11-06T18:00";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://membership");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HttpMemberships memberships = new HttpMemberships(builder.build());

    @Test
    void theCurrentMembershipIsTheOneThatIsNotCancelledAndItIsAskedAboutTheClassTime() {
        server.expect(requestTo("http://membership/memberships?memberId=m1")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"membershipId": "ms-1", "memberId": "m1", "status": "CANCELLED"},
                         {"membershipId": "ms-2", "memberId": "m1", "status": "ACTIVE"}]""", MediaType.APPLICATION_JSON));
        server.expect(requestTo(ACCESS_URL)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"membershipId": "ms-2", "memberId": "m1", "plan": "ANNUAL", "status": "ACTIVE",
                         "canCheckIn": true, "canBook": true, "paysLateCancellationFee": true}""", MediaType.APPLICATION_JSON));

        MembershipAccess access = memberships.currentAccess("m1", CLASS_STARTS).orElseThrow();

        assertEquals(new MembershipAccess("ms-2", "m1", PlanType.ANNUAL, false, true, true), access);
        server.verify();
    }

    @Test
    void aTrialIsMarkedAsOne() {
        server.expect(requestTo("http://membership/memberships?memberId=m1"))
                .andRespond(withSuccess("[{\"membershipId\": \"ms-2\", \"status\": \"TRIAL\"}]", MediaType.APPLICATION_JSON));
        server.expect(requestTo(ACCESS_URL))
                .andRespond(withSuccess("""
                        {"membershipId": "ms-2", "memberId": "m1", "plan": "MONTHLY", "status": "TRIAL",
                         "canCheckIn": true, "canBook": false, "paysLateCancellationFee": false}""", MediaType.APPLICATION_JSON));

        MembershipAccess access = memberships.currentAccess("m1", CLASS_STARTS).orElseThrow();

        assertTrue(access.trial());
        assertFalse(access.canBook());
        assertFalse(access.paysLateCancellationFee());
    }

    @Test
    void aMemberWithNoCurrentMembershipHasNoAccessAndNothingElseIsAsked() {
        server.expect(requestTo("http://membership/memberships?memberId=m1"))
                .andRespond(withSuccess("[{\"membershipId\": \"ms-1\", \"status\": \"CANCELLED\"}]", MediaType.APPLICATION_JSON));

        assertEquals(Optional.empty(), memberships.currentAccess("m1", CLASS_STARTS));
        server.verify();
    }

    @Test
    void aBookingIsCountedAndHandedBackByPostingToTheMembership() {
        server.expect(requestTo("http://membership/memberships/ms-2/bookings")).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://membership/memberships/ms-2/bookings/undo")).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        memberships.recordBooking("ms-2");
        memberships.undoBooking("ms-2");

        server.verify();
    }

    @Test
    void aRefusedBookingIsTheRuleViolationMembershipAnsweredWith() {
        server.expect(requestTo("http://membership/memberships/ms-2/bookings"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"status\": 422, \"detail\": \"Membership ms-2 has used the 2 bookings of its trial\"}"));

        RuleViolationException refused = assertThrows(RuleViolationException.class, () -> memberships.recordBooking("ms-2"));
        assertEquals("Membership ms-2 has used the 2 bookings of its trial", refused.getMessage());
    }

    @Test
    void anUnknownMembershipIsNotFound() {
        server.expect(requestTo("http://membership/memberships/nobody/bookings/undo"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                        .body("{\"status\": 404, \"detail\": \"Membership nobody not found\"}"));

        assertThrows(NotFoundException.class, () -> memberships.undoBooking("nobody"));
    }

    @Test
    void aMembershipServiceThatFailsIsUnavailable() {
        server.expect(requestTo("http://membership/memberships?memberId=m1"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThrows(ServiceUnavailableException.class, () -> memberships.currentAccess("m1", CLASS_STARTS));
    }
}
