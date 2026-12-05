package gym.member.controller;

import gym.member.dto.CheckInResponse;
import gym.member.dto.MemberResponse;
import gym.member.port.in.CheckInUseCase;
import gym.member.port.in.ViewMemberUseCase;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The Part 1 Member API, which the gateway routes here: the same paths, JSON and problems as the monolith.
 *
 * <p>A check-in is only recorded if the member's current membership lets them in right now (asked of the
 * Membership service): state (a <code>TRIAL</code> or <code>ACTIVE</code> membership can check in; a
 * <code>FROZEN</code>, <code>LAPSED</code> or <code>CANCELLED</code> one can't) and plan (an Off-Peak plan
 * only lets the member in on weekdays, from 10:00 to 16:00).
 */
@RestController
public class MemberController {

    private final ViewMemberUseCase view;
    private final CheckInUseCase checkIns;

    public MemberController(ViewMemberUseCase view, CheckInUseCase checkIns) {
        this.view = view;
        this.checkIns = checkIns;
    }

    /**
     * Shows a member: their name and email, and the student ID, employer or family that make them eligible
     * for the Student plan or a discount.
     */
    @GetMapping("/members/{memberId}")
    @ResponseStatus(HttpStatus.OK)
    public MemberResponse member(@PathVariable String memberId) {
        return MemberResponse.from(view.member(memberId));
    }

    /**
     * Checks a member in: records a visit against their current membership, and sends them a notification.
     */
    @PostMapping("/members/{memberId}/check-ins")
    @ResponseStatus(HttpStatus.CREATED)
    public CheckInResponse checkIn(@PathVariable String memberId) {
        return CheckInResponse.from(checkIns.checkIn(memberId));
    }

    /**
     * Lists every visit the member has checked in for, across all their memberships, oldest first.
     */
    @GetMapping("/members/{memberId}/check-ins")
    @ResponseStatus(HttpStatus.OK)
    public List<CheckInResponse> history(@PathVariable String memberId) {
        return checkIns.history(memberId).stream().map(CheckInResponse::from).toList();
    }
}
