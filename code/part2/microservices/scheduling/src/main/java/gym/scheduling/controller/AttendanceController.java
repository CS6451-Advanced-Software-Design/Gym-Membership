package gym.scheduling.controller;

import gym.scheduling.dto.BookingResponse;
import gym.scheduling.port.in.RecordAttendanceUseCase;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * UC8: Record Attendance, the Part 1 URLs and JSON, which the gateway routes here. Kept apart from
 * {@link BookingController} because a started class's bookings can no longer be booked, cancelled or undone.
 */
@RestController
public class AttendanceController {

    private final RecordAttendanceUseCase attendance;

    public AttendanceController(RecordAttendanceUseCase attendance) {
        this.attendance = attendance;
    }

    /**
     * Marks a booking as attended, once its class has started.
     *
     * @return 200 with the attended booking; 404 if there is no such booking; 422 if it isn't booked or the
     *         class hasn't started
     */
    @PostMapping("/bookings/{bookingId}/attended")
    @ResponseStatus(HttpStatus.OK)
    public BookingResponse markAttended(@PathVariable String bookingId) {
        return BookingResponse.from(attendance.markAttended(bookingId));
    }

    /**
     * Marks a booking as a no-show, once its class has started. Costs the member a €5 fee; 3 no-shows in 30
     * days suspend their booking for 7 days (BR-B4).
     *
     * @return 200 with the no-show booking; 404 if there is no such booking; 422 if it isn't booked or the
     *         class hasn't started
     */
    @PostMapping("/bookings/{bookingId}/no-show")
    @ResponseStatus(HttpStatus.OK)
    public BookingResponse markNoShow(@PathVariable String bookingId) {
        return BookingResponse.from(attendance.markNoShow(bookingId));
    }
}
