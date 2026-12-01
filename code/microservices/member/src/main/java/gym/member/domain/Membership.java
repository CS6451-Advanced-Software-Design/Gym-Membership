package gym.member.domain;

import java.util.Objects;

/**
 * What Member reads of a membership from the Membership service, which owns it. In the monolith, MemberService
 * read the whole {@code Membership} from the shared repository to find the member's current one; now it gets
 * only these fields over HTTP.
 *
 * @param membershipId the membership id
 * @param memberId the member who holds it
 * @param status where it is in its lifecycle; the current membership is the one that isn't {@code CANCELLED}
 */
public record Membership(String membershipId, String memberId, MembershipStatus status) {

    public Membership {
        Objects.requireNonNull(membershipId, "membershipId");
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(status, "status");
    }
}
