package gym.billing.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Names the membership a request from the Membership service is about.
 *
 * @param membershipId the membership to bill, credit or charge
 */
public record MembershipRequest(@NotBlank String membershipId) {
}
