package gym.membership.dto;

import gym.membership.domain.Invoice;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * An invoice in the JSON the monolith returned, so sign-up and cancel answer exactly as before.
 * Billing issued it; Membership only passes it on.
 *
 * @param id the invoice id
 * @param membershipId the membership it bills
 * @param period the month it bills, as <code>YYYY-MM</code>
 * @param charges what makes up the bill
 * @param discount what the best discount took off the plan fee, in euro
 * @param total what the member pays, in euro
 * @param status <code>PAID</code> once the card payment went through, <code>UNPAID</code> if it was declined
 */
public record InvoiceResponse(String id, String membershipId, YearMonth period, List<ChargeResponse> charges,
        BigDecimal discount, BigDecimal total, String status) {

    /**
     * One line of an invoice.
     *
     * @param type what the charge is for
     * @param amount in euro. Fees are positive, referral credits negative
     * @param date when it was incurred
     */
    public record ChargeResponse(String type, BigDecimal amount, LocalDate date) {
    }

    public static InvoiceResponse from(Invoice invoice) {
        return new InvoiceResponse(
                invoice.id(),
                invoice.membershipId(),
                invoice.period(),
                invoice.charges().stream().map(line -> new ChargeResponse(line.type(), line.amount().amount(), line.date())).toList(),
                invoice.discount().amount(),
                invoice.total().amount(),
                invoice.paid() ? "PAID" : "UNPAID");
    }
}
