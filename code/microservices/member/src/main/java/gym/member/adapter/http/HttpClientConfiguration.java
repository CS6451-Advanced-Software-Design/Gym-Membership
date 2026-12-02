package gym.member.adapter.http;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * One REST client per service Member calls, each with short timeouts: a service that is down should fail
 * a request fast with 503, not hold it open.
 */
@Configuration
public class HttpClientConfiguration {

    @Bean
    public HttpMembershipGate membershipGate(ServiceProperties services) {
        return new HttpMembershipGate(client(services, services.membership().toString()));
    }

    private static RestClient client(ServiceProperties services, String baseUrl) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(services.connectTimeout()).build();
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(services.readTimeout());
        return RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    }
}
