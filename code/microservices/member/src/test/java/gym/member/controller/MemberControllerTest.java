package gym.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.member.domain.Member;
import gym.member.port.out.MemberRepository;
import gym.member.service.MemberService;
import gym.member.support.InMemoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class MemberControllerTest {

    static class InMemoryMemberRepository extends InMemoryRepository<Member, String> implements MemberRepository {
        InMemoryMemberRepository() {
            super(Member::memberId);
        }
    }

    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final MemberService service = new MemberService(members);

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MemberController(service, service))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @Test
    void showsAMember() throws Exception {
        members.save(new Member("m-1", "Ann Byrne", "ann@example.com", "24123456", "Stripe", "byrne"));

        mvc.perform(get("/members/m-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value("m-1"))
                .andExpect(jsonPath("$.name").value("Ann Byrne"))
                .andExpect(jsonPath("$.studentId").value("24123456"))
                .andExpect(jsonPath("$.employer").value("Stripe"))
                .andExpect(jsonPath("$.familyId").value("byrne"));
    }

    @Test
    void anUnknownMemberIsA404Problem() throws Exception {
        mvc.perform(get("/members/m-nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Member m-nope not found"));
    }

    @Test
    void registeringANewEmailIs201AndTheSameEmailAgainIs200WithTheSameId() throws Exception {
        String ann = "{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\"}";

        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content(ann))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ann@example.com"));
        String id = members.findAll().getFirst().memberId();

        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Ann Byrne\", \"email\": \"ann@example.com\", \"employer\": \"Stripe\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(id))
                .andExpect(jsonPath("$.employer").value("Stripe"));
    }

    @Test
    void registeringNeedsANameAndAValidEmail() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"Ann\", \"email\": \"not-an-email\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content("{\"email\": \"ann@example.com\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findsAMemberByEmailOrListsThemAll() throws Exception {
        members.save(new Member("m-1", "Ann Byrne", "ann@example.com", null, null, null));
        members.save(new Member("m-2", "Bob Ryan", "bob@example.com", null, null, null));

        mvc.perform(get("/members").param("email", "BOB@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value("m-2"));
        mvc.perform(get("/members").param("email", "nobody@example.com"))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/members"))
                .andExpect(jsonPath("$.length()").value(2));
    }
}
