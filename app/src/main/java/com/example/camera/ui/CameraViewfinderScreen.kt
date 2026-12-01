package com.example.camera.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ZoomState
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.CameraCoachViewModel
import com.example.camera.model.CameraUiState
import com.example.camera.model.CueKind
import com.example.camera.model.HardwareCapabilities
import com.example.camera.model.PoseTemplate
import com.example.camera.model.ZoomRecommendation
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CoralCaution
import com.example.ui.theme.ElevatedCharcoal
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldLock
import com.example.ui.theme.HudOverlayScrim
import com.example.ui.theme.IvoryText
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.WarmAmberGold
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@Composable
fun CameraViewfinderScreen(
    state: CameraUiState,
    viewModel: CameraCoachViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var pickedGalleryUri by remember { mutableStateOf<Uri?>(null) }
    var showShutterPulse by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                pickedGalleryUri = uri
            }
        }
    )

    val poseDetector = remember {
        val options = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
        PoseDetection.getClient(options)
    }

    val faceDetector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            isPinchToZoomEnabled = false
            isTapToFocusEnabled = false
        }
    }

    DisposableEffect(poseDetector, faceDetector) {
        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            poseDetector.close()
            faceDetector.close()
        }
    }

    DisposableEffect(cameraController, poseDetector, faceDetector) {
        val analyzer = MlKitAnalyzer(
            listOf(poseDetector, faceDetector),
            CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
            mainExecutor
        ) { result ->
            val pose = result.getValue(poseDetector)
            val faces = result.getValue(faceDetector).orEmpty()
            if (previewSize.width > 0 && previewSize.height > 0) {
                viewModel.onVisionFrameAnalyzed(
                    pose = pose,
                    faces = faces,
                    viewWidth = previewSize.width,
                    viewHeight = previewSize.height
                )
            }
        }
        cameraController.setImageAnalysisAnalyzer(mainExecutor, analyzer)
        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
        }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        cameraController.bindToLifecycle(lifecycleOwner)
        previewView.controller = cameraController

        val zoomObserver = Observer<ZoomState> { zoomState ->
            val info = cameraController.cameraInfo
            val supportsAf = info?.isFocusMeteringSupported(
                FocusMeteringAction.Builder(
                    previewView.meteringPointFactory.createPoint(0.5f, 0.5f)
                ).build()
            ) ?: false

            viewModel.updateHardwareCapabilities(
                HardwareCapabilities(
                    minZoomRatio = zoomState.minZoomRatio,
                    maxZoomRatio = zoomState.maxZoomRatio,
                    supportsAutoFocus = supportsAf,
                    hasFlashUnit = info?.hasFlashUnit() ?: false,
                    isFrontCamera = cameraController.cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA
                )
            )
        }

        cameraController.zoomState.observe(lifecycleOwner, zoomObserver)
        onDispose {
            cameraController.zoomState.removeObserver(zoomObserver)
            cameraController.unbind()
        }
    }

    LaunchedEffect(state.isFrontCamera) {
        val desired = if (state.isFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        if (cameraController.cameraSelector != desired) {
            cameraController.cameraSelector = desired
        }
    }

    LaunchedEffect(state.flashMode) {
        cameraController.imageCaptureFlashMode = state.flashMode
    }

    LaunchedEffect(state.activeZoomRatio) {
        cameraController.setZoomRatio(state.activeZoomRatio)
    }

    LaunchedEffect(state.focusTapRing) {
        if (state.focusTapRing != null) {
            delay(1150L)
            viewModel.clearExpiredFocusRing()
        }
    }

    LaunchedEffect(state.lastShutterFlashMillis) {
        if (state.lastShutterFlashMillis > 0L) {
            showShutterPulse = true
            delay(110L)
            showShutterPulse = false
        }
    }

    BackHandler(enabled = state.showPhotoPreviewSheet) {
        pickedGalleryUri = null
        viewModel.closeLastPhotoPreview()
    }

    BackHandler(enabled = state.showLensSheet) {
        viewModel.dismissLensSheet()
    }

    BackHandler(enabled = state.showPoseCarousel) {
        viewModel.togglePoseCarousel()
    }

    val captureJpeg: () -> Unit = {
        if (!state.isCapturing) {
            viewModel.onCaptureStarted()
            val (outputOptions, displayName) = viewModel.photoStorage.buildJpegOutputOptions()
            cameraController.takePicture(
                outputOptions,
                mainExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val savedUri = outputFileResults.savedUri
                        if (savedUri != null) {
                            viewModel.onCaptureSaved(savedUri, displayName)
                        } else {
                            viewModel.onCaptureError("Could not save photo")
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        viewModel.onCaptureError("Could not take photo")
                    }
                }
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground)
    ) {
        val isWideLayout = maxWidth >= 600.dp

        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { previewSize = it }
                .pointerInput(state.hardwareCapabilities.supportsAutoFocus) {
                    detectTapGestures { offset ->
                        viewModel.onTapFocus(offset.x, offset.y)
                        if (state.hardwareCapabilities.supportsAutoFocus) {
                            val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            )
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            cameraController.cameraControl?.startFocusAndMetering(action)
                        }
                    }
                }
        )

        CompositionOverlayCanvas(
            analysis = state.analysis,
            focusTapRing = state.focusTapRing,
            modifier = Modifier.fillMaxSize()
        )

        AnimatedVisibility(
            visible = showShutterPulse,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBackground.copy(alpha = 0.55f))
            )
        }

        if (isWideLayout) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp)
            ) {
                TopMinimalBar(
                    state = state,
                    onToggleFlash = viewModel::cycleFlashMode,
                    onTogglePoseCarousel = viewModel::togglePoseCarousel,
                    onOpenLensSheet = viewModel::openLensSheet,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(0.82f)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(end = 96.dp, bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(
                        visible = state.showPoseCarousel,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        PoseCarouselBar(
                            selectedTemplate = state.selectedPoseTemplate,
                            onSelectTemplate = viewModel::selectPoseTemplate
                        )
                    }

                    FriendlyTipSection(
                        state = state,
                        onApplyRecommendedZoom = { zoom -> viewModel.setZoomRatio(zoom) }
                    )
                }

                SideControlRail(
                    state = state,
                    onSelectZoom = { zoom -> viewModel.setZoomRatio(zoom) },
                    onCaptureClick = captureJpeg,
                    onFlipCamera = viewModel::toggleFrontCamera,
                    onOpenLastPhoto = {
                        pickedGalleryUri = null
                        viewModel.openLastPhotoPreview()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                TopMinimalBar(
                    state = state,
                    onToggleFlash = viewModel::cycleFlashMode,
                    onTogglePoseCarousel = viewModel::togglePoseCarousel,
                    onOpenLensSheet = viewModel::openLensSheet
                )

                Spacer(modifier = Modifier.weight(1f))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FriendlyTipSection(
                        state = state,
                        onApplyRecommendedZoom = { zoom -> viewModel.setZoomRatio(zoom) }
                    )

                    AnimatedVisibility(
                        visible = state.showPoseCarousel,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        PoseCarouselBar(
                            selectedTemplate = state.selectedPoseTemplate,
                            onSelectTemplate = viewModel::selectPoseTemplate
                        )
                    }

                    BottomShutterDeck(
                        state = state,
                        onSelectZoom = { zoom -> viewModel.setZoomRatio(zoom) },
                        onCaptureClick = captureJpeg,
                        onFlipCamera = viewModel::toggleFrontCamera,
                        onOpenLastPhoto = {
                            pickedGalleryUri = null
                            viewModel.openLastPhotoPreview()
                        }
                    )
                }
            }
        }

        state.statusMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = CoralCaution,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .clickable { viewModel.clearStatusMessage() }
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ObsidianBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }

    if (state.showLensSheet) {
        LensChoiceBottomSheet(
            selectedChoice = state.lensChoice,
            onSelectChoice = viewModel::selectLensChoice,
            onDismiss = viewModel::dismissLensSheet
        )
    }

    if (state.showPhotoPreviewSheet && state.lastCapturedPhoto != null) {
        QuickPhotoPreviewSheet(
            photo = state.lastCapturedPhoto,
            pickedPreviewUri = pickedGalleryUri,
            onShare = { uri ->
                val shareIntent: Intent = viewModel.photoStorage.createShareIntent(uri)
                context.startActivity(shareIntent)
            },
            onBrowseGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDelete = viewModel::deleteLastPhoto,
            onDismiss = {
                pickedGalleryUri = null
                viewModel.closeLastPhotoPreview()
            }
        )
    }
}

@Composable
private fun TopMinimalBar(
    state: CameraUiState,
    onToggleFlash: () -> Unit,
    onTogglePoseCarousel: () -> Unit,
    onOpenLensSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.hardwareCapabilities.hasFlashUnit && !state.isFrontCamera) {
            Surface(
                shape = CircleShape,
                color = HudOverlayScrim,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                IconButton(
                    onClick = onToggleFlash,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("flash_toggle_button")
                ) {
                    Icon(
                        imageVector = when (state.flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn
                            ImageCapture.FLASH_MODE_AUTO -> Icons.Filled.FlashAuto
                            else -> Icons.Filled.FlashOff
                        },
                        contentDescription = stringResource(R.string.cd_toggle_flash),
                        tint = if (state.flashMode == ImageCapture.FLASH_MODE_OFF) IvoryText else WarmAmberGold
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Simple Pose Guide toggle pill
            val poseActive = state.selectedPoseTemplate != PoseTemplate.OFF
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (state.showPoseCarousel || poseActive) AmberContainer else HudOverlayScrim,
                border = BorderStroke(
                    1.dp,
                    if (state.showPoseCarousel || poseActive) WarmAmberGold else SubtleBorder
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onTogglePoseCarousel)
                    .testTag("pose_guide_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessibilityNew,
                        contentDescription = stringResource(R.string.cd_pose_guide),
                        tint = if (poseActive) WarmAmberGold else IvoryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.pose_button_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (poseActive) WarmAmberGold else IvoryText
                    )
                }
            }

            // Subtle lens Yes/No switch icon
            Surface(
                shape = CircleShape,
                color = HudOverlayScrim,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                IconButton(
                    onClick = onOpenLensSheet,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lens_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ZoomIn,
                        contentDescription = stringResource(R.string.cd_lens_settings),
                        tint = if (state.lensChoice.hasZoomLenses) WarmAmberGold else IvoryText.copy(alpha = 0.75f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendlyTipSection(
    state: CameraUiState,
    onApplyRecommendedZoom: (Float) -> Unit
) {
    val analysis = state.analysis
    val tipText = when (analysis.cueKind) {
        CueKind.ALIGN_DOT -> stringResource(R.string.tip_align_dot)
        CueKind.LEVEL_PHONE -> stringResource(R.string.tip_level_phone)
        CueKind.STEP_CLOSER -> stringResource(R.string.tip_step_closer)
        CueKind.STEP_BACK -> stringResource(R.string.tip_step_back)
        CueKind.RAISE_CAMERA -> stringResource(R.string.tip_raise_camera)
        CueKind.LOWER_CAMERA -> stringResource(R.string.tip_lower_camera)
        CueKind.MOVE_LEFT -> stringResource(R.string.tip_move_left)
        CueKind.MOVE_RIGHT -> stringResource(R.string.tip_move_right)
        CueKind.COMPOSITION_LOCKED -> stringResource(R.string.tip_locked)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (analysis.isCompositionLocked) EmeraldContainer.copy(alpha = 0.92f) else HudOverlayScrim,
            border = BorderStroke(
                width = 1.2.dp,
                color = if (analysis.isCompositionLocked) EmeraldLock else SubtleBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (analysis.isCompositionLocked) Icons.Filled.CheckCircle else Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = if (analysis.isCompositionLocked) EmeraldLock else WarmAmberGold,
                    modifier = Modifier.size(16.dp)
                )
                AnimatedContent(
                    targetState = tipText,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "friendlyTipAnim"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (analysis.isCompositionLocked) EmeraldLock else IvoryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // One-tap optical zoom chip (never auto-zooms; only shown when phone has zoom lenses)
        val recZoom = analysis.recommendedZoomRatio
        if (recZoom != null && state.lensChoice.hasZoomLenses && !state.zoomPolicy.isZoomLocked) {
            val zoomLabel = formatZoomLabel(recZoom).removeSuffix("x")
            val chipLabel = if (analysis.zoomRecommendation == ZoomRecommendation.OPTICAL_ZOOM_OUT) {
                stringResource(R.string.tip_tap_zoom_out, zoomLabel)
            } else {
                stringResource(R.string.tip_tap_zoom_in, zoomLabel)
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = WarmAmberGold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onApplyRecommendedZoom(recZoom) }
                    .testTag("apply_recommended_zoom_button")
            ) {
                Text(
                    text = chipLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = ObsidianBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PoseCarouselBar(
    selectedTemplate: PoseTemplate,
    onSelectTemplate: (PoseTemplate) -> Unit
) {
    val items = listOf(
        Triple(PoseTemplate.AUTO_SCENE, stringResource(R.string.pose_auto), Icons.Filled.AutoAwesome),
        Triple(PoseTemplate.CASUAL_STANDING, stringResource(R.string.pose_stand), Icons.Filled.AccessibilityNew),
        Triple(PoseTemplate.OPEN_ARM_JOY, stringResource(R.string.pose_open), Icons.Filled.AccessibilityNew),
        Triple(PoseTemplate.SEATED_RELAXED, stringResource(R.string.pose_seated), Icons.Filled.Weekend),
        Triple(PoseTemplate.PORTRAIT_WAIST_UP, stringResource(R.string.pose_portrait), Icons.Filled.Face),
        Triple(PoseTemplate.OFF, stringResource(R.string.pose_off), Icons.Filled.Close)
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = HudOverlayScrim,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { (template, label, icon) ->
                val selected = selectedTemplate == template
                PoseChipItem(
                    label = label,
                    icon = icon,
                    selected = selected,
                    testTag = "pose_chip_${template.name.lowercase()}",
                    onClick = { onSelectTemplate(template) }
                )
            }
        }
    }
}

@Composable
private fun PoseChipItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) WarmAmberGold else ElevatedCharcoal,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ObsidianBackground else IvoryText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianBackground else IvoryText
            )
        }
    }
}

@Composable
private fun BottomShutterDeck(
    state: CameraUiState,
    onSelectZoom: (Float) -> Unit,
    onCaptureClick: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenLastPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Show clean zoom pills only if device supports multiple optical presets
        if (state.zoomPolicy.allowedPresets.size > 1) {
            ZoomPresetRow(
                presets = state.zoomPolicy.allowedPresets,
                activeZoom = state.activeZoomRatio,
                onSelectZoom = onSelectZoom
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LastPhotoThumbnailButton(
                photo = state.lastCapturedPhoto,
                onClick = onOpenLastPhoto
            )

            ShutterButton(
                isLocked = state.analysis.isCompositionLocked,
                isCapturing = state.isCapturing,
                onClick = onCaptureClick
            )

            Surface(
                shape = CircleShape,
                color = HudOverlayScrim,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                IconButton(
                    onClick = onFlipCamera,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("flip_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        tint = IvoryText,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SideControlRail(
    state: CameraUiState,
    onSelectZoom: (Float) -> Unit,
    onCaptureClick: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenLastPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (state.zoomPolicy.allowedPresets.size > 1) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                state.zoomPolicy.allowedPresets.forEach { preset ->
                    ZoomChip(
                        preset = preset,
                        selected = abs(state.activeZoomRatio - preset) < 0.08f,
                        onClick = { onSelectZoom(preset) }
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.size(42.dp))
        }

        ShutterButton(
            isLocked = state.analysis.isCompositionLocked,
            isCapturing = state.isCapturing,
            onClick = onCaptureClick
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LastPhotoThumbnailButton(
                photo = state.lastCapturedPhoto,
                onClick = onOpenLastPhoto
            )
            Surface(
                shape = CircleShape,
                color = HudOverlayScrim,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                IconButton(
                    onClick = onFlipCamera,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("flip_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        tint = IvoryText
                    )
                }
            }
        }
    }
}

@Composable
private fun ZoomPresetRow(
    presets: List<Float>,
    activeZoom: Float,
    onSelectZoom: (Float) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = HudOverlayScrim,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { preset ->
                ZoomChip(
                    preset = preset,
                    selected = abs(activeZoom - preset) < 0.08f,
                    onClick = { onSelectZoom(preset) }
                )
            }
        }
    }
}

@Composable
private fun ZoomChip(
    preset: Float,
    selected: Boolean,
    onClick: () -> Unit
) {
    val label = formatZoomLabel(preset)
    Surface(
        shape = CircleShape,
        color = if (selected) WarmAmberGold else Color.Transparent,
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("zoom_preset_$label")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianBackground else IvoryText
            )
        }
    }
}

@Composable
private fun ShutterButton(
    isLocked: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isCapturing) 0.90f else 1f,
        animationSpec = spring(),
        label = "shutterScale"
    )
    val ringColor = if (isLocked) EmeraldLock else IvoryText

    Box(
        modifier = Modifier
            .size(78.dp)
            .scale(scale)
            .clip(CircleShape)
            .border(width = 3.dp, color = ringColor, shape = CircleShape)
            .clickable(
                enabled = !isCapturing,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = "Take photo" }
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (isLocked) EmeraldLock else IvoryText),
            contentAlignment = Alignment.Center
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = ObsidianBackground,
                    strokeWidth = 2.5.dp
                )
            }
        }
    }
}

@Composable
private fun LastPhotoThumbnailButton(
    photo: com.example.camera.model.CapturedPhotoSummary?,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ElevatedCharcoal,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (photo != null) WarmAmberGold else SubtleBorder
        ),
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = photo != null, onClick = onClick)
            .testTag("last_photo_thumbnail_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (photo != null) {
                AsyncImage(
                    model = photo.uri,
                    contentDescription = stringResource(R.string.cd_last_photo_preview),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_last_photo_preview),
                    tint = IvoryText.copy(alpha = 0.45f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

private fun formatZoomLabel(zoom: Float): String {
    return if (zoom == 1.0f || zoom == 2.0f || zoom == 3.0f || zoom == 5.0f) {
        "${zoom.toInt()}x"
    } else {
        String.format(Locale.US, "%.1fx", zoom)
    }
}
