package gym.scheduling.adapter.persistence;

import gym.scheduling.domain.GymClass;
import gym.scheduling.port.out.GymClassRepository;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JsonFileGymClassRepository extends JsonFileRepository<GymClass, String> implements GymClassRepository {

    public JsonFileGymClassRepository(PersistenceProperties properties, JsonMapper mapper) {
        super(properties.directory().resolve("classes.json"), GymClass.class, GymClass::classId, mapper);
    }
}
