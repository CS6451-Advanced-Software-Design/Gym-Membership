package gym.membership.service;

import gym.membership.domain.Applicant;
import gym.membership.domain.Invoice;
import gym.membership.domain.Membership;
import gym.membership.domain.MembershipStatus;
import gym.membership.domain.NotFoundException;
import gym.membership.domain.Notification;
import gym.membership.domain.Plan;
import gym.membership.domain.PlanFactory;
import gym.membership.domain.PlanType;
import gym.membership.domain.RuleViolationException;
import gym.membership.port.in.CancelMembershipUseCase;
import gym.membership.port.in.FreezeMembershipUseCase;
import gym.membership.port.in.RestoreMembershipUseCase;
import gym.membership.port.in.ShareMembershipUseCase;
import gym.membership.port.in.SignUpUseCase;
import gym.membership.port.in.ViewMembershipUseCase;
import gym.membership.port.out.Billing;
import gym.membership.port.out.MemberDirectory;
import gym.membership.port.out.MembershipRepository;
import gym.membership.port.out.NotificationSender;
import gym.membership.port.out.ServiceUnavailableException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The Part 1 Membership feature as a service: signs members up and moves their memberships through the state
 * chart. The rules of each state are in the domain (State pattern), and the plans come from {@link PlanFactory},
 * exactly as before. What changed is the edges: the member is registered by the Member service and the money is
 * handled by the Billing service, both through ports, so the steps below read as they did in the monolith.
 */
@Service
public class MembershipService implements SignUpUseCase, ViewMembershipUseCase, FreezeMembershipUseCase,
        CancelMembershipUseCase, RestoreMembershipUseCase, ShareMembershipUseCase {

    private final MembershipRepository memberships;
    private final MemberDirectory members;
    private final Billing billing;
    private final NotificationSender notifications;
    private final Clock clock;

    public MembershipService(
            MembershipRepository memberships,
            MemberDirectory members,
            Billing billing,
            NotificationSender notifications,
            Clock clock) {
        this.memberships = memberships;
        this.members = members;
        this.billing = billing;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public SignUp signUp(Applicant applicant, PlanType type, String referralCode) {
        LocalDate today = LocalDate.now(clock);
        Plan plan = PlanFactory.create(type);

        // Every check comes before anything is stored in any service, so a refused sign-up leaves no trace
        members.findIdByEmail(applicant.email()).ifPresent(this::checkHasNoMembership);
        plan.checkEligible(applicant);
        Optional<Membership> referrer = referrer(referralCode);

        String memberId = members.register(applicant);
        Membership membership = memberships.save(Membership.signUp(newId(), memberId, plan, today));
        Invoice first = billFirstMonth(membership, today);
        membership = memberships.save(membership.recordPayment(first.paid(), today));

        if (first.paid()) {
            referrer.ifPresent(other -> billing.creditReferral(other.membershipId()));
        }
        notifications.send(new Notification(memberId, "Welcome", welcome(membership, first.paid())));
        return new SignUp(membership, first);
    }

    @Override
    public List<Plan> plans() {
        return PlanFactory.all();
    }

    @Override
    public Membership membership(String membershipId) {
        return memberships.findById(membershipId).orElseThrow(() -> new NotFoundException("Membership", membershipId));
    }

    @Override
    public Membership freeze(String membershipId, int months) {
        Membership frozen = memberships.save(membership(membershipId).freeze(months, LocalDate.now(clock)));
        notifications.send(new Notification(frozen.memberId(), "Membership frozen",
                "Your membership is frozen until " + frozen.currentFreeze().endDate() + ". You won't be billed until then."));
        return frozen;
    }

    @Override
    public Membership unfreeze(String membershipId) {
        Membership active = memberships.save(membership(membershipId).unfreeze());
        notifications.send(new Notification(active.memberId(), "Membership unfrozen", "Welcome back. Your membership is Active again."));
        return active;
    }

    /**
     * The state is checked first, so cancelling twice is refused before Billing is asked for a final bill.
     */
    @Override
    public Cancellation cancel(String membershipId) {
        Membership cancelled = membership(membershipId).cancel();
        Invoice last = billing.billFinal(membershipId);
        memberships.save(cancelled);
        notifications.send(new Notification(cancelled.memberId(), "Membership cancelled", "Your membership is cancelled. Sorry to see you go."));
        return new Cancellation(cancelled, last);
    }

    @Override
    public Membership payArrears(String membershipId) {
        Membership restored = membership(membershipId).payArrears();
        if (billing.payArrears(membershipId).isEmpty()) {
            throw new RuleViolationException("The card was declined, so membership " + membershipId + " still owes its arrears");
        }
        return memberships.save(restored);
    }

    @Override
    public Access access(String membershipId, LocalDateTime at) {
        Membership membership = membership(membershipId);
        boolean canBook = membership.canBook() && membership.rules().allowsClassAt(at);
        return new Access(membership, membership.canCheckIn(at), canBook, membership.paysLateCancellationFee());
    }

    @Override
    public List<Membership> memberships(String memberId) {
        return memberId == null ? memberships.findAll() : memberships.findByMemberId(memberId);
    }

    @Override
    public synchronized Membership recordBooking(String membershipId) {
        return memberships.save(membership(membershipId).recordBooking());
    }

    @Override
    public synchronized Membership undoBooking(String membershipId) {
        return memberships.save(membership(membershipId).undoBooking());
    }

    /**
     * Billing can be down after the membership is stored. Nothing was charged then, so the membership is removed
     * again (a compensating step, since two services can't share a transaction) and the applicant can retry.
     * The member stays registered, which is harmless: registering the same email again keeps the same id.
     */
    private Invoice billFirstMonth(Membership membership, LocalDate today) {
        try {
            return billing.billFirstMonth(membership.membershipId(), today);
        } catch (ServiceUnavailableException exception) {
            memberships.deleteById(membership.membershipId());
            throw exception;
        }
    }

    /**
     * UC1 precondition: someone who left can join again, but no one holds two memberships at once.
     */
    private void checkHasNoMembership(String memberId) {
        memberships.findCurrent(memberId).ifPresent(current -> {
            throw new RuleViolationException("This email already has membership " + current.membershipId());
        });
    }

    /**
     * UC1 extension 3b: the referral code is the referrer's membership id.
     */
    private Optional<Membership> referrer(String referralCode) {
        if (referralCode == null || referralCode.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(memberships.findById(referralCode)
                .filter(membership -> membership.status() != MembershipStatus.CANCELLED)
                .orElseThrow(() -> new RuleViolationException("Referral code " + referralCode + " doesn't belong to a current membership")));
    }

    private static String welcome(Membership membership, boolean paid) {
        if (!paid && membership.status() == MembershipStatus.TRIAL) {
            return "Your first payment was declined. Please update your card before your trial ends on "
                    + membership.trialEndsOn() + ", or your membership will lapse.";
        }
        if (!paid) {
            return "Your first payment was declined. Please update your card and pay what you owe.";
        }
        if (membership.status() == MembershipStatus.TRIAL) {
            return "Your trial runs until " + membership.trialEndsOn() + " and includes "
                    + Membership.TRIAL_BOOKINGS + " class bookings.";
        }
        return "Your membership is active until " + membership.endDate() + ".";
    }

    private static String newId() {
        return "ms-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
