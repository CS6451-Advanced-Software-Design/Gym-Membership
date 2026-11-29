package gym.member.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.member.domain.Member;
import gym.member.domain.NotFoundException;
import gym.member.port.in.RegisterMemberUseCase.Applicant;
import gym.member.port.in.RegisterMemberUseCase.Registration;
import gym.member.port.out.MemberRepository;
import gym.member.support.InMemoryRepository;
import org.junit.jupiter.api.Test;

class MemberServiceTest {

    static class InMemoryMemberRepository extends InMemoryRepository<Member, String> implements MemberRepository {
        InMemoryMemberRepository() {
            super(Member::memberId);
        }
    }

    private final InMemoryMemberRepository members = new InMemoryMemberRepository();
    private final MemberService service = new MemberService(members);

    @Test
    void aNewApplicantBecomesANewMember() {
        Registration registration = service.register(new Applicant("Ann Byrne", "ann@example.com", null, null, null));

        assertTrue(registration.created());
        assertTrue(registration.member().memberId().startsWith("m-"));
        assertEquals(registration.member(), members.findById(registration.member().memberId()).orElseThrow());
    }

    @Test
    void aReturningMemberKeepsTheirIdAndGetsTheirNewDetails() {
        Member first = service.register(new Applicant("Ann Byrne", "ann@example.com", null, null, null)).member();

        Registration again = service.register(new Applicant("Ann Byrne", "ANN@example.com", null, "Stripe", null));

        assertFalse(again.created());
        assertEquals(first.memberId(), again.member().memberId());
        assertEquals("Stripe", again.member().employer());
        assertEquals(1, members.findAll().size());
    }

    @Test
    void twoApplicantsGetTwoIds() {
        String ann = service.register(new Applicant("Ann Byrne", "ann@example.com", null, null, null)).member().memberId();
        String bob = service.register(new Applicant("Bob Ryan", "bob@example.com", null, null, null)).member().memberId();

        assertNotEquals(ann, bob);
        assertEquals(2, service.members().size());
    }

    @Test
    void anUnknownMemberIsNotFound() {
        assertThrows(NotFoundException.class, () -> service.member("m-nope"));
        assertTrue(service.memberWithEmail("nobody@example.com").isEmpty());
    }
}
