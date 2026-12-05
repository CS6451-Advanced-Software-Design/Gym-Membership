package gym.membership.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.membership.domain.Membership;
import gym.membership.port.out.MembershipRepository;
import gym.membership.service.MembershipDailyChecksService;
import gym.membership.service.MembershipService;
import gym.membership.support.FakeBilling;
import gym.membership.support.FakeMemberDirectory;
import gym.membership.support.InMemoryRepository;
import gym.membership.support.TestClock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The public API answers with the Part 1 JSON and problem statuses.
 */
class MembershipControllerTest {

    static class InMemoryMembershipRepository extends InMemoryRepository<Membership, String> implements MembershipRepository {
        InMemoryMembershipRepository() {
            super(Membership::membershipId);
        }
    }

    private static final String ANN = "{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\", \"plan\": \"MONTHLY\"}";

    private final InMemoryMembershipRepository memberships = new InMemoryMembershipRepository();
    private final FakeBilling billing = new FakeBilling();
    private final TestClock clock = new TestClock(LocalDate.of(2026, 11, 2));
    private final MembershipService service = new MembershipService(memberships, new FakeMemberDirectory(), billing, notification -> { }, clock);
    private final MembershipDailyChecksService checks = new MembershipDailyChecksService(memberships, billing, notification -> { }, clock);

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new MembershipController(service, service, service, service, service, checks))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @Test
    void listsTheFourPlans() throws Exception {
        mvc.perform(get("/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].plan").value("MONTHLY"))
                .andExpect(jsonPath("$[0].price").value(45.0))
                .andExpect(jsonPath("$[1].paidYearly").value(true));
    }

    @Test
    void signingUpIs201WithTheMembershipAndTheFirstInvoice() throws Exception {
        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content(ANN))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.membership.status").value("TRIAL"))
                .andExpect(jsonPath("$.membership.memberId").value("m-1"))
                .andExpect(jsonPath("$.membership.trialBookingsLeft").value(2))
                .andExpect(jsonPath("$.firstInvoice.status").value("PAID"))
                .andExpect(jsonPath("$.firstInvoice.period").value("2026-11"));
    }

    @Test
    void aSecondSignUpIs422AndABadRequestIs400() throws Exception {
        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content(ANN)).andExpect(status().isCreated());

        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content(ANN))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Ann\", \"email\": \"ann\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void billingBeingDownIs503() throws Exception {
        billing.down = true;

        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content(ANN))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The Billing service is unavailable, please try again"));
    }

    @Test
    void freezingATrialIs422AndAnUnknownMembershipIs404() throws Exception {
        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content(ANN));
        String id = memberships.findAll().getFirst().membershipId();

        mvc.perform(post("/memberships/" + id + "/freeze").contentType(MediaType.APPLICATION_JSON).content("{\"months\": 2}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Membership " + id + " is Trial, so it can't be frozen"));
        mvc.perform(get("/memberships/ms-nope")).andExpect(status().isNotFound());
    }

    @Test
    void cancellingReturnsTheFinalInvoiceAndTheChecksRun() throws Exception {
        mvc.perform(post("/memberships").contentType(MediaType.APPLICATION_JSON).content(ANN));
        String id = memberships.findAll().getFirst().membershipId();

        mvc.perform(post("/memberships/" + id + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.membership.status").value("CANCELLED"))
                .andExpect(jsonPath("$.finalInvoice.membershipId").value(id));
        mvc.perform(post("/membership-checks")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
