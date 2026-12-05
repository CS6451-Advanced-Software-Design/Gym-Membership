package gym.membership.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.membership.domain.Applicant;
import gym.membership.domain.Membership;
import gym.membership.domain.MembershipStatus;
import gym.membership.domain.Notification;
import gym.membership.domain.PlanType;
import gym.membership.domain.RuleViolationException;
import gym.membership.port.in.CancelMembershipUseCase.Cancellation;
import gym.membership.port.in.ShareMembershipUseCase.Access;
import gym.membership.port.in.SignUpUseCase.SignUp;
import gym.membership.port.out.MembershipRepository;
import gym.membership.port.out.ServiceUnavailableException;
import gym.membership.support.FakeBilling;
import gym.membership.support.FakeMemberDirectory;
import gym.membership.support.InMemoryRepository;
import gym.membership.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Part 1 Membership use cases, now with the Member and Billing services faked behind their ports.
 */
class MembershipServiceTest {

    static class InMemoryMembershipRepository extends InMemoryRepository<Membership, String> implements MembershipRepository {
        InMemoryMembershipRepository() {
            super(Membership::membershipId);
        }
    }

    private static final LocalDate JOINED = LocalDate.of(2026, 11, 2);

    private final InMemoryMembershipRepository memberships = new InMemoryMembershipRepository();
    private final FakeMemberDirectory members = new FakeMemberDirectory();
    private final FakeBilling billing = new FakeBilling();
    private final List<Notification> notifications = new ArrayList<>();
    private final TestClock clock = new TestClock(JOINED);

    private final MembershipService service = new MembershipService(memberships, members, billing, notifications::add, clock);
    private final MembershipDailyChecksService checks = new MembershipDailyChecksService(memberships, billing, notifications::add, clock);

    @Test
    void signingUpRegistersTheMemberStartsATrialAndHasBillingTakeTheFirstCharge() {
        SignUp signUp = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null);

        assertEquals(MembershipStatus.TRIAL, signUp.membership().status());
        assertTrue(signUp.firstInvoice().paid());
        assertTrue(members.registered.containsKey(signUp.membership().memberId()));
        assertEquals(signUp.membership(), memberships.findById(signUp.membership().membershipId()).orElseThrow());
        assertEquals("Welcome", notifications.getLast().subject());
    }

    @Test
    void anAnnualPlanStartsActive() {
        SignUp signUp = service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null);

        assertEquals(MembershipStatus.ACTIVE, signUp.membership().status());
        assertEquals(JOINED.plusYears(1), signUp.membership().endDate());
    }

    @Test
    void theStudentPlanIsRefusedWithoutAStudentIdAndNothingIsStoredInAnyService() {
        assertThrows(RuleViolationException.class, () -> service.signUp(applicant("cara@example.com"), PlanType.STUDENT, null));

        assertTrue(memberships.findAll().isEmpty());
        assertTrue(members.registered.isEmpty());
    }

    @Test
    void nobodyHoldsTwoMembershipsButSomeoneWhoLeftCanComeBackWithTheSameMemberId() {
        SignUp first = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null);
        assertThrows(RuleViolationException.class, () -> service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null));

        service.cancel(first.membership().membershipId());
        SignUp again = service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null);

        assertEquals(first.membership().memberId(), again.membership().memberId());
        assertEquals(2, service.memberships(first.membership().memberId()).size());
    }

    @Test
    void aPaidSignUpWithAReferralCodeCreditsTheReferrer() {
        String referrer = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null).membership().membershipId();

        service.signUp(applicant("bob@example.com"), PlanType.MONTHLY, referrer);

        assertEquals(List.of(referrer), billing.referralCredits);
    }

    @Test
    void anUnknownReferralCodeIsRefusedBeforeAnyoneIsRegistered() {
        assertThrows(RuleViolationException.class, () -> service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, "ms-nope"));

        assertTrue(members.registered.isEmpty());
    }

    @Test
    void aDeclinedFirstChargeGivesNoReferralCreditAndEndsTheTrialLapsed() {
        String referrer = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null).membership().membershipId();
        billing.declineEveryCard = true;

        SignUp signUp = service.signUp(applicant("bob@example.com"), PlanType.MONTHLY, referrer);
        billing.declineEveryCard = false;
        billing.declined.add(signUp.membership().membershipId());
        clock.advanceDays(Membership.TRIAL_DAYS);
        checks.runDailyChecks();

        assertFalse(signUp.firstInvoice().paid());
        assertTrue(billing.referralCredits.isEmpty());
        assertEquals(MembershipStatus.LAPSED, service.membership(signUp.membership().membershipId()).status());
    }

    @Test
    void whenBillingIsDownTheMembershipIsRemovedAgainSoTheApplicantCanRetry() {
        billing.down = true;

        assertThrows(ServiceUnavailableException.class, () -> service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null));
        billing.down = false;
        SignUp retried = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null);

        assertEquals(List.of(retried.membership()), memberships.findAll());
    }

    @Test
    void theDailyChecksEndAPaidTrialActiveAndChangeNothingWhenRunAgain() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null).membership().membershipId();
        clock.advanceDays(Membership.TRIAL_DAYS);

        assertEquals(1, checks.runDailyChecks().size());
        assertEquals(MembershipStatus.ACTIVE, service.membership(id).status());
        assertTrue(checks.runDailyChecks().isEmpty());
    }

    @Test
    void twoUnpaidInvoicesInARowLapseAnActiveMembership() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null).membership().membershipId();
        billing.declined.add(id);
        billing.bill(id, YearMonth.of(2026, 12));
        checks.runDailyChecks();
        assertEquals(MembershipStatus.ACTIVE, service.membership(id).status());

        billing.bill(id, YearMonth.of(2027, 1));
        checks.runDailyChecks();

        assertEquals(MembershipStatus.LAPSED, service.membership(id).status());
        assertEquals("Membership lapsed", notifications.getLast().subject());
    }

    @Test
    void payingTheArrearsRestoresALapsedMembershipAndADeclinedPaymentDoesNot() {
        String id = lapsedMembership();

        assertThrows(RuleViolationException.class, () -> service.payArrears(id));
        assertEquals(MembershipStatus.LAPSED, service.membership(id).status());

        billing.declined.remove(id);
        assertEquals(MembershipStatus.ACTIVE, service.payArrears(id).status());
    }

    @Test
    void aMembershipLapsedForSixtyDaysIsCancelledWithAFinalBill() {
        String id = lapsedMembership();

        clock.advanceDays(60);
        checks.runDailyChecks();

        assertEquals(MembershipStatus.CANCELLED, service.membership(id).status());
        assertEquals(List.of(id), billing.finalBills);
    }

    @Test
    void aFreezeIsStoredAndEndedByTheDailyChecks() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null).membership().membershipId();

        Membership frozen = service.freeze(id, 2);
        clock.set(JOINED.plusMonths(2));
        checks.runDailyChecks();

        assertEquals(MembershipStatus.FROZEN, frozen.status());
        assertEquals(JOINED.plusYears(1).plusMonths(2), frozen.endDate());
        assertEquals(MembershipStatus.ACTIVE, service.membership(id).status());
    }

    @Test
    void cancellingGetsTheFinalBillFromBillingAndCancellingTwiceIsRefusedBeforeBillingIsAsked() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null).membership().membershipId();

        Cancellation cancellation = service.cancel(id);

        assertEquals(MembershipStatus.CANCELLED, cancellation.membership().status());
        assertThrows(RuleViolationException.class, () -> service.cancel(id));
        assertEquals(List.of(id), billing.finalBills);
    }

    @Test
    void theAccessDecisionCombinesTheStateAndThePlan() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.OFF_PEAK, null).membership().membershipId();

        Access monday11 = service.access(id, LocalDateTime.of(2026, 11, 2, 11, 0));
        Access monday18 = service.access(id, LocalDateTime.of(2026, 11, 2, 18, 0));

        assertTrue(monday11.canCheckIn());
        assertTrue(monday11.canBook());
        assertFalse(monday11.paysLateCancellationFee());
        assertFalse(monday18.canCheckIn());
        assertFalse(monday18.canBook());
    }

    @Test
    void aTrialCountsItsTwoBookingsAndGetsOneBackWhenUndone() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.MONTHLY, null).membership().membershipId();

        service.recordBooking(id);
        service.recordBooking(id);
        assertThrows(RuleViolationException.class, () -> service.recordBooking(id));

        assertEquals(1, service.undoBooking(id).trialBookingsUsed());
    }

    private String lapsedMembership() {
        String id = service.signUp(applicant("ann@example.com"), PlanType.ANNUAL, null).membership().membershipId();
        billing.declined.add(id);
        billing.bill(id, YearMonth.of(2026, 12));
        billing.bill(id, YearMonth.of(2027, 1));
        checks.runDailyChecks();
        return id;
    }

    private static Applicant applicant(String email) {
        return new Applicant("Ann Byrne", email, null, null, null);
    }
}
