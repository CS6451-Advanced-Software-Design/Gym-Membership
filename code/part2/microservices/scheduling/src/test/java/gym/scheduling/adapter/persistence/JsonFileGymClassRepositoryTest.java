package gym.scheduling.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;

import gym.scheduling.domain.GymClass;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class JsonFileGymClassRepositoryTest {

    @TempDir
    Path directory;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private JsonFileGymClassRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JsonFileGymClassRepository(new PersistenceProperties(directory), mapper);
    }

    @Test
    void aClassSurvivesARestart() {
        GymClass gymClass = GymClass.schedule("c-1", "Spin", LocalDateTime.of(2026, 1, 5, 18, 0), 10, false);
        repository.save(gymClass);

        JsonFileGymClassRepository restarted = new JsonFileGymClassRepository(new PersistenceProperties(directory), mapper);

        assertEquals(Optional.of(gymClass), restarted.findById("c-1"));
    }
}
