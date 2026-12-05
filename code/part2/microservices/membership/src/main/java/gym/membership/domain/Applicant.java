package gym.membership.domain;

/**
 * Someone signing up. The plan checks they are eligible before the Member service registers them, so a
 * refused sign-up stores nothing.
 *
 * @param name their full name
 * @param email where notifications go, and how a returning member is recognised
 * @param studentId their student ID, needed for the Student plan, or {@code null}
 * @param employer their employer, for the Corporate discount, or {@code null}
 * @param familyId shared with family members, for the Family discount, or {@code null}
 */
public record Applicant(String name, String email, String studentId, String employer, String familyId) {
}
