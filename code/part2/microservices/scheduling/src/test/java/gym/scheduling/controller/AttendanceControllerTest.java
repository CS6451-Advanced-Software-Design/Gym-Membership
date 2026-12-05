package gym.scheduling.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.GymClass;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.service.AttendanceService;
import gym.scheduling.support.FakeBilling;
import gym.scheduling.support.FakeMemberships;
import gym.scheduling.support.InMemoryRepository;
import gym.scheduling.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The attendance API answers with the Part 1 URLs, JSON and problem statuses.
 */
class AttendanceControllerTest {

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
    private static final LocalDateTime SPIN_STARTS = LocalDateTime.of(2026, 11, 2, 18, 0);

    private final InMemoryGymClassRepository classes = new InMemoryGymClassRepository();
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final FakeMemberships memberships = new FakeMemberships();
    private final TestClock clock = new TestClock(TODAY);
    private final AttendanceService service = new AttendanceService(classes, bookings, memberships, new FakeBilling(), clock);

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new AttendanceController(service))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @Test
    void markingAttendedIs200WithTheAttendedBooking() throws Exception {
        startedBooking();

        mvc.perform(post("/bookings/{bookingId}/attended", "b1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value("b1"))
                .andExpect(jsonPath("$.status").value("ATTENDED"));
    }

    @Test
    void markingANoShowIs200WithTheNoShowBooking() throws Exception {
        startedBooking();

        mvc.perform(post("/bookings/{bookingId}/no-show", "b1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value("b1"))
                .andExpect(jsonPath("$.status").value("NO_SHOW"));
    }

    @Test
    void anUnknownBookingIs404() throws Exception {
        mvc.perform(post("/bookings/{bookingId}/attended", "nobody")).andExpect(status().isNotFound());
    }

    @Test
    void aClassThatHasNotStartedIs422() throws Exception {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, 10, false));
        bookings.save(Booking.book("b1", "m1", "c1", TODAY.atTime(9, 0)));

        mvc.perform(post("/bookings/{bookingId}/attended", "b1")).andExpect(status().isUnprocessableContent());
    }

    private void startedBooking() {
        classes.save(GymClass.schedule("c1", "Spin", SPIN_STARTS, 10, false));
        memberships.active("m1");
        bookings.save(Booking.book("b1", "m1", "c1", SPIN_STARTS.minusDays(1)));
        clock.advanceDays(1);
    }
}
