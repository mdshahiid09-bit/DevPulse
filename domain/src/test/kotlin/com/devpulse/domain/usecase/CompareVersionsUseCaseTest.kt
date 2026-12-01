package com.devpulse.domain.usecase

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareVersionsUseCaseTest {
    private val useCase = CompareVersionsUseCase()

    @Test
    fun `compares semantic versions with optional v prefix`() {
        assertTrue(useCase.isNewer("v1.0.1", "1.0.0"))
        assertTrue(useCase.isNewer("1.2.0", "1.1.9"))
        assertFalse(useCase.isNewer("v1.0.0", "1.0.0"))
        assertFalse(useCase.isNewer("v1.0.0-debug", "1.0.0"))
        assertFalse(useCase.isNewer("v0.9.9", "1.0.0"))
    }
}
