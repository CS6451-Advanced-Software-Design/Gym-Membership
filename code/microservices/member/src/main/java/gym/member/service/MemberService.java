package gym.member.service;

import gym.member.domain.Member;
import gym.member.domain.NotFoundException;
import gym.member.port.in.RegisterMemberUseCase;
import gym.member.port.in.ViewMemberUseCase;
import gym.member.port.out.MemberRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Registers and shows members. In the monolith, registering was one line inside Sign Up; as its own
 * operation with its own output (Chen's rule 3), it is what this service is for.
 */
@Service
public class MemberService implements RegisterMemberUseCase, ViewMemberUseCase {

    private final MemberRepository members;

    public MemberService(MemberRepository members) {
        this.members = members;
    }

    @Override
    public synchronized Registration register(Applicant applicant) {
        Optional<Member> returning = members.findByEmail(applicant.email());
        Member member = returning
                .map(known -> known.withDetails(applicant.name(), applicant.email(), applicant.studentId(),
                        applicant.employer(), applicant.familyId()))
                .orElseGet(() -> new Member(newId(), applicant.name(), applicant.email(), applicant.studentId(),
                        applicant.employer(), applicant.familyId()));
        return new Registration(members.save(member), returning.isEmpty());
    }

    @Override
    public Member member(String memberId) {
        return members.findById(memberId).orElseThrow(() -> new NotFoundException("Member", memberId));
    }

    @Override
    public Optional<Member> memberWithEmail(String email) {
        return members.findByEmail(email);
    }

    @Override
    public List<Member> members() {
        return members.findAll();
    }

    private static String newId() {
        return "m-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
