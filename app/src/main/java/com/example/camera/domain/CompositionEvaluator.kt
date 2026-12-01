package com.example.camera.domain

import com.example.camera.model.CompositionAnalysis
import com.example.camera.model.CueKind
import com.example.camera.model.DotRingGuidance
import com.example.camera.model.LensCapabilityChoice
import com.example.camera.model.NormalizedPoint
import com.example.camera.model.PoseTemplate
import com.example.camera.model.ZoomPolicyDecision
import com.example.camera.model.ZoomRecommendation
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.hypot

object CompositionEvaluator {

    private val thirdsPoints = listOf(
        NormalizedPoint(1f / 3f, 1f / 3f),
        NormalizedPoint(2f / 3f, 1f / 3f),
        NormalizedPoint(1f / 3f, 2f / 3f),
        NormalizedPoint(2f / 3f, 2f / 3f)
    )

    fun evaluate(
        pose: Pose?,
        faces: List<Face>,
        viewWidth: Int,
        viewHeight: Int,
        selectedPoseTemplate: PoseTemplate,
        lensChoice: LensCapabilityChoice,
        zoomPolicy: ZoomPolicyDecision,
        activeZoomRatio: Float,
        horizonRollDegrees: Float,
        isFrontCamera: Boolean
    ): CompositionAnalysis {
        if (viewWidth <= 0 || viewHeight <= 0) {
            return CompositionAnalysis()
        }

        val w = viewWidth.toFloat()
        val h = viewHeight.toFloat()

        val primaryFace = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        val faceBoxHeightNorm = primaryFace?.let { it.boundingBox.height().toFloat() / h } ?: 0f
        val faceTopNorm = primaryFace?.let { it.boundingBox.top.toFloat() / h }

        val visibleLandmarks = pose?.allPoseLandmarks
            ?.filter { it.inFrameLikelihood >= 0.45f }
            .orEmpty()

        val nose = pose?.getPoseLandmark(PoseLandmark.NOSE)?.takeIf { it.inFrameLikelihood >= 0.45f }
        val leftShoulder = pose?.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)?.takeIf { it.inFrameLikelihood >= 0.45f }
        val rightShoulder = pose?.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)?.takeIf { it.inFrameLikelihood >= 0.45f }
        val leftHip = pose?.getPoseLandmark(PoseLandmark.LEFT_HIP)?.takeIf { it.inFrameLikelihood >= 0.45f }
        val leftKnee = pose?.getPoseLandmark(PoseLandmark.LEFT_KNEE)?.takeIf { it.inFrameLikelihood >= 0.45f }
        val leftAnkle = pose?.getPoseLandmark(PoseLandmark.LEFT_ANKLE)?.takeIf { it.inFrameLikelihood >= 0.45f }

        val subjectCenter: NormalizedPoint? = when {
            primaryFace != null -> NormalizedPoint(
                x = (primaryFace.boundingBox.centerX().toFloat() / w).coerceIn(0f, 1f),
                y = (primaryFace.boundingBox.centerY().toFloat() / h).coerceIn(0f, 1f)
            )
            leftShoulder != null && rightShoulder != null -> NormalizedPoint(
                x = (((leftShoulder.position.x + rightShoulder.position.x) * 0.5f) / w).coerceIn(0f, 1f),
                y = (((leftShoulder.position.y + rightShoulder.position.y) * 0.5f) / h).coerceIn(0f, 1f)
            )
            nose != null -> NormalizedPoint(
                x = (nose.position.x / w).coerceIn(0f, 1f),
                y = (nose.position.y / h).coerceIn(0f, 1f)
            )
            else -> null
        }

        val hasSubject = subjectCenter != null

        // Resolve scene-matched ghost pose silhouette
        val activePoseTemplate = resolvePoseTemplate(
            selected = selectedPoseTemplate,
            hasSubject = hasSubject,
            faceBoxHeightNorm = faceBoxHeightNorm,
            isSeatedHint = isSeatedPosture(leftHip, leftKnee, leftAnkle),
            isFrontCamera = isFrontCamera
        )

        // Compute horizon contribution (-1..1) and subject framing offset (-1..1) for dot-and-ring
        val rollNormalized = (horizonRollDegrees / 14f).coerceIn(-1f, 1f)
        val isHorizonLevel = abs(horizonRollDegrees) <= 3.0f

        if (!hasSubject) {
            val dotX = rollNormalized
            val dotY = 0f
            val dist = hypot(dotX, dotY)
            val progress = (1f - dist).coerceIn(0f, 1f)
            val locked = isHorizonLevel && progress >= 0.85f

            return CompositionAnalysis(
                isSubjectDetected = false,
                activePoseTemplate = if (selectedPoseTemplate == PoseTemplate.AUTO_SCENE) {
                    PoseTemplate.OFF
                } else {
                    selectedPoseTemplate
                },
                dotRing = DotRingGuidance(
                    dotOffsetX = dotX,
                    dotOffsetY = dotY,
                    alignmentProgress = if (locked) 1f else progress,
                    isAlignedLock = locked
                ),
                isCompositionLocked = locked,
                cueKind = if (locked) CueKind.COMPOSITION_LOCKED else if (!isHorizonLevel) CueKind.LEVEL_PHONE else CueKind.ALIGN_DOT,
                zoomRecommendation = ZoomRecommendation.NONE,
                recommendedZoomRatio = null,
                subjectCenter = null
            )
        }

        val anchor = subjectCenter!!
        // Pick sweet spot: center-upper for portraits/selfies, nearest thirds point otherwise
        val idealTarget = if (faceBoxHeightNorm > 0.16f || isFrontCamera) {
            NormalizedPoint(0.5f, 0.34f)
        } else {
            thirdsPoints.minByOrNull { hypot(it.x - anchor.x, it.y - anchor.y) } ?: thirdsPoints.first()
        }

        // Offset of subject relative to sweet spot (guides phone movement to match dot to ring)
        val dx = (anchor.x - idealTarget.x) / 0.28f
        val dy = (anchor.y - idealTarget.y) / 0.28f

        // Blend horizontal framing offset gently with roll tilt so the dot feels responsive and natural
        val dotX = (dx * 0.78f + rollNormalized * 0.32f).coerceIn(-1f, 1f)
        val dotY = dy.coerceIn(-1f, 1f)
        val dotDist = hypot(dotX, dotY).coerceIn(0f, 1.2f)
        val progress = (1f - (dotDist / 0.95f)).coerceIn(0f, 1f)

        val (zoomRec, recZoomRatio) = evaluateZoomGuidance(
            faceHeightRatio = faceBoxHeightNorm,
            landmarkCount = visibleLandmarks.size,
            lensChoice = lensChoice,
            zoomPolicy = zoomPolicy,
            activeZoomRatio = activeZoomRatio
        )

        val headroomClipped = faceTopNorm != null && faceTopNorm < 0.05f
        val isAligned = isHorizonLevel && !headroomClipped && dotDist <= 0.22f

        val cueKind = when {
            !isHorizonLevel && abs(horizonRollDegrees) > 5.5f -> CueKind.LEVEL_PHONE
            headroomClipped -> CueKind.RAISE_CAMERA
            zoomRec == ZoomRecommendation.STEP_CLOSER -> CueKind.STEP_CLOSER
            zoomRec == ZoomRecommendation.STEP_BACK -> CueKind.STEP_BACK
            isAligned -> CueKind.COMPOSITION_LOCKED
            abs(dx) >= abs(dy) && dx > 0.26f -> CueKind.MOVE_RIGHT
            abs(dx) >= abs(dy) && dx < -0.26f -> CueKind.MOVE_LEFT
            dy < -0.26f -> CueKind.RAISE_CAMERA
            dy > 0.26f -> CueKind.LOWER_CAMERA
            else -> CueKind.ALIGN_DOT
        }

        val locked = isAligned && zoomRec != ZoomRecommendation.STEP_CLOSER && zoomRec != ZoomRecommendation.STEP_BACK

        return CompositionAnalysis(
            isSubjectDetected = true,
            activePoseTemplate = activePoseTemplate,
            dotRing = DotRingGuidance(
                dotOffsetX = dotX,
                dotOffsetY = dotY,
                alignmentProgress = if (locked) 1f else progress,
                isAlignedLock = locked
            ),
            isCompositionLocked = locked,
            cueKind = cueKind,
            zoomRecommendation = zoomRec,
            recommendedZoomRatio = recZoomRatio,
            subjectCenter = anchor
        )
    }

    private fun resolvePoseTemplate(
        selected: PoseTemplate,
        hasSubject: Boolean,
        faceBoxHeightNorm: Float,
        isSeatedHint: Boolean,
        isFrontCamera: Boolean
    ): PoseTemplate {
        if (selected != PoseTemplate.AUTO_SCENE) return selected
        if (!hasSubject) return PoseTemplate.OFF
        return when {
            isFrontCamera -> PoseTemplate.OPEN_ARM_JOY
            faceBoxHeightNorm >= 0.22f -> PoseTemplate.PORTRAIT_WAIST_UP
            isSeatedHint -> PoseTemplate.SEATED_RELAXED
            else -> PoseTemplate.CASUAL_STANDING
        }
    }

    private fun isSeatedPosture(
        hip: PoseLandmark?,
        knee: PoseLandmark?,
        ankle: PoseLandmark?
    ): Boolean {
        if (hip == null || knee == null) return false
        val thighVerticalSpan = abs(knee.position.y - hip.position.y)
        val shinVerticalSpan = if (ankle != null) abs(ankle.position.y - knee.position.y) else thighVerticalSpan
        return thighVerticalSpan < shinVerticalSpan * 0.65f
    }

    private fun evaluateZoomGuidance(
        faceHeightRatio: Float,
        landmarkCount: Int,
        lensChoice: LensCapabilityChoice,
        zoomPolicy: ZoomPolicyDecision,
        activeZoomRatio: Float
    ): Pair<ZoomRecommendation, Float?> {
        if (faceHeightRatio <= 0f) return ZoomRecommendation.NONE to null

        // Too small / distant
        if (faceHeightRatio < 0.11f && landmarkCount < 14) {
            val higherPreset = zoomPolicy.allowedPresets.firstOrNull { it > activeZoomRatio + 0.35f }
            return if (lensChoice.hasZoomLenses && higherPreset != null && !zoomPolicy.isZoomLocked) {
                ZoomRecommendation.OPTICAL_ZOOM_IN to higherPreset
            } else {
                ZoomRecommendation.STEP_CLOSER to null
            }
        }

        // Too close / cramped
        if (faceHeightRatio > 0.45f) {
            val widerPreset = zoomPolicy.allowedPresets.lastOrNull { it < activeZoomRatio - 0.25f }
            return if (widerPreset != null) {
                ZoomRecommendation.OPTICAL_ZOOM_OUT to widerPreset
            } else {
                ZoomRecommendation.STEP_BACK to null
            }
        }

        return ZoomRecommendation.NONE to null
    }
}
