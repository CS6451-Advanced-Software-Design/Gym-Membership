package gym.billing.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * What Billing reads of a membership from the Membership service, which owns it. In the monolith Billing read
 * the whole {@code Membership} from the shared repository; now it gets only these fields over HTTP.
 *
 * @param membershipId the membership id
 * @param memberId the member who holds it, who pays and is notified
 * @param plan the plan it is on, e.g. {@code MONTHLY}
 * @param status where it is in its lifecycle
 * @param startDate when it started, for the Loyalty discount, the early-exit fee and the Family discount
 */
public record Membership(String membershipId, String memberId, String plan, MembershipStatus status, LocalDate startDate) {

    public Membership {
        Objects.requireNonNull(membershipId, "membershipId");
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(plan, "plan");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(startDate, "startDate");
    }
}
