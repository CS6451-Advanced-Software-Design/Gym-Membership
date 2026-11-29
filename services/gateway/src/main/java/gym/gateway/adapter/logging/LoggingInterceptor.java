package gym.gateway.adapter.logging;

import gym.gateway.interceptor.RequestContext;
import gym.gateway.interceptor.RequestInterceptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;

/**
 * Concrete interceptor (POSA2): logs every request through the gateway, which service it went to, its outcome
 * and how long it took, without a log statement in any route or service. Adapted from the monolith's
 * {@code gym.adapter.logging.LoggingInterceptor}, which logged use-case calls instead.
 *
 * <p>A 4xx or 5xx answer is logged as failed, as the monolith logged a use case that threw. Each line carries the
 * route, method, path, request id, outcome, status and duration as key-value pairs, which JSON logs turn into fields.
 */
public class LoggingInterceptor implements RequestInterceptor {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingInterceptor.class);

    @Override
    public void onBefore(RequestContext context) {
        describe(LOGGER.atInfo(), context, Outcome.CALLED)
                .log("call   {} {} -> {}", context.method(), context.path(), context.route());
    }

    @Override
    public void onAfter(RequestContext context) {
        int status = context.status().orElse(0);
        boolean failed = status >= 400;
        describe(failed ? LOGGER.atWarn() : LOGGER.atInfo(), context, failed ? Outcome.FAILED : Outcome.DONE)
                .addKeyValue("status", status)
                .addKeyValue("durationMs", context.elapsed().toMillis())
                .log("{} {} {} -> {} in {} ms: {}", failed ? "failed" : "done  ", context.method(), context.path(),
                        context.route(), context.elapsed().toMillis(), status);
    }

    @Override
    public void onFailure(RequestContext context) {
        String reason = context.failure().map(Throwable::getMessage).orElse("");
        describe(LOGGER.atError(), context, Outcome.FAILED)
                .addKeyValue("durationMs", context.elapsed().toMillis())
                .addKeyValue("reason", reason)
                .log("failed {} {} -> {} in {} ms: {} unreachable: {}", context.method(), context.path(),
                        context.route(), context.elapsed().toMillis(), context.route(), reason);
    }

    private static LoggingEventBuilder describe(LoggingEventBuilder event, RequestContext context, Outcome outcome) {
        return event
                .addKeyValue("route", context.route())
                .addKeyValue("method", context.method())
                .addKeyValue("path", context.path())
                .addKeyValue("requestId", context.requestId())
                .addKeyValue("outcome", outcome.value());
    }
}
