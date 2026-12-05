package gym.scheduling.adapter.persistence;

import gym.scheduling.domain.Booking;
import gym.scheduling.port.out.BookingRepository;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JsonFileBookingRepository extends JsonFileRepository<Booking, String> implements BookingRepository {

    public JsonFileBookingRepository(PersistenceProperties properties, JsonMapper mapper) {
        super(properties.directory().resolve("bookings.json"), Booking.class, Booking::bookingId, mapper);
    }
}
