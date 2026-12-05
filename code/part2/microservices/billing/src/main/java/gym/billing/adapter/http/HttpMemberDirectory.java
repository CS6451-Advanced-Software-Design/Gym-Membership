package gym.billing.adapter.http;

import gym.billing.domain.Member;
import gym.billing.port.out.MemberDirectory;
import org.springframework.web.client.RestClient;

/**
 * Driven adapter: {@link MemberDirectory} over HTTP to the Member service, with {@code GET /members/{memberId}},
 * the Part 1 path. Only the employer and family are read; Jackson ignores the rest of the profile.
 */
public class HttpMemberDirectory implements MemberDirectory {

    private static final String SERVICE = "Member";

    private final RestClient member;

    public HttpMemberDirectory(RestClient member) {
        this.member = member;
    }

    @Override
    public Member member(String memberId) {
        return Calls.call(SERVICE, () -> member.get()
                .uri("/members/{memberId}", memberId)
                .retrieve()
                .body(Member.class));
    }
}
