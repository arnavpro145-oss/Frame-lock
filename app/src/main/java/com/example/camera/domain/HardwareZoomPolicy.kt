package com.example.camera.domain

import com.example.camera.model.HardwareCapabilities
import com.example.camera.model.LensCapabilityChoice
import com.example.camera.model.ZoomPolicyDecision

object HardwareZoomPolicy {

    fun evaluate(
        lensChoice: LensCapabilityChoice,
        hardware: HardwareCapabilities
    ): ZoomPolicyDecision {
        // Front selfie camera stays wide/standard without digital telephoto crop.
        if (hardware.isFrontCamera) {
            val minFront = if (hardware.minZoomRatio < 0.85f) 0.8f else 1.0f
            return ZoomPolicyDecision(
                allowedPresets = listOfNotNull(
                    if (minFront < 0.95f) 0.8f else null,
                    1.0f
                ),
                minSafeZoomRatio = minFront,
                maxSafeZoomRatio = 1.0f,
                isZoomLocked = minFront >= 0.95f
            )
        }

        if (!lensChoice.hasZoomLenses) {
            // Standard single-lens camera: lock to 1x so photos stay sharp without digital crop.
            return ZoomPolicyDecision(
                allowedPresets = listOf(1.0f),
                minSafeZoomRatio = 1.0f,
                maxSafeZoomRatio = 1.0f,
                isZoomLocked = true
            )
        }

        val hwMin = hardware.minZoomRatio.coerceAtMost(1.0f)
        val hwMax = hardware.maxZoomRatio.coerceAtLeast(1.0f)

        val presets = buildList {
            if (hwMin <= 0.65f) add(0.6f)
            add(1.0f)
            if (hwMax >= 2.0f) add(2.0f)
            if (hwMax >= 3.0f) add(3.0f)
            if (hwMax >= 5.0f) add(5.0f)
        }
        val minSafe = if (hwMin <= 0.65f) hwMin.coerceAtLeast(0.5f) else 1.0f
        val maxSafe = minOf(5.0f, hwMax)

        return ZoomPolicyDecision(
            allowedPresets = presets,
            minSafeZoomRatio = minSafe,
            maxSafeZoomRatio = maxSafe,
            isZoomLocked = presets.size <= 1
        )
    }

    fun clampZoom(requestedZoom: Float, policy: ZoomPolicyDecision): Float {
        return requestedZoom.coerceIn(policy.minSafeZoomRatio, policy.maxSafeZoomRatio)
    }
}
