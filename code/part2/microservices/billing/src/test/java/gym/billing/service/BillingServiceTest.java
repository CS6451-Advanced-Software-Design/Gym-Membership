package gym.billing.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.billing.domain.BestDiscount;
import gym.billing.domain.Charge;
import gym.billing.domain.ChargeType;
import gym.billing.domain.CorporateDiscount;
import gym.billing.domain.FamilyDiscount;
import gym.billing.domain.Invoice;
import gym.billing.domain.InvoiceStatus;
import gym.billing.domain.LoyaltyDiscount;
import gym.billing.domain.Member;
import gym.billing.domain.Membership;
import gym.billing.domain.MembershipStatus;
import gym.billing.domain.Money;
import gym.billing.domain.NotFoundException;
import gym.billing.domain.Notification;
import gym.billing.domain.RuleViolationException;
import gym.billing.support.FakeMemberDirectory;
import gym.billing.support.FakeMembershipDirectory;
import gym.billing.support.InMemoryChargeRepository;
import gym.billing.support.InMemoryInvoiceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BillingServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 1);
    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);

    private final FakeMembershipDirectory memberships = new FakeMembershipDirectory();
    private final FakeMemberDirectory members = new FakeMemberDirectory();
    private final InMemoryChargeRepository charges = new InMemoryChargeRepository();
    private final List<Money> payments = new ArrayList<>();
    private final List<Notification> notifications = new ArrayList<>();
    private final Set<String> declinedMembers = new HashSet<>();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-01T09:00:00Z"), ZoneOffset.UTC);

    private final BillingService billing = new BillingService(
            new BillingAccountFactory(memberships, members, clock),
            charges,
            new InMemoryInvoiceRepository(),
            new BestDiscount(List.of(new CorporateDiscount(), new FamilyDiscount(), new LoyaltyDiscount())),
            (memberId, amount) -> {
                if (declinedMembers.contains(memberId)) {
                    return false;
                }
                payments.add(amount);
                return true;
            },
            notifications::add,
            clock);

    @Test
    void theFirstMonthIsProRatedByTheDaysLeft() {
        // BR-P4: joining on 20 Nov leaves 11 of 30 days, so 11/30 of €45 = €16.50
        join("ms1", "MONTHLY", TODAY);

        Invoice invoice = billing.billFirstMonth("ms1", LocalDate.of(2026, 11, 20));

        assertEquals(Money.euros("16.50"), invoice.total());
        assertEquals(InvoiceStatus.PAID, invoice.status());
        assertEquals(List.of(Money.euros("16.50")), payments);
    }

    @Test
    void theFirstMonthTakesTheBestDiscount() {
        // UC1 step 4: a full month at €45, minus the 15% corporate discount
        members.save(new Member("m1", "Stripe", null));
        memberships.save(new Membership("ms1", "m1", "MONTHLY", MembershipStatus.TRIAL, TODAY));

        assertEquals(Money.euros("38.25"), billing.billFirstMonth("ms1", TODAY).total());
    }

    @Test
    void anAnnualPlanIsPaidUpfront() {
        // BR-M1: €450 for the year, not pro-rated
        join("ms1", "ANNUAL", TODAY);

        assertEquals(Money.euros(450), billing.billFirstMonth("ms1", LocalDate.of(2026, 11, 20)).total());
    }

    @Test
    void theMonthlyRunAddsPenaltiesAndTakesOffCredits() {
        // BR-P1: €45 plan fee + €5 no-show + €8 surcharge - €20 referral credit = €38
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        billing.record("ms1", ChargeType.NO_SHOW, Money.euros(5));
        billing.record("ms1", ChargeType.PREMIUM_SURCHARGE, Money.euros(8));
        billing.creditReferral("ms1");

        List<Invoice> issued = billing.run(NOVEMBER);

        assertEquals(1, issued.size());
        assertEquals(Money.euros(38), issued.getFirst().total());
        assertEquals(4, issued.getFirst().charges().size());
        assertTrue(charges.findAll().stream().allMatch(Charge::isBilled));
    }

    @Test
    void theSecondFamilyMemberGetsTheFamilyDiscount() {
        // BR-P2: Cara joined after her mother, so she gets 10% off and her mother doesn't
        members.save(new Member("mum", null, "walsh"));
        members.save(new Member("cara", null, "walsh"));
        memberships.save(new Membership("ms-mum", "mum", "MONTHLY", MembershipStatus.ACTIVE, TODAY.minusMonths(6)));
        memberships.save(new Membership("ms-cara", "cara", "MONTHLY", MembershipStatus.ACTIVE, TODAY.minusMonths(2)));

        List<Invoice> issued = billing.run(NOVEMBER);

        assertEquals(Money.euros(45), issued.get(0).total());
        assertEquals(Money.euros("40.50"), issued.get(1).total());
    }

    @Test
    void frozenAndCancelledMembershipsAreNotBilled() {
        // BR-M3
        join("ms1", "MONTHLY", TODAY.minusYears(1), MembershipStatus.FROZEN);
        join("ms2", "MONTHLY", TODAY.minusYears(1), MembershipStatus.CANCELLED);

        assertTrue(billing.run(NOVEMBER).isEmpty());
        assertTrue(payments.isEmpty());
    }

    @Test
    void runningTheSameMonthTwiceBillsOnce() {
        join("ms1", "MONTHLY", TODAY.minusMonths(3));

        billing.run(NOVEMBER);
        List<Invoice> second = billing.run(NOVEMBER);

        assertTrue(second.isEmpty());
        assertEquals(List.of(Money.euros(45)), payments);
    }

    @Test
    void anAnnualMemberIsOnlyBilledMonthlyForPenalties() {
        join("ms1", "ANNUAL", TODAY.minusYears(1));
        join("ms2", "ANNUAL", TODAY.minusYears(1));
        billing.record("ms1", ChargeType.LATE_CANCELLATION, Money.euros(5));

        List<Invoice> issued = billing.run(NOVEMBER);

        assertEquals(1, issued.size());
        assertEquals(Money.euros(5), issued.getFirst().total());
    }

    @Test
    void aDeclinedPaymentLeavesTheInvoiceUnpaidAndTellsTheMember() {
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        declinedMembers.add("member-ms1");

        Invoice invoice = billing.run(NOVEMBER).getFirst();

        assertEquals(InvoiceStatus.UNPAID, invoice.status());
        assertEquals("member-ms1", notifications.getFirst().memberId());
        assertEquals("Payment declined", notifications.getFirst().subject());
    }

    @Test
    void referralCreditsAreCappedAt60EurosAYear() {
        // BR-P3: €20 per referral, at most €60 per year
        join("ms1", "MONTHLY", TODAY.minusMonths(3));

        List<Money> credits = List.of(
                billing.creditReferral("ms1"),
                billing.creditReferral("ms1"),
                billing.creditReferral("ms1"),
                billing.creditReferral("ms1"));

        assertEquals(List.of(Money.euros(20), Money.euros(20), Money.euros(20), Money.ZERO), credits);
    }

    @Test
    void aCreditThatDoesNotFitTheBillWaitsForTheNextOne() {
        // Three €20 credits against a €45 bill: two fit (€5 left to pay), the third waits for December
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        billing.creditReferral("ms1");
        billing.creditReferral("ms1");
        billing.creditReferral("ms1");

        Invoice november = billing.run(NOVEMBER).getFirst();
        Invoice december = billing.run(NOVEMBER.plusMonths(1)).getFirst();

        assertEquals(Money.euros(5), november.total());
        assertEquals(Money.euros(25), december.total());
    }

    @Test
    void cancellingAnAnnualPlanWithinSixMonthsCostsTheEarlyExitFee() {
        // BR-M5: €50 early-exit fee plus the €5 no-show still owed
        join("ms1", "ANNUAL", TODAY.minusMonths(5));
        billing.record("ms1", ChargeType.NO_SHOW, Money.euros(5));

        assertEquals(Money.euros(55), billing.billFinal("ms1").total());
    }

    @Test
    void cancellingAnAnnualPlanAfterSixMonthsHasNoFee() {
        join("ms1", "ANNUAL", TODAY.minusMonths(6));

        assertEquals(Money.ZERO, billing.billFinal("ms1").total());
    }

    @Test
    void payingArrearsSettlesEveryUnpaidInvoiceInOnePayment() {
        // UC14, BR-M4: two declined months are paid off together
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        declinedMembers.add("member-ms1");
        billing.run(NOVEMBER);
        billing.run(NOVEMBER.plusMonths(1));
        declinedMembers.clear();

        List<Invoice> paid = billing.payArrears("ms1");

        assertEquals(2, paid.size());
        assertEquals(List.of(Money.euros(90)), payments);
        assertTrue(billing.invoicesFor("ms1").stream().allMatch(invoice -> invoice.status() == InvoiceStatus.PAID));
    }

    @Test
    void aDeclinedArrearsPaymentLeavesEveryInvoiceUnpaid() {
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        declinedMembers.add("member-ms1");
        billing.run(NOVEMBER);

        assertTrue(billing.payArrears("ms1").isEmpty());
        assertEquals(InvoiceStatus.UNPAID, billing.invoicesFor("ms1").getFirst().status());
    }

    @Test
    void thereAreNoArrearsWhenEveryInvoiceIsPaid() {
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        billing.run(NOVEMBER);

        assertThrows(RuleViolationException.class, () -> billing.payArrears("ms1"));
    }

    @Test
    void onlyPositiveFeesCanBeRecorded() {
        join("ms1", "MONTHLY", TODAY);

        assertThrows(RuleViolationException.class, () -> billing.record("ms1", ChargeType.NO_SHOW, Money.ZERO));
        assertThrows(RuleViolationException.class, () -> billing.record("ms1", ChargeType.REFERRAL_CREDIT, Money.euros(20)));
    }

    @Test
    void anUnknownMembershipIsNotFound() {
        assertThrows(NotFoundException.class, () -> billing.invoicesFor("nobody"));
    }

    @Test
    void invoicesAreListedNewestMonthFirst() {
        join("ms1", "MONTHLY", TODAY.minusMonths(3));
        billing.run(NOVEMBER);
        billing.run(NOVEMBER.plusMonths(1));

        List<YearMonth> periods = billing.invoicesFor("ms1").stream().map(Invoice::period).toList();

        assertEquals(List.of(NOVEMBER.plusMonths(1), NOVEMBER), periods);
    }

    private void join(String membershipId, String plan, LocalDate since) {
        join(membershipId, plan, since, MembershipStatus.ACTIVE);
    }

    /**
     * A member with no discounts, whose id is "member-" plus the membership id.
     */
    private void join(String membershipId, String plan, LocalDate since, MembershipStatus status) {
        String memberId = "member-" + membershipId;
        members.save(new Member(memberId, null, null));
        memberships.save(new Membership(membershipId, memberId, plan, status, since));
    }
}
