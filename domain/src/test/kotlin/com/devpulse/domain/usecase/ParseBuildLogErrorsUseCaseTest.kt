package com.devpulse.domain.usecase

import com.devpulse.domain.model.BuildLogSeverity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseBuildLogErrorsUseCaseTest {

    private val useCase = ParseBuildLogErrorsUseCase()

    @Test
    fun `parses gradle and kotlin compiler errors with file and line`() {
        val log = """
            2026-12-01T07:00:01.123Z > Task :app:compileDebugKotlin
            2026-12-01T07:00:02.100Z w: file:///home/runner/work/DevPulse/DevPulse/app/src/main/kotlin/Main.kt:12:5 Variable 'x' is never used
            2026-12-01T07:00:03.400Z e: file:///home/runner/work/DevPulse/DevPulse/app/src/main/kotlin/HomeScreen.kt:48:15 Unresolved reference 'BadgeChip'
            2026-12-01T07:00:03.450Z ##[error]Process completed with exit code 1.
        """.trimIndent()

        val result = useCase(log)

        assertEquals(2, result.errorCount)
        assertEquals(1, result.warningCount)
        assertEquals(2, result.firstErrorLineIndex)
        assertEquals(BuildLogSeverity.ERROR, result.errors[0].severity)
        assertNotNull(result.errors[0].filePath)
        assertEquals(48, result.errors[0].fileLine)
        assertTrue(result.errors[0].filePath!!.endsWith("HomeScreen.kt"))
        assertEquals(BuildLogSeverity.STEP_FAIL, result.errors[1].severity)
    }
}
