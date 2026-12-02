package gym.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/**
 * Bills a new membership's first payment.
 *
 * @param membershipId the membership just opened
 * @param joined the day it started, which the first month is pro-rated from (BR-P4)
 */
public record FirstMonthRequest(@NotBlank String membershipId, @NotNull LocalDate joined) {
}
