package gym.billing.controller;

import gym.billing.domain.Money;
import gym.billing.dto.ChargeRequest;
import gym.billing.dto.ChargeResponse;
import gym.billing.dto.CreditResponse;
import gym.billing.dto.FirstMonthRequest;
import gym.billing.dto.InvoiceResponse;
import gym.billing.dto.MembershipRequest;
import gym.billing.port.in.CalculateChargesUseCase;
import gym.billing.port.in.PayArrearsUseCase;
import gym.billing.port.in.RecordChargeUseCase;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * What the other services ask of Billing. In the monolith they called Billing's use cases as methods; now
 * these requests replace those calls. The gateway doesn't route them, so only the services reach them:
 *
 * <table>
 *   <caption>Who calls what</caption>
 *   <tr><th>Request</th><th>Caller</th><th>Replaces</th></tr>
 *   <tr><td>POST /invoices/first-month</td><td>Membership</td><td>billFirstMonth, at sign-up (UC1)</td></tr>
 *   <tr><td>POST /invoices/final</td><td>Membership</td><td>billFinal, at cancellation (UC6)</td></tr>
 *   <tr><td>POST /referral-credits</td><td>Membership</td><td>creditReferral, for the referrer (BR-P3)</td></tr>
 *   <tr><td>POST /arrears-payments</td><td>Membership</td><td>payArrears (UC14)</td></tr>
 *   <tr><td>POST /charges</td><td>Scheduling, Attendance</td><td>record, for late cancellations, no-shows and premium classes</td></tr>
 * </table>
 */
@RestController
public class ChargeController {

    private final CalculateChargesUseCase calculate;
    private final RecordChargeUseCase record;
    private final PayArrearsUseCase arrears;

    public ChargeController(CalculateChargesUseCase calculate, RecordChargeUseCase record, PayArrearsUseCase arrears) {
        this.calculate = calculate;
        this.record = record;
        this.arrears = arrears;
    }

    /**
     * Bills and charges the first payment: pro-rated, or the whole year for Annual, minus the best discount.
     */
    @PostMapping("/invoices/first-month")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse firstMonth(@Valid @RequestBody FirstMonthRequest request) {
        return InvoiceResponse.from(calculate.billFirstMonth(request.membershipId(), request.joined()));
    }

    /**
     * Bills everything still owed, plus the €50 early-exit fee for an Annual plan within its first 6 months.
     */
    @PostMapping("/invoices/final")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse finalBill(@Valid @RequestBody MembershipRequest request) {
        return InvoiceResponse.from(calculate.billFinal(request.membershipId()));
    }

    /**
     * Credits the referrer €20, capped at €60 a calendar year. The credit waits for their next invoice.
     */
    @PostMapping("/referral-credits")
    public CreditResponse referralCredit(@Valid @RequestBody MembershipRequest request) {
        return new CreditResponse(record.creditReferral(request.membershipId()).amount());
    }

    /**
     * Charges every unpaid invoice in one payment: the invoices now paid, [] if the card was declined, 422 if
     * nothing is owed.
     */
    @PostMapping("/arrears-payments")
    public List<InvoiceResponse> payArrears(@Valid @RequestBody MembershipRequest request) {
        return arrears.payArrears(request.membershipId()).stream().map(InvoiceResponse::from).toList();
    }

    /**
     * Adds a fee or penalty to the membership's next invoice. 422 for a credit or an amount that isn't positive.
     */
    @PostMapping("/charges")
    @ResponseStatus(HttpStatus.CREATED)
    public ChargeResponse charge(@Valid @RequestBody ChargeRequest request) {
        return ChargeResponse.from(record.record(request.membershipId(), request.type(), new Money(request.amount())));
    }
}
