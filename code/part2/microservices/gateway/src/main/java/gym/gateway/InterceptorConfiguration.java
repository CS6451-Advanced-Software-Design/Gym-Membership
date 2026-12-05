package gym.gateway;

import gym.gateway.adapter.logging.LoggingInterceptor;
import gym.gateway.interceptor.RequestDispatcher;
import gym.gateway.interceptor.RequestInterception;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The application side of the Interceptor pattern (POSA2 step 7), as in the monolith: creates the concrete
 * interceptors and registers them with the dispatcher. A new out-of-band service is one more line here.
 */
@Configuration
public class InterceptorConfiguration {

    @Bean
    public RequestDispatcher requestDispatcher() {
        RequestDispatcher dispatcher = new RequestDispatcher();
        dispatcher.register(new LoggingInterceptor(), 0);
        return dispatcher;
    }

    @Bean
    public RequestInterception requestInterception(RequestDispatcher dispatcher) {
        return new RequestInterception(dispatcher);
    }
}
