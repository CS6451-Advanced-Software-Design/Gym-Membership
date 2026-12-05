package gym.member.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Someone Membership is registering at sign-up (UC1), the fields {@code gym.membership.domain.Applicant}
 * sends.
 *
 * @param name their full name
 * @param email where notifications go. Someone who left and joins again uses the same email
 * @param studentId 8 digits, needed for the <code>STUDENT</code> plan, or null
 * @param employer their employer, for the 15% Corporate discount, or null
 * @param familyId the same for everyone in a family, for the 10% Family discount, or null
 */
public record ApplicantRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        String studentId,
        String employer,
        String familyId) {
}
