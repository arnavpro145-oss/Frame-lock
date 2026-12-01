package com.example.camera.model

import android.net.Uri
import androidx.camera.core.ImageCapture

enum class LensCapabilityChoice(val hasZoomLenses: Boolean) {
    STANDARD_SINGLE(hasZoomLenses = false),
    OPTICAL_ZOOM(hasZoomLenses = true)
}

enum class PoseTemplate {
    AUTO_SCENE,
    CASUAL_STANDING,
    OPEN_ARM_JOY,
    SEATED_RELAXED,
    PORTRAIT_WAIST_UP,
    OFF
}

enum class ZoomRecommendation {
    NONE,
    STEP_CLOSER,
    STEP_BACK,
    OPTICAL_ZOOM_IN,
    OPTICAL_ZOOM_OUT
}

enum class CueKind {
    ALIGN_DOT,
    LEVEL_PHONE,
    STEP_CLOSER,
    STEP_BACK,
    RAISE_CAMERA,
    LOWER_CAMERA,
    MOVE_LEFT,
    MOVE_RIGHT,
    COMPOSITION_LOCKED
}

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class DotRingGuidance(
    val dotOffsetX: Float = 0f,
    val dotOffsetY: Float = 0f,
    val alignmentProgress: Float = 0f,
    val isAlignedLock: Boolean = false
)

data class CompositionAnalysis(
    val isSubjectDetected: Boolean = false,
    val activePoseTemplate: PoseTemplate = PoseTemplate.OFF,
    val dotRing: DotRingGuidance = DotRingGuidance(),
    val isCompositionLocked: Boolean = false,
    val cueKind: CueKind = CueKind.ALIGN_DOT,
    val zoomRecommendation: ZoomRecommendation = ZoomRecommendation.NONE,
    val recommendedZoomRatio: Float? = null,
    val subjectCenter: NormalizedPoint? = null
)

data class HardwareCapabilities(
    val minZoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 1.0f,
    val supportsAutoFocus: Boolean = true,
    val hasFlashUnit: Boolean = false,
    val isFrontCamera: Boolean = false
)

data class ZoomPolicyDecision(
    val allowedPresets: List<Float>,
    val minSafeZoomRatio: Float,
    val maxSafeZoomRatio: Float,
    val isZoomLocked: Boolean
)

data class CapturedPhotoSummary(
    val uri: Uri,
    val displayName: String,
    val appliedZoomRatio: Float,
    val wasCompositionLocked: Boolean,
    val timestampMillis: Long
)

data class FocusTapRing(
    val x: Float,
    val y: Float,
    val timestampMillis: Long
)

data class CameraUiState(
    val lensChoice: LensCapabilityChoice = LensCapabilityChoice.STANDARD_SINGLE,
    val setupCompleted: Boolean = false,
    val showLensSheet: Boolean = false,
    val selectedPoseTemplate: PoseTemplate = PoseTemplate.AUTO_SCENE,
    val showPoseCarousel: Boolean = false,
    val flashMode: Int = ImageCapture.FLASH_MODE_OFF,
    val isFrontCamera: Boolean = false,
    val activeZoomRatio: Float = 1.0f,
    val hardwareCapabilities: HardwareCapabilities = HardwareCapabilities(),
    val zoomPolicy: ZoomPolicyDecision = ZoomPolicyDecision(
        allowedPresets = listOf(1.0f),
        minSafeZoomRatio = 1.0f,
        maxSafeZoomRatio = 1.0f,
        isZoomLocked = true
    ),
    val analysis: CompositionAnalysis = CompositionAnalysis(),
    val isCapturing: Boolean = false,
    val lastShutterFlashMillis: Long = 0L,
    val focusTapRing: FocusTapRing? = null,
    val lastCapturedPhoto: CapturedPhotoSummary? = null,
    val showPhotoPreviewSheet: Boolean = false,
    val statusMessage: String? = null
)
