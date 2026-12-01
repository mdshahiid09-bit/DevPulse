package com.devpulse.domain.usecase

import com.devpulse.domain.model.DispatchInputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseWorkflowDispatchInputsUseCaseTest {

    private val useCase = ParseWorkflowDispatchInputsUseCase()

    @Test
    fun `parses workflow_dispatch inputs of all types`() {
        val yaml = """
            name: Release Build
            on:
              workflow_dispatch:
                inputs:
                  version_name:
                    description: 'Release version'
                    required: true
                    default: '1.0.1'
                    type: string
                  build_type:
                    description: 'Build variant'
                    type: choice
                    default: release
                    options:
                      - debug
                      - release
                  publish_release:
                    description: 'Publish to GitHub Releases'
                    type: boolean
                    default: true
            jobs:
              build:
                runs-on: ubuntu-latest
        """.trimIndent()

        val inputs = useCase(yaml)
        assertEquals(3, inputs.size)
        assertEquals("version_name", inputs[0].name)
        assertTrue(inputs[0].required)
        assertEquals("1.0.1", inputs[0].defaultValue)
        assertEquals(DispatchInputType.CHOICE, inputs[1].type)
        assertEquals(listOf("debug", "release"), inputs[1].options)
        assertEquals(DispatchInputType.BOOLEAN, inputs[2].type)
    }
}
