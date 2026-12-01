package com.example.camera

import android.app.Application
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camera.data.TierPreferencesRepository
import com.example.camera.domain.CompositionEvaluator
import com.example.camera.domain.HardwareZoomPolicy
import com.example.camera.hardware.CameraPhotoStorage
import com.example.camera.hardware.HapticLockFeedback
import com.example.camera.hardware.HorizonSensorMonitor
import com.example.camera.model.CameraUiState
import com.example.camera.model.FocusTapRing
import com.example.camera.model.HardwareCapabilities
import com.example.camera.model.LensCapabilityChoice
import com.example.camera.model.PoseTemplate
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.pose.Pose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CameraCoachViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = TierPreferencesRepository(application)
    private val horizonMonitor = HorizonSensorMonitor(application)
    private val hapticFeedback = HapticLockFeedback(application)
    val photoStorage = CameraPhotoStorage(application)

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var latestHorizonDegrees = 0f
    private var previousLockState = false

    init {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { stored ->
                _uiState.update { current ->
                    val policy = HardwareZoomPolicy.evaluate(stored.lensChoice, current.hardwareCapabilities)
                    val clampedZoom = HardwareZoomPolicy.clampZoom(current.activeZoomRatio, policy)
                    current.copy(
                        lensChoice = stored.lensChoice,
                        setupCompleted = stored.setupCompleted,
                        selectedPoseTemplate = stored.poseTemplate,
                        zoomPolicy = policy,
                        activeZoomRatio = clampedZoom
                    )
                }
            }
        }

        viewModelScope.launch {
            horizonMonitor.rollDegreesFlow().collect { roll ->
                latestHorizonDegrees = roll
            }
        }
    }

    fun selectLensChoice(choice: LensCapabilityChoice) {
        viewModelScope.launch {
            preferencesRepository.saveLensChoice(choice)
        }
        _uiState.update { current ->
            val policy = HardwareZoomPolicy.evaluate(choice, current.hardwareCapabilities)
            val clampedZoom = HardwareZoomPolicy.clampZoom(current.activeZoomRatio, policy)
            current.copy(
                lensChoice = choice,
                setupCompleted = true,
                showLensSheet = false,
                zoomPolicy = policy,
                activeZoomRatio = clampedZoom,
                statusMessage = null
            )
        }
    }

    fun openLensSheet() {
        _uiState.update { it.copy(showLensSheet = true) }
    }

    fun dismissLensSheet() {
        _uiState.update { it.copy(showLensSheet = false) }
    }

    fun togglePoseCarousel() {
        _uiState.update { it.copy(showPoseCarousel = !it.showPoseCarousel) }
    }

    fun selectPoseTemplate(template: PoseTemplate) {
        viewModelScope.launch {
            preferencesRepository.savePoseTemplate(template)
        }
        _uiState.update {
            it.copy(
                selectedPoseTemplate = template,
                showPoseCarousel = false
            )
        }
    }

    fun cycleFlashMode() {
        if (!_uiState.value.hardwareCapabilities.hasFlashUnit) return
        val next = when (_uiState.value.flashMode) {
            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
        _uiState.update { it.copy(flashMode = next) }
    }

    fun toggleFrontCamera() {
        val nextFront = !_uiState.value.isFrontCamera
        _uiState.update { current ->
            val updatedHardware = current.hardwareCapabilities.copy(isFrontCamera = nextFront)
            val policy = HardwareZoomPolicy.evaluate(current.lensChoice, updatedHardware)
            current.copy(
                isFrontCamera = nextFront,
                hardwareCapabilities = updatedHardware,
                zoomPolicy = policy,
                activeZoomRatio = 1.0f,
                flashMode = if (nextFront) ImageCapture.FLASH_MODE_OFF else current.flashMode
            )
        }
    }

    fun updateHardwareCapabilities(capabilities: HardwareCapabilities) {
        _uiState.update { current ->
            val policy = HardwareZoomPolicy.evaluate(current.lensChoice, capabilities)
            val clampedZoom = HardwareZoomPolicy.clampZoom(current.activeZoomRatio, policy)
            current.copy(
                hardwareCapabilities = capabilities,
                zoomPolicy = policy,
                activeZoomRatio = clampedZoom
            )
        }
    }

    fun setZoomRatio(requestedZoom: Float): Float {
        val current = _uiState.value
        val clamped = HardwareZoomPolicy.clampZoom(requestedZoom, current.zoomPolicy)
        _uiState.update { it.copy(activeZoomRatio = clamped) }
        return clamped
    }

    fun onVisionFrameAnalyzed(
        pose: Pose?,
        faces: List<Face>,
        viewWidth: Int,
        viewHeight: Int
    ) {
        val state = _uiState.value
        val result = CompositionEvaluator.evaluate(
            pose = pose,
            faces = faces,
            viewWidth = viewWidth,
            viewHeight = viewHeight,
            selectedPoseTemplate = state.selectedPoseTemplate,
            lensChoice = state.lensChoice,
            zoomPolicy = state.zoomPolicy,
            activeZoomRatio = state.activeZoomRatio,
            horizonRollDegrees = latestHorizonDegrees,
            isFrontCamera = state.isFrontCamera
        )

        if (result.isCompositionLocked && !previousLockState) {
            hapticFeedback.triggerCompositionLockPulse()
        }
        previousLockState = result.isCompositionLocked

        _uiState.update { it.copy(analysis = result) }
    }

    fun onTapFocus(x: Float, y: Float) {
        _uiState.update {
            it.copy(focusTapRing = FocusTapRing(x = x, y = y, timestampMillis = System.currentTimeMillis()))
        }
    }

    fun clearExpiredFocusRing() {
        val ring = _uiState.value.focusTapRing ?: return
        if (System.currentTimeMillis() - ring.timestampMillis > 1100L) {
            _uiState.update { it.copy(focusTapRing = null) }
        }
    }

    fun onCaptureStarted() {
        hapticFeedback.triggerShutterTick()
        _uiState.update {
            it.copy(
                isCapturing = true,
                lastShutterFlashMillis = System.currentTimeMillis(),
                statusMessage = null
            )
        }
    }

    fun onCaptureSaved(savedUri: Uri, fallbackName: String) {
        val snapshot = _uiState.value
        val summary = photoStorage.buildPhotoSummary(
            savedUri = savedUri,
            fallbackName = fallbackName,
            appliedZoomRatio = snapshot.activeZoomRatio,
            wasCompositionLocked = snapshot.analysis.isCompositionLocked
        )
        _uiState.update {
            it.copy(
                isCapturing = false,
                lastCapturedPhoto = summary
            )
        }
    }

    fun onCaptureError(message: String) {
        _uiState.update {
            it.copy(
                isCapturing = false,
                statusMessage = message
            )
        }
    }

    fun openLastPhotoPreview() {
        if (_uiState.value.lastCapturedPhoto != null) {
            _uiState.update { it.copy(showPhotoPreviewSheet = true) }
        }
    }

    fun closeLastPhotoPreview() {
        _uiState.update { it.copy(showPhotoPreviewSheet = false) }
    }

    fun deleteLastPhoto() {
        val photo = _uiState.value.lastCapturedPhoto ?: return
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                photoStorage.deletePhoto(photo.uri)
            }
            _uiState.update {
                it.copy(
                    lastCapturedPhoto = if (deleted) null else it.lastCapturedPhoto,
                    showPhotoPreviewSheet = if (deleted) false else it.showPhotoPreviewSheet,
                    statusMessage = if (deleted) null else "Could not remove photo"
                )
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
