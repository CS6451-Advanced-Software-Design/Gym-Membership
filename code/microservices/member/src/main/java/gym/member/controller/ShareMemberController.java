package gym.member.controller;

import gym.member.dto.ApplicantRequest;
import gym.member.dto.MemberResponse;
import gym.member.port.in.RegisterMemberUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * What the other services ask of Member. In the monolith, Membership read and wrote members directly at
 * sign-up (UC1) through the shared repository; now only this service touches members.json, so these requests
 * replace that. The gateway doesn't route them, so only the services reach them:
 *
 * <table>
 *   <caption>Who calls what</caption>
 *   <tr><th>Request</th><th>Caller</th><th>Replaces</th></tr>
 *   <tr><td>GET /members?email=</td><td>Membership</td><td>finding a returning member by email</td></tr>
 *   <tr><td>POST /members</td><td>Membership</td><td>registering a new member at sign-up</td></tr>
 * </table>
 */
@RestController
public class ShareMemberController {

    private final RegisterMemberUseCase register;

    public ShareMemberController(RegisterMemberUseCase register) {
        this.register = register;
    }

    /**
     * The member with this email, or none: a returning member is recognised instead of duplicated (UC1).
     */
    @GetMapping("/members")
    public List<MemberResponse> byEmail(@RequestParam String email) {
        Optional<MemberResponse> member = register.findByEmail(email).map(MemberResponse::from);
        return member.map(List::of).orElseGet(List::of);
    }

    /**
     * Registers a new member.
     */
    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse register(@Valid @RequestBody ApplicantRequest request) {
        return MemberResponse.from(register.register(
                request.name(), request.email(), request.studentId(), request.employer(), request.familyId()));
    }
}
