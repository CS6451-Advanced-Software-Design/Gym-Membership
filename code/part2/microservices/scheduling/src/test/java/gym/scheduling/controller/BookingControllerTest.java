package gym.scheduling.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import gym.scheduling.domain.Booking;
import gym.scheduling.domain.GymClass;
import gym.scheduling.port.out.BookingRepository;
import gym.scheduling.port.out.GymClassRepository;
import gym.scheduling.service.BookingCommandService;
import gym.scheduling.service.BookingService;
import gym.scheduling.support.FakeBilling;
import gym.scheduling.support.FakeMemberships;
import gym.scheduling.support.InMemoryRepository;
import gym.scheduling.support.RecordedNotifications;
import gym.scheduling.support.TestClock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * The booking API answers with the Part 1 URLs, JSON and problem statuses, plus 503 when a service is down.
 */
class BookingControllerTest {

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
    private final FakeMemberships memberships = new FakeMemberships();
    private final BookingService receiver = new BookingService(classes, bookings, memberships, new FakeBilling(),
            new RecordedNotifications(), new TestClock(TODAY));

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new BookingController(new BookingCommandService(receiver, receiver, receiver)))
            .setControllerAdvice(new ErrorHandler())
            .build();

    @Test
    void bookingAPlaceIs201WithTheBooking() throws Exception {
        spinClass(10);
        memberships.active("m1");

        book("m1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").value("m1"))
                .andExpect(jsonPath("$.classId").value("c1"))
                .andExpect(jsonPath("$.bookingId").isString())
                .andExpect(jsonPath("$.waitlistPosition").value(0));
    }

    @Test
    void aFullClassIs201WithAWaitlistPositionAndNoBooking() throws Exception {
        spinClass(1);
        memberships.active("m1");
        memberships.active("m2");
        book("m1");

        book("m2")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingId").value(nullValue()))
                .andExpect(jsonPath("$.waitlistPosition").value(1));
    }

    @Test
    void cancellingIs200WithTheCancelledBooking() throws Exception {
        spinClass(10);
        memberships.active("m1");
        String bookingId = receiver.book("m1", "c1").booking().bookingId();

        mvc.perform(post("/bookings/{bookingId}/cancel", bookingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingId").value(bookingId))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.bookedAt").value("2026-11-02T09:00:00"));
    }

    @Test
    void undoIs204AndTakesTheBookingBack() throws Exception {
        spinClass(10);
        memberships.active("m1");
        book("m1");

        mvc.perform(post("/members/{memberId}/bookings/undo", "m1")).andExpect(status().isNoContent());

        mvc.perform(post("/members/{memberId}/bookings/undo", "m1"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Member m1 has nothing to undo"));
    }

    @Test
    void anUnknownClassOrBookingIs404() throws Exception {
        memberships.active("m1");

        mvc.perform(post("/classes/{classId}/bookings", "nobody").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\": \"m1\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Class nobody not found"));
        mvc.perform(post("/bookings/{bookingId}/cancel", "nobody")).andExpect(status().isNotFound());
    }

    @Test
    void aBrokenRuleIs422() throws Exception {
        spinClass(10);
        memberships.active("m1");
        memberships.moveTo("m1", FakeMemberships.Status.FROZEN);

        book("m1").andExpect(status().isUnprocessableContent());
    }

    @Test
    void aMissingMemberIdIs400() throws Exception {
        spinClass(10);

        mvc.perform(post("/classes/{classId}/bookings", "c1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aBookingWhileMembershipIsDownIs503() throws Exception {
        spinClass(10);
        memberships.active("m1");
        memberships.down = true;

        book("m1")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The Membership service is unavailable, please try again"));
    }

    private ResultActions book(String memberId) throws Exception {
        return mvc.perform(post("/classes/{classId}/bookings", "c1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\": \"" + memberId + "\"}"));
    }

    private void spinClass(int capacity) {
        classes.save(GymClass.schedule("c1", "Spin", LocalDateTime.of(2026, 11, 6, 18, 0), capacity, false));
    }
}
