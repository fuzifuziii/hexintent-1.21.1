package com.bluup.manifestation.server.splinter

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertFalse

class ManifestationSplinterFrameContextTest {
    @Test
    fun requireCurrentFailsOutsideContext() {
        assertThrows(IllegalStateException::class.java) {
            ManifestationSplinterFrameContext.requireCurrent()
        }
    }

    @Test
    fun contextDoesNotCarryExternalizedInnerStepsPerEvaluate() {
        val hasProperty = ManifestationSplinterFrameContext.Context::class.java.declaredFields
            .any { it.name == "externalizedForEachInnerStepsPerEvaluate" }

        assertFalse(hasProperty)
    }
}
