package gym.membership.domain;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * An invoice as Billing sends it. Billing owns invoices; Membership only reads them: whether the first charge
 * was paid, and whether a membership owes two in a row (BR-M4). In Chen's terms it is the data that flows
 * from "bill membership" into "manage membership lifecycle", so this service keeps no copy of it.
 *
 * @param id the invoice id
 * @param membershipId the membership it bills
 * @param period the month it bills
 * @param charges what makes up the bill
 * @param discount taken off the plan fee
 * @param total what the member pays
 * @param paid whether the card payment went through
 */
public record Invoice(String id, String membershipId, YearMonth period, List<Line> charges, Money discount, Money total, boolean paid) {

    /**
     * One line of an invoice, e.g. the plan fee or a referral credit.
     *
     * @param type what it is for, as Billing names it
     * @param amount fees positive, credits negative
     * @param date when it was incurred
     */
    public record Line(String type, Money amount, LocalDate date) {
    }

    public Invoice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(membershipId, "membershipId");
        charges = charges == null ? List.of() : List.copyOf(charges);
    }
}
