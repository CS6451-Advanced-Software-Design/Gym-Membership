package gym.membership.adapter.persistence;

import gym.membership.domain.Membership;
import gym.membership.port.out.MembershipRepository;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps memberships in memberships.json. Only this service reads the file; other services ask over HTTP
 * (database per service).
 */
@Repository
public class JsonFileMembershipRepository extends JsonFileRepository<Membership, String> implements MembershipRepository {

    public JsonFileMembershipRepository(PersistenceProperties properties, JsonMapper mapper) {
        super(properties.directory().resolve("memberships.json"), Membership.class, Membership::membershipId, mapper);
    }
}
