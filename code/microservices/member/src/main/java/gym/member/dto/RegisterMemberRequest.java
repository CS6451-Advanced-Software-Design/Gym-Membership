package gym.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * The applicant Membership registers at sign-up.
 *
 * @param name their full name
 * @param email where notifications go. Someone who left and joins again uses the same email
 * @param studentId 8 digits for the Student plan, or null
 * @param employer their employer, or null
 * @param familyId the same for everyone in a family, or null
 */
public record RegisterMemberRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        String studentId,
        String employer,
        String familyId) {
}
