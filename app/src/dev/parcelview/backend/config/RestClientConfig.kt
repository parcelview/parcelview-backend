package dev.parcelview.backend.config

import java.net.http.HttpClient
import java.time.Duration
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient

@Configuration
class RestClientConfig {

    @Bean
    fun restClient(
        @Value("\${courier.http.connect-timeout:3s}") connectTimeout: Duration,
        @Value("\${courier.http.read-timeout:10s}") readTimeout: Duration,
    ): RestClient {
        val requestFactory = JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(connectTimeout).build()
        ).apply { setReadTimeout(readTimeout) }

        return RestClient.builder()
            .requestFactory(requestFactory)
            .defaultHeaders { headers ->
                headers["User-Agent"] = "ParcelView Backend"
                headers["Accept"] = "application/json"
            }
            .build()
    }
}
