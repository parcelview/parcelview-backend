package dev.parcelview.backend.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import java.net.http.HttpClient
import java.time.Duration

@Configuration
class RestClientConfig {

    @Bean
    fun restClient(
        @Value("\${courier.http.connect-timeout:3s}") connectTimeout: Duration,
        @Value("\${courier.http.read-timeout:10s}") readTimeout: Duration,
    ): RestClient = courierRestClientBuilder(connectTimeout, readTimeout).build()
}

/** The builder behind the `RestClient` bean, so tests exercise the same configuration. */
fun courierRestClientBuilder(
    connectTimeout: Duration = Duration.ofSeconds(3),
    readTimeout: Duration = Duration.ofSeconds(10),
): RestClient.Builder {
    val requestFactory = JdkClientHttpRequestFactory(
        HttpClient.newBuilder().connectTimeout(connectTimeout).build()
    ).apply { setReadTimeout(readTimeout) }

    return RestClient.builder()
        .requestFactory(requestFactory)
        .defaultHeaders { headers ->
            headers["User-Agent"] = "ParcelView Backend"
            headers["Accept"] = "application/json"
        }
}
