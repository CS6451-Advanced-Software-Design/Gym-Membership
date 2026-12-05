package gym.membership.adapter.http;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * One HTTP client for each service we call. Short timeouts mean a service that is down gives a quick 503.
 */
@Configuration
public class HttpClientConfiguration {

    @Bean
    public HttpMemberDirectory memberDirectory(ServiceProperties services) {
        return new HttpMemberDirectory(client(services, services.member().toString()));
    }

    @Bean
    public HttpBilling billing(ServiceProperties services) {
        return new HttpBilling(client(services, services.billing().toString()));
    }

    private static RestClient client(ServiceProperties services, String baseUrl) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(services.connectTimeout()).build();
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(services.readTimeout());
        return RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    }
}
