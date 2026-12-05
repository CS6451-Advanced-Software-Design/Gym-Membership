package gym.membership.port.in;

import gym.membership.domain.Applicant;
import gym.membership.domain.Invoice;
import gym.membership.domain.Membership;
import gym.membership.domain.PlanType;

/**
 * UC1 Sign Up for Membership. In the purified DFD it is a chain of operations across three services:
 * check eligibility and open membership here, register member in the Member service, bill first month and
 * credit referral in Billing. This use case runs the chain.
 */
public interface SignUpUseCase {

    /**
     * The new membership and the invoice for its first charge.
     */
    record SignUp(Membership membership, Invoice firstInvoice) {
    }

    /**
     * Creates the membership in Trial, or Active for an Annual plan (BR-M2), and has Billing take the first
     * charge. A declined first charge still creates the membership, and its trial ends Lapsed. A referral code
     * is the referrer's membership id; once the first charge is paid, the referrer is credited (BR-P3).
     *
     * <p>Pre: the applicant holds no membership that isn't cancelled. Post: the member is registered, the
     * membership is stored, the first invoice is issued and the member is sent a welcome. If Billing can't be
     * reached, the membership is removed again and nothing is charged, so the applicant can simply retry.
     *
     * @param referralCode the referrer's membership id, or {@code null}
     * @throws gym.membership.domain.RuleViolationException if the applicant already has a membership, isn't
     *         eligible for the plan, or the referral code doesn't belong to a membership that isn't cancelled
     * @throws gym.membership.port.out.ServiceUnavailableException if the Member or Billing service is down
     */
    SignUp signUp(Applicant applicant, PlanType plan, String referralCode);
}
