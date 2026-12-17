package dev.parcelview.auth.security

import com.nimbusds.jose.jwk.RSAKey
import dev.parcelview.auth.AuthProperties
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import java.util.*
import kotlin.time.Clock
import kotlin.time.toJavaInstant

@Service
class TokenService(
    private val encoder: JwtEncoder,
    private val signingKey: RSAKey,
    private val properties: AuthProperties,
    private val clock: Clock = Clock.System,
) {
    fun issueAccessToken(userId: UUID): IssuedAccessToken {
        val now = clock.now().toJavaInstant()
        val claims = JwtClaimsSet.builder()
            .issuer(properties.issuer)
            .subject(userId.toString())
            .issuedAt(now)
            .expiresAt(now.plus(properties.accessTokenTtl))
            .build()
        val header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKey.keyID).build()
        val jwt = encoder.encode(JwtEncoderParameters.from(header, claims))
        return IssuedAccessToken(jwt.tokenValue, properties.accessTokenTtl.seconds)
    }
}
