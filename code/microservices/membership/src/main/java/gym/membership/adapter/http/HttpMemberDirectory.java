package gym.membership.adapter.http;

import gym.membership.domain.Applicant;
import gym.membership.port.out.MemberDirectory;
import java.util.List;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link MemberDirectory} over HTTP to the Member service's GET and POST /members. It replaces
 * the Part 1 JSON file adapter for members, so the use cases didn't change when the data moved out.
 */
public class HttpMemberDirectory implements MemberDirectory {

    private static final String SERVICE = "Member";

    /**
     * The Member service's JSON for a member. Only the id is read.
     */
    record MemberJson(String memberId) {
    }

    private final RestClient members;

    public HttpMemberDirectory(RestClient members) {
        this.members = members;
    }

    @Override
    public Optional<String> findIdByEmail(String email) {
        List<MemberJson> found = Calls.call(SERVICE, () -> members.get()
                .uri(uri -> uri.path("/members").queryParam("email", email).build())
                .retrieve()
                .body(new ParameterizedTypeReference<List<MemberJson>>() { }));
        return found == null ? Optional.empty() : found.stream().findFirst().map(MemberJson::memberId);
    }

    @Override
    public String register(Applicant applicant) {
        MemberJson member = Calls.call(SERVICE, () -> members.post()
                .uri("/members")
                .contentType(MediaType.APPLICATION_JSON)
                .body(applicant)
                .retrieve()
                .body(MemberJson.class));
        return member.memberId();
    }
}
