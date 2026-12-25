package dev.parcelview.auth.security

import java.util.UUID
import org.springframework.security.oauth2.jwt.Jwt

fun Jwt.userId(): UUID = UUID.fromString(subject)
