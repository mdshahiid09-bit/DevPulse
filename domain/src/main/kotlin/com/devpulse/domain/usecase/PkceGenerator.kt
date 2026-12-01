package com.devpulse.domain.usecase

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class PkceChallenge(
    val codeVerifier: String,
    val codeChallenge: String,
    val state: String
)

object PkceGenerator {
    fun generate(): PkceChallenge {
        val random = SecureRandom()
        val verifierBytes = ByteArray(48).also { random.nextBytes(it) }
        val stateBytes = ByteArray(24).also { random.nextBytes(it) }
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val codeVerifier = encoder.encodeToString(verifierBytes)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = encoder.encodeToString(digest)
        val state = encoder.encodeToString(stateBytes)
        return PkceChallenge(
            codeVerifier = codeVerifier,
            codeChallenge = codeChallenge,
            state = state
        )
    }
}
