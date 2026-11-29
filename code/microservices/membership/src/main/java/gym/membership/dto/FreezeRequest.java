package gym.membership.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Freezes a membership.
 *
 * @param months how long to freeze it for, 1 to 3
 */
public record FreezeRequest(@NotNull Integer months) {
}
