package gym.membership.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.membership.domain.Membership;
import gym.membership.domain.MembershipStatus;
import gym.membership.domain.PlanType;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class JsonFileMembershipRepositoryTest {

    private static final LocalDate JOINED = LocalDate.of(2026, 11, 2);

    @TempDir
    Path directory;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private JsonFileMembershipRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JsonFileMembershipRepository(new PersistenceProperties(directory), mapper);
    }

    @Test
    void aFrozenMembershipKeepsItsFreezeThroughARestart() {
        Membership frozen = new Membership("ms-1", "m-1", PlanType.MONTHLY, JOINED, MembershipStatus.ACTIVE)
                .freeze(2, JOINED.plusMonths(1));
        repository.save(frozen);

        JsonFileMembershipRepository restarted = new JsonFileMembershipRepository(new PersistenceProperties(directory), mapper);

        assertEquals(Optional.of(frozen), restarted.findById("ms-1"));
        assertEquals(JOINED.plusMonths(3), restarted.findById("ms-1").orElseThrow().currentFreeze().endDate());
    }

    @Test
    void theCurrentMembershipIsTheOneThatIsntCancelled() {
        repository.save(new Membership("ms-1", "m-1", PlanType.MONTHLY, JOINED, MembershipStatus.CANCELLED));
        repository.save(new Membership("ms-2", "m-1", PlanType.ANNUAL, JOINED.plusMonths(2), MembershipStatus.ACTIVE));
        repository.save(new Membership("ms-3", "m-2", PlanType.MONTHLY, JOINED, MembershipStatus.TRIAL));

        assertEquals("ms-2", repository.findCurrent("m-1").orElseThrow().membershipId());
        assertEquals(List.of("ms-1", "ms-2"), repository.findByMemberId("m-1").stream().map(Membership::membershipId).toList());
        assertTrue(repository.findCurrent("m-unknown").isEmpty());
    }
}
