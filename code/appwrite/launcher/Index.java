package io.openruntimes.java;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * The Appwrite Function behind both live addresses. It starts the release's jars inside its container (see
 * {@link Deployment}) and passes every request on to the monolith or the gateway unchanged, so the answers come
 * from the same code that ran on Railway.
 */
public class Index {

    /** How long a request that arrives while the services start waits for them, inside the function's 90 s timeout. */
    private static final Duration WAIT = Duration.ofSeconds(55);

    /** Headers that belong to one connection, which the HTTP client and the runtime set for themselves. */
    private static final Set<String> CONNECTION_HEADERS = Set.of(
            "connection", "content-length", "expect", "host", "keep-alive", "transfer-encoding", "upgrade");

    /** Where the gateway and the monolith serve their OpenAPI spec. */
    private static final Set<String> SPECS = Set.of("/openapi.yaml", "/v3/api-docs");

    private static final Deployment DEPLOYMENT = Deployment.of(System.getenv("APPWRITE_FUNCTION_ID"));
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(2))
            .build();

    public RuntimeOutput main(RuntimeContext context) throws Exception {
        RuntimeRequest request = context.getReq();
        if (!DEPLOYMENT.awaitReady(WAIT)) {
            return context.getRes().json(
                    new HashMap<>(Map.of(
                            "status", 503, "message", "The services are still starting. Try again in a few seconds.")),
                    503,
                    new HashMap<>(Map.of("retry-after", "5")));
        }

        String query = request.getQueryString();
        URI target = URI.create(DEPLOYMENT.entry().address() + request.getPath()
                + (query == null || query.isEmpty() ? "" : "?" + query));
        byte[] body = request.getBodyBinary();
        HttpRequest.Builder forward = HttpRequest.newBuilder(target)
                .timeout(Duration.ofSeconds(28))
                .method(request.getMethod(), body == null || body.length == 0
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofByteArray(body));
        request.getHeaders().forEach((name, value) -> {
            if (!CONNECTION_HEADERS.contains(name.toLowerCase())) {
                forward.header(name, value);
            }
        });
        // The apps build their redirects and the spec's server address from these, as they did behind Railway's proxy
        forward.setHeader("x-forwarded-host", request.getHost());
        forward.setHeader("x-forwarded-proto", "https");

        HttpResponse<byte[]> response = CLIENT.send(forward.build(), HttpResponse.BodyHandlers.ofByteArray());
        Map<String, String> headers = new HashMap<>();
        response.headers().map().forEach((name, values) -> {
            if (!CONNECTION_HEADERS.contains(name.toLowerCase())) {
                headers.put(name.toLowerCase(), String.join(", ", values));
            }
        });
        byte[] answer = SPECS.contains(request.getPath()) ? onAppwrite(response.body()) : response.body();
        return context.getRes().binary(answer, response.statusCode(), headers);
    }

    /**
     * The release's specs name Railway as the live server, and the gateway's also gives Railway's address. They name
     * Appwrite and this address instead, so the Swagger UI's "Try it out" sends its requests here.
     */
    private static byte[] onAppwrite(byte[] spec) {
        return new String(spec, StandardCharsets.UTF_8)
                .replace(".up.railway.app", ".appwrite.network")
                .replace(" on Railway", " on Appwrite")
                .getBytes(StandardCharsets.UTF_8);
    }
}
