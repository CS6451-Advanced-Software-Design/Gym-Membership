package gym.member.adapter.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gym.member.domain.Member;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
        repository = new JsonFileMemberRepository(new PersistenceProperties(directory.resolve("data")), mapper);
    }

    @Test
    void startsEmptyWithoutAFile() {
        assertEquals(List.of(), repository.findAll());
        assertFalse(Files.exists(directory.resolve("data").resolve("members.json")));
    }

    @Test
    void membersSurviveARestart() {
        Member ann = new Member("m-1", "Ann Byrne", "ann@example.com", "24123456", "Stripe", "byrne");
        repository.save(ann);

        JsonFileMemberRepository restarted = new JsonFileMemberRepository(new PersistenceProperties(directory.resolve("data")), mapper);

        assertEquals(Optional.of(ann), restarted.findById("m-1"));
        assertTrue(Files.exists(directory.resolve("data").resolve("members.json")));
    }

    @Test
    void findsAMemberByEmailWhateverTheCase() {
        repository.save(new Member("m-1", "Ann Byrne", "Ann@Example.com", null, null, null));

        assertEquals("m-1", repository.findByEmail("ann@example.com").orElseThrow().memberId());
        assertTrue(repository.findByEmail("bob@example.com").isEmpty());
    }

    @Test
    void savingTheSameIdReplacesTheMember() {
        repository.save(new Member("m-1", "Ann Byrne", "ann@example.com", null, null, null));
        repository.save(new Member("m-1", "Ann Byrne", "ann@example.com", null, "Stripe", null));

        assertEquals(1, repository.findAll().size());
        assertEquals("Stripe", repository.findAll().getFirst().employer());
    }
}
