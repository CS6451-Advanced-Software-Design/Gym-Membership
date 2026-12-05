package gym.membership.controller;

import gym.membership.dto.AccessResponse;
import gym.membership.dto.MembershipResponse;
import gym.membership.port.in.ShareMembershipUseCase;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * What the other services ask of a membership. In the monolith, Scheduling, Attendance and Billing read and
 * saved memberships through the shared repository; now only this service touches memberships.json, so these
 * requests replace those reads and writes:
 *
 * <table>
 *   <caption>Who calls what</caption>
 *   <tr><th>Request</th><th>Caller</th><th>Replaces</th></tr>
 *   <tr><td>GET /memberships?memberId=</td><td>Scheduling, Attendance</td><td>finding the member's current membership</td></tr>
 *   <tr><td>GET /memberships</td><td>Billing</td><td>the monthly run over every membership, and finding families</td></tr>
 *   <tr><td>GET /memberships/{id}/access?at=</td><td>Scheduling, Attendance</td><td>canBook, canCheckIn, allowsClassAt, paysLateCancellationFee</td></tr>
 *   <tr><td>POST /memberships/{id}/bookings</td><td>Scheduling</td><td>saving membership.recordBooking()</td></tr>
 *   <tr><td>POST /memberships/{id}/bookings/undo</td><td>Scheduling</td><td>saving membership.undoBooking()</td></tr>
 * </table>
 */
@RestController
public class ShareMembershipController {

    private final ShareMembershipUseCase memberships;

    public ShareMembershipController(ShareMembershipUseCase memberships) {
        this.memberships = memberships;
    }

    /**
     * Every membership, oldest first, or with {@code memberId} only that member's. Their current one is the
     * one that isn't CANCELLED.
     */
    @GetMapping("/memberships")
    public List<MembershipResponse> memberships(@RequestParam(required = false) String memberId) {
        return memberships.memberships(memberId).stream().map(MembershipResponse::from).toList();
    }

    /**
     * What the membership allows at {@code at}, e.g. a check-in now or a class's start time.
     */
    @GetMapping("/memberships/{membershipId}/access")
    public AccessResponse access(@PathVariable String membershipId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime at) {
        return AccessResponse.from(memberships.access(membershipId, at));
    }

    /**
     * Counts a booked class against a Trial's 2. 422 if the state refuses it.
     */
    @PostMapping("/memberships/{membershipId}/bookings")
    public MembershipResponse recordBooking(@PathVariable String membershipId) {
        return MembershipResponse.from(memberships.recordBooking(membershipId));
    }

    /**
     * Hands back a booking counted against a Trial, when it is cancelled or undone.
     */
    @PostMapping("/memberships/{membershipId}/bookings/undo")
    public MembershipResponse undoBooking(@PathVariable String membershipId) {
        return MembershipResponse.from(memberships.undoBooking(membershipId));
    }
}
