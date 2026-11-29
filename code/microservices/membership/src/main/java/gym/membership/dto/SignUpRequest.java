package gym.membership.dto;

import gym.membership.domain.PlanType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Someone joining the gym, and the plan they chose.
 *
 * @param name their full name
 * @param email where notifications go. Someone who left and joins again uses the same email
 * @param plan the plan they chose
 * @param studentId 8 digits, needed for the <code>STUDENT</code> plan
 * @param employer their employer, for the 15% Corporate discount
 * @param familyId the same for everyone in a family, for the 10% Family discount
 * @param referralCode the membership id of the member who referred them, who is credited €20
 */
public record SignUpRequest(
        @NotBlank String name,
        @NotBlank @Email String email,
        @NotNull PlanType plan,
        String studentId,
        String employer,
        String familyId,
        String referralCode) {
}
