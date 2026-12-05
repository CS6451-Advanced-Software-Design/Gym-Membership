package gym.scheduling.domain;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The access decision Scheduling gets from the Membership service, and the premium surcharge rule (BR-B6).
 */
class MembershipAccessTest {

    private static MembershipAccess on(PlanType plan) {
        return new MembershipAccess("ms1", "m1", plan, false, true, true);
    }

    @Test
    void annualMembersPayNoPremiumSurcharge() {
        assertFalse(on(PlanType.ANNUAL).paysPremiumSurcharge());
    }

    @Test
    void everyOtherPlanPaysThePremiumSurcharge() {
        assertTrue(on(PlanType.MONTHLY).paysPremiumSurcharge());
        assertTrue(on(PlanType.STUDENT).paysPremiumSurcharge());
        assertTrue(on(PlanType.OFF_PEAK).paysPremiumSurcharge());
    }

    @Test
    void anAccessDecisionNeedsAMembershipAMemberAndAPlan() {
        assertThrows(NullPointerException.class, () -> new MembershipAccess(null, "m1", PlanType.MONTHLY, false, true, true));
        assertThrows(NullPointerException.class, () -> new MembershipAccess("ms1", null, PlanType.MONTHLY, false, true, true));
        assertThrows(NullPointerException.class, () -> new MembershipAccess("ms1", "m1", null, false, true, true));
    }
}
