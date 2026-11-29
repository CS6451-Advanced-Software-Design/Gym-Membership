package gym.membership.controller;

import gym.membership.domain.Applicant;
import gym.membership.dto.CancellationResponse;
import gym.membership.dto.FreezeRequest;
import gym.membership.dto.MembershipResponse;
import gym.membership.dto.PlanResponse;
import gym.membership.dto.SignUpRequest;
import gym.membership.dto.SignUpResponse;
import gym.membership.port.in.CancelMembershipUseCase;
import gym.membership.port.in.CancelMembershipUseCase.Cancellation;
import gym.membership.port.in.FreezeMembershipUseCase;
import gym.membership.port.in.RestoreMembershipUseCase;
import gym.membership.port.in.RunDailyChecksUseCase;
import gym.membership.port.in.SignUpUseCase;
import gym.membership.port.in.SignUpUseCase.SignUp;
import gym.membership.port.in.ViewMembershipUseCase;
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
 * The Part 1 Memberships API, path for path and field for field, so the gateway can send /plans,
 * /memberships/** and /membership-checks here and no client notices.
 *
 * <p>A membership is always in one of five states: TRIAL (7 days, 2 class bookings; Annual plans skip it),
 * ACTIVE, FROZEN (1 to 3 months, once in 12), LAPSED (no booking or check-in until the arrears are paid,
 * cancelled after 60 days) and CANCELLED. An operation the state doesn't allow is refused with a 422 problem.
 */
@RestController
public class MembershipController {

    private final SignUpUseCase signUp;
    private final ViewMembershipUseCase view;
    private final FreezeMembershipUseCase freezes;
    private final CancelMembershipUseCase cancellations;
    private final RestoreMembershipUseCase restore;
    private final RunDailyChecksUseCase checks;

    public MembershipController(
            SignUpUseCase signUp,
            ViewMembershipUseCase view,
            FreezeMembershipUseCase freezes,
            CancelMembershipUseCase cancellations,
            RestoreMembershipUseCase restore,
            RunDailyChecksUseCase checks) {
        this.signUp = signUp;
        this.view = view;
        this.freezes = freezes;
        this.cancellations = cancellations;
        this.restore = restore;
        this.checks = checks;
    }

    /**
     * Every plan on offer, with its price, its trial and when it can be used.
     */
    @GetMapping("/plans")
    public List<PlanResponse> plans() {
        return view.plans().stream().map(PlanResponse::from).toList();
    }

    /**
     * Signs someone up: registers the member, starts the membership and has Billing take the first charge.
     * 422 if the email already has a membership, the student ID is missing or the referral code is unknown;
     * 503 if the Member or Billing service is down, with nothing charged.
     */
    @PostMapping("/memberships")
    @ResponseStatus(HttpStatus.CREATED)
    public SignUpResponse signUp(@Valid @RequestBody SignUpRequest request) {
        Applicant applicant = new Applicant(request.name(), request.email(), request.studentId(), request.employer(), request.familyId());
        SignUp result = signUp.signUp(applicant, request.plan(), request.referralCode());
        return SignUpResponse.from(result.membership(), result.firstInvoice());
    }

    /**
     * The membership's state, and what it means: when a trial or freeze ends, or how long it has been lapsed.
     */
    @GetMapping("/memberships/{membershipId}")
    public MembershipResponse membership(@PathVariable String membershipId) {
        return MembershipResponse.from(view.membership(membershipId));
    }

    /**
     * Freezes an ACTIVE membership for 1 to 3 months, at most once in 12 months.
     */
    @PostMapping("/memberships/{membershipId}/freeze")
    public MembershipResponse freeze(@PathVariable String membershipId, @Valid @RequestBody FreezeRequest request) {
        return MembershipResponse.from(freezes.freeze(membershipId, request.months()));
    }

    /**
     * Makes a FROZEN membership ACTIVE before its months are up.
     */
    @PostMapping("/memberships/{membershipId}/unfreeze")
    public MembershipResponse unfreeze(@PathVariable String membershipId) {
        return MembershipResponse.from(freezes.unfreeze(membershipId));
    }

    /**
     * Cancels the membership, with Billing's final bill.
     */
    @PostMapping("/memberships/{membershipId}/cancel")
    public CancellationResponse cancel(@PathVariable String membershipId) {
        Cancellation result = cancellations.cancel(membershipId);
        return CancellationResponse.from(result.membership(), result.finalInvoice());
    }

    /**
     * Has Billing charge every unpaid invoice in one payment. A LAPSED membership becomes ACTIVE again.
     */
    @PostMapping("/memberships/{membershipId}/pay-arrears")
    public MembershipResponse payArrears(@PathVariable String membershipId) {
        return MembershipResponse.from(restore.payArrears(membershipId));
    }

    /**
     * The daily membership checks, which the clock also runs every morning. Running them again on the same
     * day changes nothing.
     */
    @PostMapping("/membership-checks")
    public List<MembershipResponse> runChecks() {
        return checks.runDailyChecks().stream().map(MembershipResponse::from).toList();
    }
}
