package gym.scheduling.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * A member asking for a place in a class.
 *
 * @param memberId the member booking
 */
public record BookClassRequest(@NotBlank String memberId) {
}
