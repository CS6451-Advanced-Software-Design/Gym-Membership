package gym.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.member.domain.CheckIn;
import gym.member.domain.Member;
import gym.member.port.out.CheckInRepository;
import gym.member.port.out.MemberRepository;
import gym.member.service.MemberService;
import gym.member.support.FakeMembershipGate;
import gym.member.support.InMemoryRepository;
import gym.member.support.TestClock;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The requests Membership makes instead of reading and writing members.json itself.
 */
class ShareMemberControllerTest {

    static class InMemoryMemberRepository extends InMemoryRepository<Member, String> implements MemberRepository {
        InMemoryMemberRepository() {
            super(Member::memberId);
        }
    }

    static class InMemoryCheckInRepository extends InMemoryRepository<CheckIn, String> implements CheckInRepository {
        InMemoryCheckInRepository() {
            super(CheckIn::checkInId);
        }
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);

    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final MemberService service = new MemberService(members, new FakeMembershipGate(),
            new InMemoryCheckInRepository(), notification -> { }, new TestClock(TODAY));
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ShareMemberController(service))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @BeforeEach
    void setUp() {
        members.save(new Member("m-1", "Ann Byrne", "ann@example.com", null, null, null));
    }

    @Test
    void findsAReturningMemberByEmailOrAnEmptyList() throws Exception {
        mvc.perform(get("/members").param("email", "ann@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value("m-1"));
        mvc.perform(get("/members").param("email", "new@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void registersANewMember() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Bob Ryan\", \"email\": \"bob@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Bob Ryan"))
                .andExpect(jsonPath("$.memberId").isNotEmpty());
    }

    @Test
    void registeringNeedsANameAndAnEmail() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"bob@example.com\"}"))
                .andExpect(status().isBadRequest());
    }
}
