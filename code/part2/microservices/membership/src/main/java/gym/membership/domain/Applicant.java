package gym.membership.domain;

/**
 * Someone signing up, as the Membership service sees them. In the monolith the plans checked a stored
 * {@code Member}; here the member belongs to the Member service, and eligibility is checked before it is
 * registered, so a refused sign-up stores nothing anywhere.
 *
 * @param name their full name
 * @param email where notifications go, and how a returning member is recognised
 * @param studentId their student ID, needed for the Student plan, or {@code null}
 * @param employer their employer, for the Corporate discount, or {@code null}
 * @param familyId shared with family members, for the Family discount, or {@code null}
 */
public record Applicant(String name, String email, String studentId, String employer, String familyId) {
}
