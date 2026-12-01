package gym.billing.dto;

import gym.billing.domain.ChargeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * A fee or penalty for a membership's next invoice.
 *
 * @param membershipId the membership that pays it
 * @param type <code>LATE_CANCELLATION</code>, <code>NO_SHOW</code> or <code>PREMIUM_SURCHARGE</code>
 * @param amount in euro, positive
 */
public record ChargeRequest(@NotBlank String membershipId, @NotNull ChargeType type, @NotNull BigDecimal amount) {
}
