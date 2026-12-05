package gym.member.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.member.domain.Member;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class JsonFileMemberRepositoryTest {

    @TempDir
    Path directory;

    private final JsonMapper mapper = JsonMapper.builder().build();
    private JsonFileMemberRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JsonFileMemberRepository(new PersistenceProperties(directory), mapper);
    }

    @Test
    void aMemberSurvivesARestart() {
        Member member = new Member("m-1", "Ann Byrne", "ann@example.com", null, "Stripe", null);
        repository.save(member);

        JsonFileMemberRepository restarted = new JsonFileMemberRepository(new PersistenceProperties(directory), mapper);

        assertEquals(Optional.of(member), restarted.findById("m-1"));
    }

    @Test
    void findsAMemberByEmailCaseInsensitively() {
        repository.save(new Member("m-1", "Ann Byrne", "ann@example.com", null, null, null));

        assertEquals("m-1", repository.findByEmail("ANN@EXAMPLE.COM").orElseThrow().memberId());
        assertTrue(repository.findByEmail("nobody@example.com").isEmpty());
    }
}
