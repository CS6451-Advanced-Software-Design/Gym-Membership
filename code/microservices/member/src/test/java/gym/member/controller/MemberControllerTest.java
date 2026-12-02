package gym.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.member.domain.CheckIn;
import gym.member.domain.Member;
import gym.member.domain.NotFoundException;
import gym.member.domain.RuleViolationException;
import gym.member.port.in.CheckInUseCase;
import gym.member.port.in.ViewMemberUseCase;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class MemberControllerTest {

    private static final Member ANN = new Member("m1", "Ann Byrne", "ann@example.com", null, "Stripe", null);
    private static final LocalDateTime AT = LocalDateTime.of(2026, 11, 2, 9, 0);

    private final ViewMemberUseCase view = memberId -> {
        if (!memberId.equals("m1")) {
            throw new NotFoundException("Member", memberId);
        }
        return ANN;
    };

    private final CheckInUseCase checkIns = new CheckInUseCase() {
        @Override
        public CheckIn checkIn(String memberId) {
            if (memberId.equals("frozen")) {
                throw new RuleViolationException("Membership ms-1 can't check in right now");
            }
            if (!memberId.equals("m1")) {
                throw new NotFoundException("Member", memberId);
            }
            return new CheckIn("ci-1", memberId, "ms-1", AT);
        }

        @Override
        public List<CheckIn> history(String memberId) {
            return List.of(new CheckIn("ci-1", memberId, "ms-1", AT));
        }
    };

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MemberController(view, checkIns))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @Test
    void showsAMembersProfile() throws Exception {
        mvc.perform(get("/members/m1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ann Byrne"))
                .andExpect(jsonPath("$.employer").value("Stripe"));
    }

    @Test
    void anUnknownMemberIsNotFound() throws Exception {
        mvc.perform(get("/members/nobody")).andExpect(status().isNotFound());
    }

    @Test
    void checksAMemberIn() throws Exception {
        mvc.perform(post("/members/m1/check-ins"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.membershipId").value("ms-1"));
    }

    @Test
    void listsAMembersCheckInHistory() throws Exception {
        mvc.perform(get("/members/m1/check-ins"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].checkInId").value("ci-1"));
    }

    @Test
    void aMembershipThatRefusesCheckInIsUnprocessable() throws Exception {
        mvc.perform(post("/members/frozen/check-ins")).andExpect(status().isUnprocessableContent());
    }
}
