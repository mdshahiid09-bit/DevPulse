package com.devpulse.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceGeneratorTest {

    @Test
    fun `generate produces valid RFC 7636 verifier, challenge, and state`() {
        val a = PkceGenerator.generate()
        val b = PkceGenerator.generate()

        assertTrue(a.codeVerifier.length >= 43)
        assertTrue(a.codeChallenge.length == 43)
        assertTrue(a.state.isNotBlank())
        assertEquals(-1, a.codeChallenge.indexOf('='))
        assertNotEquals(a.codeVerifier, b.codeVerifier)
        assertNotEquals(a.state, b.state)
    }
}
