package gym.gateway.adapter.logging;

/**
 * Where a request is, as logged in the {@code outcome} field. The same values the monolith logs.
 */
enum Outcome {
    CALLED("called"),
    DONE("done"),
    FAILED("failed");

    private final String value;

    Outcome(String value) {
        this.value = value;
    }

    String value() {
        return value;
    }
}
