package dev.parcelview.auth

import java.time.Duration
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Settings under `auth.*` in application.yaml.
 *
 * @property issuer value of the JWT `iss` claim. Tokens whose `iss` differs are rejected, which is
 *   what will later let us trust several issuers (ours + a self-hoster's OIDC provider) side by side.
 * @property signingKey RSA private key (PKCS#8) as PEM or single-line base64 DER. Blank = dev-only
 *   ephemeral key; startup fails under the `prod` profile.
 */
@ConfigurationProperties("auth")
data class AuthProperties(
    val issuer: String,
    val signingKey: String = "",
    val accessTokenTtl: Duration = Duration.ofMinutes(15),
    val refreshTokenTtl: Duration = Duration.ofDays(30),
)
