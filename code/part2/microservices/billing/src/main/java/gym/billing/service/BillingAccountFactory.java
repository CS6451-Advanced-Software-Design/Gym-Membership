package gym.billing.service;

import gym.billing.domain.BillingAccount;
import gym.billing.domain.Member;
import gym.billing.domain.Membership;
import gym.billing.domain.MembershipStatus;
import gym.billing.domain.NotFoundException;
import gym.billing.domain.Plan;
import gym.billing.port.out.MemberDirectory;
import gym.billing.port.out.MembershipDirectory;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Gathers what Billing needs from a membership and its member, as of today: a simple factory for
 * {@link BillingAccount}, as in Part 1. What it read from the shared repositories it now asks the Membership
 * and Member services for, and it asks each question once per bill or run, not once per membership.
 */
@Component
public class BillingAccountFactory {

    private final MembershipDirectory memberships;
    private final MemberDirectory members;
    private final Clock clock;

    public BillingAccountFactory(MembershipDirectory memberships, MemberDirectory members, Clock clock) {
        this.memberships = memberships;
        this.members = members;
        this.clock = clock;
    }

    /**
     * @throws NotFoundException if the Membership service doesn't know the membership
     */
    public BillingAccount account(String membershipId) {
        return new Lookup(null).account(memberships.membership(membershipId));
    }

    /**
     * Every membership that isn't cancelled, for the monthly run. Memberships, plans and members are each
     * fetched once for the whole run.
     */
    public List<BillingAccount> accounts() {
        List<Membership> all = memberships.memberships();
        Lookup lookup = new Lookup(all);
        return all.stream()
                .filter(membership -> membership.status() != MembershipStatus.CANCELLED)
                .map(lookup::account)
                .toList();
    }

    /**
     * The answers fetched for one bill or one run, so no service is asked the same thing twice.
     */
    private final class Lookup {

        private final Map<String, Member> knownMembers = new HashMap<>();
        private List<Membership> all;
        private Map<String, Plan> plans;

        Lookup(List<Membership> all) {
            this.all = all;
        }

        BillingAccount account(Membership membership) {
            Member member = member(membership.memberId());
            Plan plan = plan(membership.plan());
            return new BillingAccount(
                    membership.membershipId(),
                    member.memberId(),
                    plan.price(),
                    plan.paidYearly(),
                    member.isCorporate(),
                    hasFamilyWhoJoinedEarlier(member, membership),
                    ChronoUnit.MONTHS.between(membership.startDate(), LocalDate.now(clock)),
                    membership.status() == MembershipStatus.FROZEN);
        }

        /**
         * BR-P2: the Family discount is for the second and later members of a family.
         */
        private boolean hasFamilyWhoJoinedEarlier(Member member, Membership membership) {
            if (!member.hasFamily()) {
                return false;
            }
            for (Membership other : all()) {
                boolean someoneElse = !other.memberId().equals(member.memberId());
                if (someoneElse && other.startDate().isBefore(membership.startDate())
                        && member.familyId().equals(member(other.memberId()).familyId())) {
                    return true;
                }
            }
            return false;
        }

        private List<Membership> all() {
            if (all == null) {
                all = memberships.memberships();
            }
            return all;
        }

        private Plan plan(String type) {
            if (plans == null) {
                plans = new HashMap<>();
                memberships.plans().forEach(plan -> plans.put(plan.plan(), plan));
            }
            Plan plan = plans.get(type);
            if (plan == null) {
                throw new NotFoundException("Plan", type);
            }
            return plan;
        }

        private Member member(String memberId) {
            return knownMembers.computeIfAbsent(memberId, members::member);
        }
    }
}
