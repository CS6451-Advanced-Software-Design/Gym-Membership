package gym.billing.dto;

import java.math.BigDecimal;

/**
 * A referral credit.
 *
 * @param credit in euro: €20, less once the €60 yearly cap is near, or 0 once it is reached (BR-P3)
 */
public record CreditResponse(BigDecimal credit) {
}
