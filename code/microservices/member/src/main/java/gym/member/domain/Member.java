package gym.member.domain;

import java.util.Objects;

/**
 * A person who holds, or once held, a membership. Moved unchanged from the Part 1 monolith: in the purified
 * DFD it is the output data of "register member", the one operation that produces it (Chen's rule 4), so it
 * lives in this service alone.
 *
 * @param memberId the member id
 * @param name their full name
 * @param email where notifications go, and how a returning member is recognised
 * @param studentId their student ID for the Student plan, or {@code null}
 * @param employer their employer for the Corporate discount (BR-P2), or {@code null}
 * @param familyId shared by members of one family for the Family discount (BR-P2), or {@code null}
 */
public record Member(String memberId, String name, String email, String studentId, String employer, String familyId) {

    public Member {
        Objects.requireNonNull(memberId, "memberId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(email, "email");
    }

    public boolean isCorporate() {
        return employer != null && !employer.isBlank();
    }

    public boolean hasFamily() {
        return familyId != null && !familyId.isBlank();
    }

    /**
     * The same member with new details, e.g. someone who left and joins again with a new employer.
     * The id stays, so their history still points at them.
     */
    public Member withDetails(String name, String email, String studentId, String employer, String familyId) {
        return new Member(memberId, name, email, studentId, employer, familyId);
    }
}
