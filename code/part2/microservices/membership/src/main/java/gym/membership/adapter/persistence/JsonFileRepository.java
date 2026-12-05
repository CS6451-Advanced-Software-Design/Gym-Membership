package gym.membership.adapter.persistence;

import gym.membership.port.out.Repository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps one type of object as a list in a JSON file. The file is read on first use and rewritten on every
 * change.
 */
public class JsonFileRepository<T, ID> implements Repository<T, ID> {

    private final Path file;
    private final JavaType listType;
    private final Function<T, ID> identity;
    private final JsonMapper mapper;
    private final Map<ID, T> entities = new LinkedHashMap<>();
    private boolean loaded;

    /**
     * @param file the JSON file, created on the first save if it doesn't exist
     * @param type the class stored in the file
     * @param identity reads the id of an object, e.g. {@code Membership::membershipId}
     * @param mapper the application's JSON mapper
     */
    public JsonFileRepository(Path file, Class<T> type, Function<T, ID> identity, JsonMapper mapper) {
        this.file = file;
        this.listType = mapper.getTypeFactory().constructCollectionType(List.class, type);
        this.identity = identity;
        this.mapper = mapper;
    }

    @Override
    public synchronized Optional<T> findById(ID id) {
        load();
        return Optional.ofNullable(entities.get(id));
    }

    @Override
    public synchronized List<T> findAll() {
        load();
        return List.copyOf(entities.values());
    }

    @Override
    public synchronized T save(T entity) {
        load();
        entities.put(identity.apply(entity), entity);
        write();
        return entity;
    }

    @Override
    public synchronized void deleteById(ID id) {
        load();
        if (entities.remove(id) != null) {
            write();
        }
    }

    private void load() {
        if (loaded) {
            return;
        }
        if (Files.exists(file)) {
            List<T> stored = mapper.readValue(file.toFile(), listType);
            stored.forEach(entity -> entities.put(identity.apply(entity), entity));
        }
        loaded = true;
    }

    /**
     * Writes a temporary file and then moves it into place, so a crash never leaves a half-written file.
     */
    private void write() {
        try {
            Path directory = file.toAbsolutePath().getParent();
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, file.getFileName().toString(), ".tmp");
            mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), entities.values());
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not write " + file, exception);
        }
    }
}
