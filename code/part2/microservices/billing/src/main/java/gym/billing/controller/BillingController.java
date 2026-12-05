package gym.billing.controller;

import gym.billing.dto.BillingRunRequest;
import gym.billing.dto.InvoiceResponse;
import gym.billing.port.in.RunMonthlyBillingUseCase;
import gym.billing.port.in.ViewInvoicesUseCase;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The Part 1 Billing API, which the gateway routes here: the same paths, JSON and problems as the monolith.
 */
@RestController
public class BillingController {

    private final RunMonthlyBillingUseCase billing;
    private final ViewInvoicesUseCase invoices;

    public BillingController(RunMonthlyBillingUseCase billing, ViewInvoicesUseCase invoices) {
        this.billing = billing;
        this.invoices = invoices;
    }

    /**
     * UC7: bills every membership that isn't cancelled or frozen for one month. Repeating a run bills nobody twice.
     */
    @PostMapping("/billing-runs")
    @ResponseStatus(HttpStatus.CREATED)
    public List<InvoiceResponse> run(@Valid @RequestBody BillingRunRequest request) {
        return billing.run(request.period()).stream().map(InvoiceResponse::from).toList();
    }

    /**
     * UC11: a membership's invoices, newest month first. 404 if the Membership service doesn't know it.
     */
    @GetMapping("/memberships/{membershipId}/invoices")
    public List<InvoiceResponse> invoices(@PathVariable String membershipId) {
        return invoices.invoicesFor(membershipId).stream().map(InvoiceResponse::from).toList();
    }
}
