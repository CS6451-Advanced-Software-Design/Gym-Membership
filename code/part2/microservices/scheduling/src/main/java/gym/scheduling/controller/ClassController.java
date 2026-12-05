package gym.scheduling.controller;

import gym.scheduling.domain.GymClass;
import gym.scheduling.dto.AddClassRequest;
import gym.scheduling.dto.ClassResponse;
import gym.scheduling.port.in.ManageScheduleUseCase;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * UC10: the class timetable, the Part 1 URLs and JSON, which the gateway now routes to this service.
 */
@RestController
public class ClassController {

    private final ManageScheduleUseCase schedule;

    public ClassController(ManageScheduleUseCase schedule) {
        this.schedule = schedule;
    }

    /**
     * Every class that hasn't started yet, soonest first, with its places left and the size of its waitlist.
     *
     * @return 200 with the upcoming classes
     */
    @GetMapping("/classes")
    @ResponseStatus(HttpStatus.OK)
    public List<ClassResponse> schedule() {
        return schedule.schedule().stream()
                .map(scheduled -> ClassResponse.from(scheduled.gymClass(), scheduled.placesLeft()))
                .toList();
    }

    /**
     * Puts a new class on the timetable with every place free.
     *
     * @return 201 with the new class; 422 if the start time has passed or the capacity is below 1
     */
    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    public ClassResponse addClass(@Valid @RequestBody AddClassRequest request) {
        boolean premium = Boolean.TRUE.equals(request.premium());
        GymClass added = schedule.addClass(request.name(), request.startTime(), request.capacity(), premium);
        return ClassResponse.from(added, added.capacity());
    }
}
