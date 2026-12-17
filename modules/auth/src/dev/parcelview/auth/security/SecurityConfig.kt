package dev.parcelview.auth.security

import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.AccessDeniedHandler
import java.time.Instant

@Configuration
class SecurityConfig {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            csrf { disable() }
            sessionManagement { sessionCreationPolicy = SessionCreationPolicy.STATELESS }
            authorizeHttpRequests {
                PUBLIC_PATHS.forEach { authorize(it, permitAll) }
                authorize(anyRequest, authenticated)
            }
            oauth2ResourceServer {
                jwt { }
                authenticationEntryPoint = jsonEntryPoint
                accessDeniedHandler = jsonAccessDeniedHandler
            }
        }
        return http.build()
    }

    private val jsonEntryPoint = AuthenticationEntryPoint { request, response, ex ->
        BearerTokenAuthenticationEntryPoint().commence(request, response, ex)
        response.writeError("Authentication required")
    }

    private val jsonAccessDeniedHandler = AccessDeniedHandler { request, response, ex ->
        BearerTokenAccessDeniedHandler().handle(request, response, ex)
        response.writeError("Access denied")
    }

    private fun HttpServletResponse.writeError(message: String) {
        contentType = MediaType.APPLICATION_JSON_VALUE
        writer.write("""{"message":"$message","timestamp":"${Instant.now()}"}""")
    }

    companion object {
        val PUBLIC_PATHS = listOf(
            "/v1/status",
            "/v1/auth/**",
            "/actuator/health",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/error",
        )
    }
}
