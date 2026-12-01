package com.example

import com.example.camera.domain.CompositionEvaluator
import com.example.camera.domain.HardwareZoomPolicy
import com.example.camera.model.CueKind
import com.example.camera.model.HardwareCapabilities
import com.example.camera.model.LensCapabilityChoice
import com.example.camera.model.PoseTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraPolicyAndEvaluatorTest {

    @Test
    fun standardSingleLensLocksZoomAtOneXEvenWithHighDigitalMax() {
        val hardware = HardwareCapabilities(
            minZoomRatio = 1.0f,
            maxZoomRatio = 8.0f,
            supportsAutoFocus = true,
            hasFlashUnit = true,
            isFrontCamera = false
        )
        val policy = HardwareZoomPolicy.evaluate(LensCapabilityChoice.STANDARD_SINGLE, hardware)

        assertEquals(listOf(1.0f), policy.allowedPresets)
        assertEquals(1.0f, policy.maxSafeZoomRatio, 0.001f)
        assertTrue(policy.isZoomLocked)
        assertEquals(1.0f, HardwareZoomPolicy.clampZoom(3.5f, policy), 0.001f)
    }

    @Test
    fun opticalZoomChoiceUnlocksRealHardwarePresets() {
        val hardware = HardwareCapabilities(
            minZoomRatio = 0.6f,
            maxZoomRatio = 3.2f,
            supportsAutoFocus = true,
            hasFlashUnit = true,
            isFrontCamera = false
        )
        val policy = HardwareZoomPolicy.evaluate(LensCapabilityChoice.OPTICAL_ZOOM, hardware)

        assertEquals(listOf(0.6f, 1.0f, 2.0f, 3.0f), policy.allowedPresets)
        assertEquals(0.6f, policy.minSafeZoomRatio, 0.001f)
        assertEquals(3.2f, policy.maxSafeZoomRatio, 0.001f)
        assertFalse(policy.isZoomLocked)
    }

    @Test
    fun frontCameraCapsMaxZoomAtOneX() {
        val hardware = HardwareCapabilities(
            minZoomRatio = 0.8f,
            maxZoomRatio = 4.0f,
            supportsAutoFocus = false,
            hasFlashUnit = false,
            isFrontCamera = true
        )
        val policy = HardwareZoomPolicy.evaluate(LensCapabilityChoice.OPTICAL_ZOOM, hardware)

        assertEquals(listOf(0.8f, 1.0f), policy.allowedPresets)
        assertEquals(1.0f, policy.maxSafeZoomRatio, 0.001f)
    }

    @Test
    fun tiltedPhoneShiftsDotAndRequestsLeveling() {
        val policy = HardwareZoomPolicy.evaluate(
            LensCapabilityChoice.STANDARD_SINGLE,
            HardwareCapabilities()
        )
        val result = CompositionEvaluator.evaluate(
            pose = null,
            faces = emptyList(),
            viewWidth = 1080,
            viewHeight = 1920,
            selectedPoseTemplate = PoseTemplate.AUTO_SCENE,
            lensChoice = LensCapabilityChoice.STANDARD_SINGLE,
            zoomPolicy = policy,
            activeZoomRatio = 1.0f,
            horizonRollDegrees = 7.0f,
            isFrontCamera = false
        )

        assertFalse(result.isCompositionLocked)
        assertEquals(CueKind.LEVEL_PHONE, result.cueKind)
        assertTrue(result.dotRing.dotOffsetX > 0.3f)
        assertEquals(PoseTemplate.OFF, result.activePoseTemplate)
    }

    @Test
    fun levelPhoneLocksDotIntoRingWhenSceneIsEmpty() {
        val policy = HardwareZoomPolicy.evaluate(
            LensCapabilityChoice.STANDARD_SINGLE,
            HardwareCapabilities()
        )
        val result = CompositionEvaluator.evaluate(
            pose = null,
            faces = emptyList(),
            viewWidth = 1080,
            viewHeight = 1920,
            selectedPoseTemplate = PoseTemplate.AUTO_SCENE,
            lensChoice = LensCapabilityChoice.STANDARD_SINGLE,
            zoomPolicy = policy,
            activeZoomRatio = 1.0f,
            horizonRollDegrees = 0.5f,
            isFrontCamera = false
        )

        assertTrue(result.isCompositionLocked)
        assertTrue(result.dotRing.isAlignedLock)
        assertEquals(CueKind.COMPOSITION_LOCKED, result.cueKind)
        assertEquals(1.0f, result.dotRing.alignmentProgress, 0.001f)
    }
}
