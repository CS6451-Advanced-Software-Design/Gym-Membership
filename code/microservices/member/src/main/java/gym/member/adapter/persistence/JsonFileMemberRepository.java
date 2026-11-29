package gym.member.adapter.persistence;

import gym.member.domain.Member;
import gym.member.port.out.MemberRepository;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps members in members.json, in this service's own folder. No other service reads the file: they ask
 * this service over HTTP instead (database per service).
 */
@Repository
public class JsonFileMemberRepository extends JsonFileRepository<Member, String> implements MemberRepository {

    public JsonFileMemberRepository(PersistenceProperties properties, JsonMapper mapper) {
        super(properties.directory().resolve("members.json"), Member.class, Member::memberId, mapper);
    }
}
