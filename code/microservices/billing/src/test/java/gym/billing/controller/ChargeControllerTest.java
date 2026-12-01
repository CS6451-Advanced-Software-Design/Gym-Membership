package gym.billing.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.billing.domain.BestDiscount;
import gym.billing.domain.CorporateDiscount;
import gym.billing.domain.FamilyDiscount;
import gym.billing.domain.LoyaltyDiscount;
import gym.billing.domain.Member;
import gym.billing.domain.Membership;
import gym.billing.domain.MembershipStatus;
import gym.billing.service.BillingAccountFactory;
import gym.billing.service.BillingService;
import gym.billing.support.FakeMemberDirectory;
import gym.billing.support.FakeMembershipDirectory;
import gym.billing.support.InMemoryChargeRepository;
import gym.billing.support.InMemoryInvoiceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The requests Membership, Scheduling and Attendance make, in the JSON {@code HttpBilling} in the Membership
 * service expects.
 */
class ChargeControllerTest {

    private final FakeMembershipDirectory memberships = new FakeMembershipDirectory();
    private final FakeMemberDirectory members = new FakeMemberDirectory();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-02T09:00:00Z"), ZoneOffset.UTC);
    private final BillingService billing = new BillingService(
            new BillingAccountFactory(memberships, members, clock),
            new InMemoryChargeRepository(),
            new InMemoryInvoiceRepository(),
            new BestDiscount(List.of(new CorporateDiscount(), new FamilyDiscount(), new LoyaltyDiscount())),
            (memberId, amount) -> !memberId.equals("m-declined"),
            notification -> { },
            clock);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ChargeController(billing, billing, billing))
            .setControllerAdvice(new ErrorHandler())
            .build();

    ChargeControllerTest() {
        members.save(new Member("m-1", null, null));
        memberships.save(new Membership("ms-1", "m-1", "MONTHLY", MembershipStatus.TRIAL, LocalDate.of(2026, 11, 2)));
    }

    @Test
    void theFirstMonthIs201WithTheInvoice() throws Exception {
        perform("/invoices/first-month", "{\"membershipId\": \"ms-1\", \"joined\": \"2026-11-02\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(43.5))
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void theFinalBillIs201() throws Exception {
        perform("/invoices/final", "{\"membershipId\": \"ms-1\"}").andExpect(status().isCreated());
    }

    @Test
    void aReferralCreditIsItsAmount() throws Exception {
        perform("/referral-credits", "{\"membershipId\": \"ms-1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credit").value(20.0));
    }

    @Test
    void nothingOwedIs422() throws Exception {
        perform("/arrears-payments", "{\"membershipId\": \"ms-1\"}").andExpect(status().isUnprocessableContent());
    }

    @Test
    void aPenaltyIsRecordedForTheNextInvoice() throws Exception {
        perform("/charges", "{\"membershipId\": \"ms-1\", \"type\": \"NO_SHOW\", \"amount\": 5}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("NO_SHOW"))
                .andExpect(jsonPath("$.amount").value(5.0));
    }

    @Test
    void aCreditCannotBeRecordedAsACharge() throws Exception {
        perform("/charges", "{\"membershipId\": \"ms-1\", \"type\": \"REFERRAL_CREDIT\", \"amount\": 20}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void anUnknownMembershipIs404() throws Exception {
        perform("/invoices/final", "{\"membershipId\": \"nobody\"}").andExpect(status().isNotFound());
    }

    @Test
    void aMissingMembershipIdIs400() throws Exception {
        perform("/referral-credits", "{}").andExpect(status().isBadRequest());
    }

    private ResultActions perform(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
