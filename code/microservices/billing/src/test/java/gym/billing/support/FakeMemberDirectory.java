package gym.billing.support;

import gym.billing.domain.Member;
import gym.billing.domain.NotFoundException;
import gym.billing.port.out.MemberDirectory;
import java.util.HashMap;
import java.util.Map;

/**
 * Stands in for the Member service in unit tests.
 */
public class FakeMemberDirectory implements MemberDirectory {

    private final Map<String, Member> members = new HashMap<>();

    public void save(Member member) {
        members.put(member.memberId(), member);
    }

    @Override
    public Member member(String memberId) {
        Member member = members.get(memberId);
        if (member == null) {
            throw new NotFoundException("Member", memberId);
        }
        return member;
    }
}
