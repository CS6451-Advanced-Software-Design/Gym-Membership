package gym.member.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.member.domain.CheckIn;
import gym.member.domain.Member;
import gym.member.domain.NotFoundException;
import gym.member.domain.Notification;
import gym.member.domain.RuleViolationException;
import gym.member.port.out.CheckInRepository;
import gym.member.port.out.MemberRepository;
import gym.member.support.FakeMembershipGate;
import gym.member.support.InMemoryRepository;
import gym.member.support.TestClock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * The Member feature: viewing a profile, registering, and checking in. The check-in rule itself now belongs
 * to the Membership service; these tests show MemberService asks {@link FakeMembershipGate} for it rather
 * than deciding itself, and that a successful check-in notifies the member (Observer, via
 * {@code notifications::add}).
 */
class MemberServiceTest {

    private static final LocalDate JOINED = LocalDate.of(2026, 11, 2);

    static class InMemoryMemberRepository extends InMemoryRepository<Member, String> implements MemberRepository {
        InMemoryMemberRepository() {
            super(Member::memberId);
        }
    }

    static class InMemoryCheckInRepository extends InMemoryRepository<CheckIn, String> implements CheckInRepository {
        InMemoryCheckInRepository() {
            super(CheckIn::checkInId);
        }
    }

    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final FakeMembershipGate memberships = new FakeMembershipGate();
    private final InMemoryCheckInRepository checkIns = new InMemoryCheckInRepository();
    private final List<Notification> notifications = new ArrayList<>();
    private final TestClock clock = new TestClock(JOINED);

    private final MemberService service = new MemberService(members, memberships, checkIns, notifications::add, clock);

    @Test
    void registeringStoresTheMember() {
        Member member = service.register("Ann Byrne", "ann@example.com", null, "Stripe", null);

        assertEquals("Ann Byrne", member.name());
        assertEquals(Optional.of(member), members.findById(member.memberId()));
    }

    @Test
    void findsAReturningMemberByEmail() {
        Member member = service.register("Ann Byrne", "ann@example.com", null, null, null);

        assertEquals(Optional.of(member), service.findByEmail("ann@example.com"));
        assertTrue(service.findByEmail("new@example.com").isEmpty());
    }

    @Test
    void checkingInRecordsAVisitAndNotifiesTheMember() {
        Member member = member("m1");
        memberships.currentMembership("m1", "ms-1", true);

        CheckIn checkIn = service.checkIn(member.memberId());

        assertEquals("m1", checkIn.memberId());
        assertEquals("ms-1", checkIn.membershipId());
        assertTrue(checkIns.findById(checkIn.checkInId()).isPresent());
        assertEquals("Checked in", notifications.getLast().subject());
    }

    @Test
    void aMembershipThatRefusesCheckInIsRespected() {
        member("m1");
        memberships.currentMembership("m1", "ms-1", false);

        assertThrows(RuleViolationException.class, () -> service.checkIn("m1"));
        assertTrue(checkIns.findAll().isEmpty());
    }

    @Test
    void checkingInForAnUnknownMemberIsRefused() {
        assertThrows(NotFoundException.class, () -> service.checkIn("nobody"));
    }

    @Test
    void checkingInWithoutACurrentMembershipIsRefused() {
        member("m1");

        assertThrows(NotFoundException.class, () -> service.checkIn("m1"));
    }

    @Test
    void historyListsCheckInsOldestFirst() {
        Member member = member("m1");
        memberships.currentMembership("m1", "ms-1", true);

        CheckIn first = service.checkIn(member.memberId());
        clock.advanceDays(1);
        CheckIn second = service.checkIn(member.memberId());

        assertEquals(List.of(first, second), service.history("m1"));
    }

    @Test
    void viewingAnUnknownMemberIsRefused() {
        assertThrows(NotFoundException.class, () -> service.member("nobody"));
    }

    private Member member(String memberId) {
        return members.save(new Member(memberId, "Ann", memberId + "@example.com", null, null, null));
    }
}
