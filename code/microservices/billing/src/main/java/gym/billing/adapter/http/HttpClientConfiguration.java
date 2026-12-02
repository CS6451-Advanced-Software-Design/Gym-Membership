package gym.billing.adapter.http;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * One REST client per service Billing calls, each with short timeouts: a service that is down should fail
 * a request fast with 503, not hold it open.
 */
@Configuration
public class HttpClientConfiguration {

    @Bean
    public HttpMembershipDirectory membershipDirectory(ServiceProperties services) {
        return new HttpMembershipDirectory(client(services, services.membership().toString()));
    }

    @Bean
    public HttpMemberDirectory memberDirectory(ServiceProperties services) {
        return new HttpMemberDirectory(client(services, services.member().toString()));
    }

    private static RestClient client(ServiceProperties services, String baseUrl) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(services.connectTimeout()).build();
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(services.readTimeout());
        return RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    }
}
