package gym.scheduling.port.in;

import gym.scheduling.domain.GymClass;
import java.time.LocalDateTime;
import java.util.List;

/**
 * UC10: Manage Class Schedule. Lets staff add classes and see what is coming up.
 */
public interface ManageScheduleUseCase {

    /**
     * Adds a class to the schedule.
     *
     * <p>Pre: {@code startTime} is in the future and {@code capacity} is at least 1. Post: the class is stored
     * with nobody booked and nobody waiting.
     *
     * @return the new class
     * @throws gym.scheduling.domain.RuleViolationException if the start time has passed or the capacity is below 1
     */
    GymClass addClass(String name, LocalDateTime startTime, int capacity, boolean premium);

    /**
     * @return every class that hasn't started yet, soonest first, with the places left in each
     */
    List<ScheduledClass> schedule();

    /**
     * A class with its places left, which {@link GymClass} can't know because the bookings are kept apart from it.
     *
     * @param gymClass the class
     * @param placesLeft how many places can still be booked
     */
    record ScheduledClass(GymClass gymClass, int placesLeft) {
    }
}
