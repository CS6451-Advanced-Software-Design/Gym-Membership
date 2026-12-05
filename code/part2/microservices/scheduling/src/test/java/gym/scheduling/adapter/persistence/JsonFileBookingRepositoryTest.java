package gym.scheduling.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import gym.scheduling.domain.Booking;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class JsonFileBookingRepositoryTest {

    @TempDir
    Path directory;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private JsonFileBookingRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JsonFileBookingRepository(new PersistenceProperties(directory), mapper);
    }

    @Test
    void aBookingSurvivesARestart() {
        Booking booking = Booking.book("b-1", "m-1", "c-1", LocalDateTime.of(2026, 1, 5, 18, 0));
        repository.save(booking);

        JsonFileBookingRepository restarted = new JsonFileBookingRepository(new PersistenceProperties(directory), mapper);

        assertEquals(Optional.of(booking), restarted.findById("b-1"));
    }
}
