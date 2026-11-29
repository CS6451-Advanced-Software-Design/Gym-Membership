package gym.member.controller;

import gym.member.domain.Member;
import gym.member.dto.MemberResponse;
import gym.member.dto.RegisterMemberRequest;
import gym.member.port.in.RegisterMemberUseCase;
import gym.member.port.in.RegisterMemberUseCase.Applicant;
import gym.member.port.in.RegisterMemberUseCase.Registration;
import gym.member.port.in.ViewMemberUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The Member service's API.
 *
 * <p>GET /members/{memberId} is the monolith's own path, which the gateway sends here. GET /members and
 * POST /members are for the other services: the gateway has no route for /members on its own, so clients
 * can't reach them.
 */
@RestController
public class MemberController {

    private final ViewMemberUseCase view;
    private final RegisterMemberUseCase register;

    public MemberController(ViewMemberUseCase view, RegisterMemberUseCase register) {
        this.view = view;
        this.register = register;
    }

    /**
     * Shows a member: their name and email, and the student ID, employer or family that make them eligible
     * for the Student plan or a discount. 404 if no member has this id.
     */
    @GetMapping("/members/{memberId}")
    public MemberResponse member(@PathVariable String memberId) {
        return MemberResponse.from(view.member(memberId));
    }

    /**
     * Every member, or with {@code email} the one member who has it (an empty list if nobody does).
     * Membership uses the email to recognise a returning member, and Billing the list to find families.
     */
    @GetMapping("/members")
    public List<MemberResponse> members(@RequestParam(required = false) String email) {
        Stream<Member> found = email == null
                ? view.members().stream()
                : view.memberWithEmail(email).stream();
        return found.map(MemberResponse::from).toList();
    }

    /**
     * Registers the applicant Membership is signing up: 201 with a new member, or 200 with the returning
     * member who already had this email, their id unchanged.
     */
    @PostMapping("/members")
    public ResponseEntity<MemberResponse> register(@Valid @RequestBody RegisterMemberRequest request) {
        Registration registration = register.register(new Applicant(request.name(), request.email(),
                request.studentId(), request.employer(), request.familyId()));
        HttpStatus status = registration.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(MemberResponse.from(registration.member()));
    }
}
