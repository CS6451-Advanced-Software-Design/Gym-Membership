package io.openruntimes.java;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * One version of the gym system, running inside this function's container: the monolith, or the gateway with the
 * four microservices behind it. Each service is the unchanged jar from the v2.0.0 release, downloaded when the
 * container starts and run as its own JVM on a local port, the way Compose runs them side by side.
 *
 * <p>The container's disk is temporary, so the JSON files start empty whenever Appwrite starts a new container.
 */
final class Deployment {

    private static final String RELEASE =
            "https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/releases/download/v2.0.0/";
    private static final Path HOME = Path.of("/tmp/gym");
    private static final Duration STARTUP = Duration.ofMinutes(3);

    /** The flags Railway ran with: small and quick to start, since every JVM shares one container. */
    private static final String JVM = "-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -Xmx256m";

    private final List<Service> services;
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private CompletableFuture<Void> ready;

    private Deployment(List<Service> services) {
        this.services = services;
    }

    /** The version a function runs, from its id: {@code gym-microservices}, or anything else for the monolith. */
    static Deployment of(String functionId) {
        if ("gym-microservices".equals(functionId)) {
            return new Deployment(List.of(
                    Service.GATEWAY, Service.MEMBER, Service.MEMBERSHIP, Service.SCHEDULING, Service.BILLING));
        }
        return new Deployment(List.of(Service.MONOLITH));
    }

    /** Where requests go in: the monolith, or the gateway. */
    Service entry() {
        return services.getFirst();
    }

    /**
     * Starts the services if they are not running, and waits for all of them to report healthy.
     *
     * @return false if they are still starting when the wait runs out; they keep starting in the background
     * @throws IOException if a service could not be downloaded or started; the next call tries again
     */
    boolean awaitReady(Duration wait) throws IOException, InterruptedException {
        CompletableFuture<Void> starting = start();
        try {
            starting.get(wait.toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (TimeoutException stillStarting) {
            return false;
        } catch (ExecutionException failed) {
            throw new IOException("Could not start the services: " + failed.getCause().getMessage(), failed.getCause());
        }
    }

    private synchronized CompletableFuture<Void> start() {
        if (ready == null || ready.isCompletedExceptionally()) {
            ready = CompletableFuture.allOf(services.stream()
                    .map(service -> CompletableFuture.runAsync(() -> run(service)))
                    .toArray(CompletableFuture[]::new));
        }
        return ready;
    }

    private void run(Service service) {
        try {
            Path folder = Files.createDirectories(HOME.resolve(service.name()));
            Process process = launch(service, download(service, folder), folder);
            awaitHealthy(service, process);
        } catch (IOException failed) {
            throw new IllegalStateException(service.name() + ": " + failed.getMessage(), failed);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(service.name() + " was interrupted while starting", interrupted);
        }
    }

    private Path download(Service service, Path folder) throws IOException, InterruptedException {
        Path jar = folder.resolve(service.jar());
        if (Files.exists(jar)) {
            return jar;
        }
        Path partial = folder.resolve(service.jar() + ".part");
        HttpRequest request = HttpRequest.newBuilder(URI.create(RELEASE + service.jar())).build();
        HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(partial));
        if (response.statusCode() != 200) {
            throw new IOException("downloading " + service.jar() + " answered " + response.statusCode());
        }
        String sha256 = sha256(partial);
        if (!sha256.equals(service.sha256())) {
            Files.delete(partial);
            throw new IOException(service.jar() + " has SHA-256 " + sha256 + ", not the release's");
        }
        return Files.move(partial, jar, StandardCopyOption.ATOMIC_MOVE);
    }

    private static String sha256(Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1 << 16];
            for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private Process launch(Service service, Path jar, Path folder) throws IOException {
        String java = ProcessHandle.current().info().command().orElse("java");
        ProcessBuilder builder = new ProcessBuilder(java, "-jar", jar.toString()).directory(folder.toFile()).inheritIO();
        Map<String, String> environment = builder.environment();
        environment.put("JAVA_TOOL_OPTIONS", JVM);
        environment.put("PORT", String.valueOf(service.port()));
        environment.put("GYM_PERSISTENCE_DIRECTORY", folder.resolve("data").toString());
        // The same *_URI variables as compose.yaml, pointing at the other JVMs in this container
        environment.put("MEMBER_URI", Service.MEMBER.address());
        environment.put("MEMBERSHIP_URI", Service.MEMBERSHIP.address());
        environment.put("ATTENDANCE_URI", Service.SCHEDULING.address());
        environment.put("SCHEDULING_URI", Service.SCHEDULING.address());
        environment.put("BILLING_URI", Service.BILLING.address());
        return builder.start();
    }

    private void awaitHealthy(Service service, Process process) throws IOException, InterruptedException {
        HttpRequest health = HttpRequest.newBuilder(URI.create(service.address() + "/actuator/health"))
                .timeout(Duration.ofSeconds(2))
                .build();
        long deadline = System.nanoTime() + STARTUP.toNanos();
        while (System.nanoTime() < deadline) {
            if (!process.isAlive()) {
                throw new IOException("stopped while starting, with exit code " + process.exitValue());
            }
            try {
                if (client.send(health, HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
                    return;
                }
            } catch (IOException notListeningYet) {
                // Spring Boot has not opened the port yet
            }
            Thread.sleep(250);
        }
        process.destroy();
        throw new IOException("was not healthy after " + STARTUP.toSeconds() + " s");
    }
}
