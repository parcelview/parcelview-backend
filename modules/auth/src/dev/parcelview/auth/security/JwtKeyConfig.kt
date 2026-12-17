package dev.parcelview.auth.security

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import dev.parcelview.auth.AuthProperties
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.*
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateCrtKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.InvalidKeySpecException
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAPublicKeySpec
import java.util.*

/**
 * Builds the key pair used to sign (private key) and verify (public key) our access tokens.
 *
 * RS256 is used because an RSA private key file already contains the public key's numbers, so a
 * single secret is enough, and it's the algorithm every OIDC provider/client supports.
 */
@Configuration
class JwtKeyConfig(
    private val properties: AuthProperties,
    private val environment: Environment,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    fun signingKey(): RSAKey {
        val [public, private] = if (properties.signingKey.isBlank()) {
            if (environment.matchesProfiles("prod")) {
                throw SigningKeyException("auth.signing-key (AUTH_JWT_SIGNING_KEY) must be set in prod")
            }
            log.warn("No AUTH_JWT_SIGNING_KEY set: using an ephemeral key. Tokens will not survive a restart.")
            generateKeyPair()
        } else {
            parsePrivateKey(properties.signingKey)
        }
        return RSAKey.Builder(public)
            .privateKey(private)
            .keyIDFromThumbprint()
            .build()
    }

    @Bean
    fun jwtEncoder(signingKey: RSAKey): JwtEncoder = NimbusJwtEncoder(ImmutableJWKSet(JWKSet(signingKey)))

    @Bean
    fun jwtDecoder(signingKey: RSAKey): JwtDecoder =
        NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey())
            .signatureAlgorithm(SignatureAlgorithm.RS256)
            .build()
            .apply {
                setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer))
            }

    private fun generateKeyPair(): Pair<RSAPublicKey, RSAPrivateCrtKey> {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair()
        return pair.public as RSAPublicKey to pair.private as RSAPrivateCrtKey
    }

    companion object {
        internal fun parsePrivateKey(encoded: String): Pair<RSAPublicKey, RSAPrivateCrtKey> {
            val base64 = encoded
                .replace(Regex("-----(BEGIN|END) PRIVATE KEY-----"), "")
                .replace(Regex("\\s"), "")
            val keyFactory = KeyFactory.getInstance("RSA")
            try {
                val bytes = Base64.getDecoder().decode(base64)
                val private = keyFactory.generatePrivate(PKCS8EncodedKeySpec(bytes)) as RSAPrivateCrtKey
                val public = keyFactory.generatePublic(RSAPublicKeySpec(private.modulus, private.publicExponent))
                    as RSAPublicKey
                return public to private
            } catch (e: IllegalArgumentException) {
                throw SigningKeyException("auth.signing-key is not valid base64", e)
            } catch (e: InvalidKeySpecException) {
                throw SigningKeyException("auth.signing-key must be an RSA private key in PKCS#8 format", e)
            } catch (e: ClassCastException) {
                throw SigningKeyException("auth.signing-key must be an RSA private key in PKCS#8 format", e)
            }
        }
    }
}
