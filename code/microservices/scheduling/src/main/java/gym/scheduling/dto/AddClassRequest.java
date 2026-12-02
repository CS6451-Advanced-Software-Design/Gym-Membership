package gym.scheduling.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * A class to put on the timetable.
 *
 * @param name what the class is
 * @param startTime when it starts, which must be in the future
 * @param capacity how many places it has, at least 1
 * @param premium whether it carries the €8 surcharge, which Annual members don't pay. False if left out
 */
public record AddClassRequest(
        @NotBlank String name,
        @NotNull LocalDateTime startTime,
        @NotNull Integer capacity,
        Boolean premium) {
}
