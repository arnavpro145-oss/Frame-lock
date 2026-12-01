package com.example.camera.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.camera.model.CompositionAnalysis
import com.example.camera.model.FocusTapRing
import com.example.camera.model.PoseTemplate
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.HudOverlayScrim
import com.example.ui.theme.IvoryText
import com.example.ui.theme.WarmAmberGold
import kotlin.math.roundToInt

@Composable
fun CompositionOverlayCanvas(
    analysis: CompositionAnalysis,
    focusTapRing: FocusTapRing?,
    modifier: Modifier = Modifier
) {
    val dotX by animateFloatAsState(
        targetValue = analysis.dotRing.dotOffsetX,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dotX"
    )
    val dotY by animateFloatAsState(
        targetValue = analysis.dotRing.dotOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dotY"
    )
    val ringProgress by animateFloatAsState(
        targetValue = analysis.dotRing.alignmentProgress,
        animationSpec = tween(durationMillis = 150),
        label = "ringProgress"
    )
    val targetRingColor by animateColorAsState(
        targetValue = if (analysis.isCompositionLocked) EmeraldLock else IvoryText.copy(alpha = 0.85f),
        animationSpec = tween(durationMillis = 180),
        label = "ringColor"
    )
    val poseColor by animateColorAsState(
        targetValue = if (analysis.isCompositionLocked) {
            EmeraldLock.copy(alpha = 0.80f)
        } else {
            IvoryText.copy(alpha = 0.72f)
        },
        animationSpec = tween(durationMillis = 200),
        label = "poseColor"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Ghost pose silhouette outline (when active)
            if (analysis.activePoseTemplate != PoseTemplate.OFF) {
                drawGhostPoseSilhouette(
                    template = analysis.activePoseTemplate,
                    color = poseColor
                )
            }

            // 2. Center Dot-and-Ring Spatial Target
            drawDotAndRingTarget(
                centerX = size.width * 0.5f,
                centerY = size.height * 0.48f,
                dotOffsetX = dotX,
                dotOffsetY = dotY,
                progress = ringProgress,
                isLocked = analysis.isCompositionLocked,
                ringColor = targetRingColor
            )

            // 3. Tap-to-focus ring
            focusTapRing?.let { ring ->
                val ageMs = (System.currentTimeMillis() - ring.timestampMillis).coerceAtLeast(0L)
                if (ageMs < 1100L) {
                    val alpha = (1f - (ageMs / 1100f)).coerceIn(0f, 1f)
                    drawCircle(
                        color = WarmAmberGold.copy(alpha = alpha),
                        radius = 26.dp.toPx(),
                        center = Offset(ring.x, ring.y),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = WarmAmberGold.copy(alpha = alpha * 0.55f),
                        radius = 4.dp.toPx(),
                        center = Offset(ring.x, ring.y)
                    )
                }
            }
        }

        // 4. Short, friendly limb callout pills next to the ghost silhouette
        AnimatedVisibility(
            visible = analysis.activePoseTemplate != PoseTemplate.OFF && !analysis.isCompositionLocked,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            PoseCalloutOverlays(
                template = analysis.activePoseTemplate,
                widthPx = widthPx,
                heightPx = heightPx
            )
        }
    }
}

@Composable
private fun PoseCalloutOverlays(
    template: PoseTemplate,
    widthPx: Float,
    heightPx: Float
) {
    val callouts = when (template) {
        PoseTemplate.CASUAL_STANDING -> listOf(
            Triple(stringResource(R.string.callout_stand_1), 0.14f, 0.34f),
            Triple(stringResource(R.string.callout_stand_2), 0.58f, 0.58f)
        )
        PoseTemplate.OPEN_ARM_JOY -> listOf(
            Triple(stringResource(R.string.callout_open_1), 0.60f, 0.27f),
            Triple(stringResource(R.string.callout_open_2), 0.14f, 0.24f)
        )
        PoseTemplate.SEATED_RELAXED -> listOf(
            Triple(stringResource(R.string.callout_seated_1), 0.12f, 0.42f),
            Triple(stringResource(R.string.callout_seated_2), 0.54f, 0.63f)
        )
        PoseTemplate.PORTRAIT_WAIST_UP -> listOf(
            Triple(stringResource(R.string.callout_portrait_1), 0.60f, 0.29f),
            Triple(stringResource(R.string.callout_portrait_2), 0.14f, 0.38f)
        )
        PoseTemplate.AUTO_SCENE, PoseTemplate.OFF -> emptyList()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        callouts.forEach { (label, xNorm, yNorm) ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = HudOverlayScrim,
                modifier = Modifier.offset {
                    IntOffset(
                        x = (widthPx * xNorm).roundToInt(),
                        y = (heightPx * yNorm).roundToInt()
                    )
                }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = IvoryText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

private fun DrawScope.drawDotAndRingTarget(
    centerX: Float,
    centerY: Float,
    dotOffsetX: Float,
    dotOffsetY: Float,
    progress: Float,
    isLocked: Boolean,
    ringColor: Color
) {
    val ringRadius = 24.dp.toPx()
    val maxDrift = 78.dp.toPx()

    // Subtle outer guide ring
    drawCircle(
        color = ringColor.copy(alpha = 0.35f),
        radius = ringRadius,
        center = Offset(centerX, centerY),
        style = Stroke(width = 2.dp.toPx())
    )

    // Progress arc filling around the ring as dot approaches center
    if (progress > 0.05f) {
        drawArc(
            color = if (isLocked) EmeraldLock else WarmAmberGold,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(centerX - ringRadius, centerY - ringRadius),
            size = Size(ringRadius * 2f, ringRadius * 2f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Movable dot
    val dotX = centerX + dotOffsetX * maxDrift
    val dotY = centerY + dotOffsetY * maxDrift
    val dotRadius = if (isLocked) 10.dp.toPx() else 8.dp.toPx()

    drawCircle(
        color = if (isLocked) EmeraldLock else IvoryText,
        radius = dotRadius,
        center = Offset(dotX, dotY)
    )
    if (!isLocked) {
        drawCircle(
            color = WarmAmberGold.copy(alpha = 0.5f),
            radius = dotRadius + 4.dp.toPx(),
            center = Offset(dotX, dotY),
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

private fun DrawScope.drawGhostPoseSilhouette(
    template: PoseTemplate,
    color: Color
) {
    val w = size.width
    val h = size.height
    val strokeStyle = Stroke(
        width = 2.4.dp.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
    )

    when (template) {
        PoseTemplate.CASUAL_STANDING -> {
            // Head
            drawCircle(
                color = color,
                radius = w * 0.075f,
                center = Offset(w * 0.50f, h * 0.25f),
                style = strokeStyle
            )
            // Relaxed body & arms outline
            val path = Path().apply {
                moveTo(w * 0.37f, h * 0.38f)
                quadraticTo(w * 0.50f, h * 0.33f, w * 0.63f, h * 0.39f)
                quadraticTo(w * 0.67f, h * 0.49f, w * 0.61f, h * 0.58f)
                lineTo(w * 0.59f, h * 0.76f)
                moveTo(w * 0.37f, h * 0.38f)
                quadraticTo(w * 0.33f, h * 0.49f, w * 0.39f, h * 0.57f)
                lineTo(w * 0.42f, h * 0.76f)
            }
            drawPath(path = path, color = color, style = strokeStyle)
        }

        PoseTemplate.OPEN_ARM_JOY -> {
            drawCircle(
                color = color,
                radius = w * 0.08f,
                center = Offset(w * 0.48f, h * 0.26f),
                style = strokeStyle
            )
            val path = Path().apply {
                // Raised joyful arm on right + relaxed torso
                moveTo(w * 0.34f, h * 0.41f)
                quadraticTo(w * 0.48f, h * 0.35f, w * 0.62f, h * 0.39f)
                quadraticTo(w * 0.75f, h * 0.30f, w * 0.80f, h * 0.21f)
                moveTo(w * 0.60f, h * 0.44f)
                lineTo(w * 0.58f, h * 0.74f)
                moveTo(w * 0.34f, h * 0.41f)
                quadraticTo(w * 0.31f, h * 0.53f, w * 0.38f, h * 0.60f)
                lineTo(w * 0.40f, h * 0.74f)
            }
            drawPath(path = path, color = color, style = strokeStyle)
        }

        PoseTemplate.SEATED_RELAXED -> {
            drawCircle(
                color = color,
                radius = w * 0.075f,
                center = Offset(w * 0.48f, h * 0.29f),
                style = strokeStyle
            )
            val path = Path().apply {
                // Resting arm & seated hip/crossed leg curve
                moveTo(w * 0.26f, h * 0.43f)
                quadraticTo(w * 0.36f, h * 0.38f, w * 0.49f, h * 0.39f)
                quadraticTo(w * 0.60f, h * 0.40f, w * 0.63f, h * 0.52f)
                lineTo(w * 0.43f, h * 0.58f)
                quadraticTo(w * 0.62f, h * 0.61f, w * 0.55f, h * 0.75f)
                moveTo(w * 0.36f, h * 0.45f)
                lineTo(w * 0.38f, h * 0.60f)
                lineTo(w * 0.42f, h * 0.74f)
            }
            drawPath(path = path, color = color, style = strokeStyle)
        }

        PoseTemplate.PORTRAIT_WAIST_UP -> {
            drawCircle(
                color = color,
                radius = w * 0.11f,
                center = Offset(w * 0.50f, h * 0.30f),
                style = strokeStyle
            )
            val path = Path().apply {
                moveTo(w * 0.26f, h * 0.68f)
                quadraticTo(w * 0.29f, h * 0.46f, w * 0.50f, h * 0.44f)
                quadraticTo(w * 0.71f, h * 0.46f, w * 0.74f, h * 0.68f)
            }
            drawPath(path = path, color = color, style = strokeStyle)
        }

        PoseTemplate.AUTO_SCENE, PoseTemplate.OFF -> Unit
    }
}
