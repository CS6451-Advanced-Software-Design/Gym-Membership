package gym.membership.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.membership.domain.Membership;
import gym.membership.domain.MembershipStatus;
import gym.membership.domain.PlanType;
import gym.membership.port.out.MembershipRepository;
import gym.membership.service.MembershipService;
import gym.membership.support.FakeBilling;
import gym.membership.support.FakeMemberDirectory;
import gym.membership.support.InMemoryRepository;
import gym.membership.support.TestClock;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The requests the other services make instead of reading memberships.json themselves.
 */
class ShareMembershipControllerTest {

    static class InMemoryMembershipRepository extends InMemoryRepository<Membership, String> implements MembershipRepository {
        InMemoryMembershipRepository() {
            super(Membership::membershipId);
        }
    }

    private static final LocalDate JOINED = LocalDate.of(2026, 11, 2);

    private final InMemoryMembershipRepository memberships = new InMemoryMembershipRepository();
    private final MembershipService service = new MembershipService(memberships, new FakeMemberDirectory(), new FakeBilling(),
            notification -> { }, new TestClock(JOINED));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ShareMembershipController(service))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @BeforeEach
    void setUp() {
        memberships.save(new Membership("ms-old", "m-1", PlanType.MONTHLY, JOINED.minusYears(1), MembershipStatus.CANCELLED));
        memberships.save(new Membership("ms-1", "m-1", PlanType.OFF_PEAK, JOINED, MembershipStatus.TRIAL));
        memberships.save(new Membership("ms-2", "m-2", PlanType.ANNUAL, JOINED, MembershipStatus.FROZEN));
    }

    @Test
    void listsAMembersMembershipsOrEveryone() throws Exception {
        mvc.perform(get("/memberships").param("memberId", "m-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].membershipId").value("ms-1"));
        mvc.perform(get("/memberships")).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void theAccessDecisionFollowsTheStateAndThePlanAtThatTime() throws Exception {
        mvc.perform(get("/memberships/ms-1/access").param("at", "2026-11-02T11:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canCheckIn").value(true))
                .andExpect(jsonPath("$.canBook").value(true))
                .andExpect(jsonPath("$.paysLateCancellationFee").value(false))
                .andExpect(jsonPath("$.plan").value("OFF_PEAK"));
        mvc.perform(get("/memberships/ms-1/access").param("at", "2026-11-07T11:00:00"))
                .andExpect(jsonPath("$.canCheckIn").value(false));
        mvc.perform(get("/memberships/ms-2/access").param("at", "2026-11-02T11:00:00"))
                .andExpect(jsonPath("$.canCheckIn").value(false))
                .andExpect(jsonPath("$.canBook").value(false));
    }

    @Test
    void aTrialGetsTwoBookingsAndOneBackWhenUndone() throws Exception {
        mvc.perform(post("/memberships/ms-1/bookings")).andExpect(jsonPath("$.trialBookingsLeft").value(1));
        mvc.perform(post("/memberships/ms-1/bookings")).andExpect(jsonPath("$.trialBookingsLeft").value(0));
        mvc.perform(post("/memberships/ms-1/bookings")).andExpect(status().isUnprocessableContent());

        mvc.perform(post("/memberships/ms-1/bookings/undo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trialBookingsLeft").value(1));
    }

    @Test
    void aFrozenMembershipCantBookAndAnUnknownOneIsNotFound() throws Exception {
        mvc.perform(post("/memberships/ms-2/bookings")).andExpect(status().isUnprocessableContent());
        mvc.perform(get("/memberships/ms-nope/access").param("at", "2026-11-02T11:00:00")).andExpect(status().isNotFound());
    }
}
