package gym.membership.support;

import gym.membership.domain.Applicant;
import gym.membership.port.out.MemberDirectory;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The Member service, faked in memory: one id per email, as the real one does.
 */
public class FakeMemberDirectory implements MemberDirectory {

    public final Map<String, Applicant> registered = new LinkedHashMap<>();
    private final Map<String, String> ids = new LinkedHashMap<>();

    @Override
    public Optional<String> findIdByEmail(String email) {
        return Optional.ofNullable(ids.get(email.toLowerCase()));
    }

    @Override
    public String register(Applicant applicant) {
        String id = ids.computeIfAbsent(applicant.email().toLowerCase(), email -> "m-" + (ids.size() + 1));
        registered.put(id, applicant);
        return id;
    }
}
