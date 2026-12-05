package gym.member.service;

import gym.member.domain.CheckIn;
import gym.member.domain.Member;
import gym.member.domain.NotFoundException;
import gym.member.domain.Notification;
import gym.member.domain.RuleViolationException;
import gym.member.port.in.CheckInUseCase;
import gym.member.port.in.RegisterMemberUseCase;
import gym.member.port.in.ViewMemberUseCase;
import gym.member.port.out.CheckInRepository;
import gym.member.port.out.MemberRepository;
import gym.member.port.out.MembershipGate;
import gym.member.port.out.MembershipGate.CurrentMembership;
import gym.member.port.out.NotificationSender;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The Member feature: profiles, registration, and check-ins. In the monolith, the check-in rule (state and
 * plan) lived in {@code Membership.canCheckIn}, read through a shared repository; now that decision belongs
 * to the Membership service, so this asks {@link MembershipGate} instead, and notifies the member once a
 * visit is recorded (Observer, via {@link NotificationSender}), same as before.
 */
@Service
public class MemberService implements ViewMemberUseCase, RegisterMemberUseCase, CheckInUseCase {

    private final MemberRepository members;
    private final MembershipGate memberships;
    private final CheckInRepository checkIns;
    private final NotificationSender notifications;
    private final Clock clock;

    public MemberService(
            MemberRepository members,
            MembershipGate memberships,
            CheckInRepository checkIns,
            NotificationSender notifications,
            Clock clock) {
        this.members = members;
        this.memberships = memberships;
        this.checkIns = checkIns;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public Member member(String memberId) {
        return members.findById(memberId).orElseThrow(() -> new NotFoundException("Member", memberId));
    }

    @Override
    public Member register(String name, String email, String studentId, String employer, String familyId) {
        return members.save(new Member(newId("m-"), name, email, studentId, employer, familyId));
    }

    @Override
    public Optional<Member> findByEmail(String email) {
        return members.findByEmail(email);
    }

    @Override
    public CheckIn checkIn(String memberId) {
        Member member = member(memberId);
        LocalDateTime now = LocalDateTime.now(clock);
        CurrentMembership membership = memberships.currentMembership(member.memberId(), now);
        if (!membership.canCheckIn()) {
            throw new RuleViolationException("Membership " + membership.membershipId() + " can't check in right now");
        }
        CheckIn checkIn = checkIns.save(new CheckIn(newId("ci-"), member.memberId(), membership.membershipId(), now));
        notifications.send(new Notification(member.memberId(), "Checked in", "You're checked in. Enjoy your workout."));
        return checkIn;
    }

    @Override
    public List<CheckIn> history(String memberId) {
        member(memberId);
        return checkIns.findAll().stream()
                .filter(checkIn -> checkIn.memberId().equals(memberId))
                .sorted(Comparator.comparing(CheckIn::at))
                .toList();
    }

    private static String newId(String prefix) {
        return prefix + UUID.randomUUID().toString().substring(0, 8);
    }
}
