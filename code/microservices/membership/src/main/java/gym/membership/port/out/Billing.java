package gym.membership.port.out;

import gym.membership.domain.Invoice;
import gym.membership.domain.Money;
import java.time.LocalDate;
import java.util.List;

/**
 * Driven port to the Billing service: the Part 1 calls into {@code CalculateChargesUseCase},
 * {@code RecordChargeUseCase}, {@code PayArrearsUseCase} and {@code ViewInvoicesUseCase}, gathered into the
 * five that Membership makes. In the monolith they were method calls; now they cross the network.
 */
public interface Billing {

    /**
     * UC1: bills and charges the first payment, pro-rated, minus the best discount.
     *
     * @throws gym.membership.domain.NotFoundException if Billing doesn't know the membership
     * @throws ServiceUnavailableException if the Billing service can't be reached
     */
    Invoice billFirstMonth(String membershipId, LocalDate joined);

    /**
     * UC6 and BR-M6: bills everything still owed, plus the early-exit fee for an Annual plan within 6 months.
     */
    Invoice billFinal(String membershipId);

    /**
     * BR-P3: credits the referrer €20, capped at €60 a year.
     *
     * @return the credit given, zero once the cap is reached
     */
    Money creditReferral(String membershipId);

    /**
     * UC14: charges every unpaid invoice in one payment.
     *
     * @return the invoices now paid, or an empty list if the card was declined
     * @throws gym.membership.domain.RuleViolationException if nothing is owed
     */
    List<Invoice> payArrears(String membershipId);

    /**
     * @return the membership's invoices, newest first
     */
    List<Invoice> invoicesFor(String membershipId);
}
