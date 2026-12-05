package gym.scheduling.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.GymClass;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.service.ScheduleService;
import gym.scheduling.support.InMemoryRepository;
import gym.scheduling.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The schedule API answers with the Part 1 URLs, JSON and problem statuses.
 */
class ClassControllerTest {

    static class InMemoryGymClassRepository extends InMemoryRepository<GymClass, String> implements GymClassRepository {
        InMemoryGymClassRepository() {
            super(GymClass::classId);
        }
    }

    static class InMemoryBookingRepository extends InMemoryRepository<Booking, String> implements BookingRepository {
        InMemoryBookingRepository() {
            super(Booking::bookingId);
        }
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);

    private final InMemoryGymClassRepository classes = new InMemoryGymClassRepository();
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final ScheduleService service = new ScheduleService(classes, bookings, new TestClock(TODAY));

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new ClassController(service))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @Test
    void addingAClassIs201WithTheNewClass() throws Exception {
        mvc.perform(post("/classes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Spin\", \"startTime\": \"2026-11-06T18:00:00\", \"capacity\": 12, \"premium\": true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Spin"))
                .andExpect(jsonPath("$.capacity").value(12))
                .andExpect(jsonPath("$.premium").value(true))
                .andExpect(jsonPath("$.placesLeft").value(12))
                .andExpect(jsonPath("$.waitlistSize").value(0));
    }

    @Test
    void aClassInThePastIs422() throws Exception {
        mvc.perform(post("/classes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Spin\", \"startTime\": \"2026-10-01T18:00:00\", \"capacity\": 12}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void aMissingNameIs400() throws Exception {
        mvc.perform(post("/classes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"startTime\": \"2026-11-06T18:00:00\", \"capacity\": 12}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theScheduleListsUpcomingClasses() throws Exception {
        classes.save(GymClass.schedule("c1", "Spin", LocalDateTime.of(2026, 11, 6, 18, 0), 1, false));
        bookings.save(Booking.book("b1", "m1", "c1", LocalDateTime.of(2026, 11, 2, 9, 0)));

        mvc.perform(get("/classes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].classId").value("c1"))
                .andExpect(jsonPath("$[0].placesLeft").value(0));
    }
}
