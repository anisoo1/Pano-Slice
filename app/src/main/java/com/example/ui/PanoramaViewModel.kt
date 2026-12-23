package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AspectRatioPreset
import com.example.model.PanoramaState
import com.example.util.ImageLoadResult
import com.example.util.ImageUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PanoramaViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(PanoramaState())
    val uiState: StateFlow<PanoramaState> = _uiState.asStateFlow()

    fun loadImageFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            when (val result = ImageUtils.loadBitmapFromUri(context, uri)) {
                is ImageLoadResult.Success -> {
                    _uiState.update { current ->
                        val newState = current.copy(
                            imageUri = uri,
                            originalBitmap = result.bitmap,
                            imageWidth = result.bitmap.width,
                            imageHeight = result.bitmap.height,
                            rotationDegrees = 0,
                            originalMimeType = result.mimeType,
                            originalFileName = result.fileName,
                            zoomScale = 1.0f
                        )
                        newState.copy(cropRectNormalized = calculateInitialCropRect(newState))
                    }
                }
                is ImageLoadResult.Error -> {
                    // Handle error if needed
                }
            }
        }
    }

    fun loadSamplePanorama(sampleType: Int) {
        viewModelScope.launch {
            val sampleBitmap = ImageUtils.createSamplePanorama(sampleType)
            val name = when (sampleType) {
                0 -> "sunset_mountains"
                1 -> "cyber_city"
                else -> "tropical_beach"
            }
            _uiState.update { current ->
                val newState = current.copy(
                    imageUri = null,
                    originalBitmap = sampleBitmap,
                    imageWidth = sampleBitmap.width,
                    imageHeight = sampleBitmap.height,
                    rotationDegrees = 0,
                    originalMimeType = "image/png",
                    originalFileName = name,
                    zoomScale = 1.0f
                )
                newState.copy(cropRectNormalized = calculateInitialCropRect(newState))
            }
        }
    }

    fun clearWorkspace() {
        _uiState.update { PanoramaState() }
    }

    fun setSliceCount(count: Int) {
        val newCount = count.coerceIn(2, 15)
        _uiState.update { current ->
            val updated = current.copy(sliceCount = newCount)
            updated.copy(cropRectNormalized = calculateInitialCropRect(updated, current.cropRectNormalized))
        }
    }

    fun setAspectRatio(preset: AspectRatioPreset) {
        _uiState.update { current ->
            val updated = current.copy(selectedAspectRatio = preset)
            updated.copy(cropRectNormalized = calculateInitialCropRect(updated, current.cropRectNormalized))
        }
    }

    fun rotateLeft() {
        _uiState.update { current ->
            val newAngle = (current.rotationDegrees - 90 + 360) % 360
            val updated = current.copy(rotationDegrees = newAngle)
            updated.copy(cropRectNormalized = calculateInitialCropRect(updated))
        }
    }

    fun rotateRight() {
        _uiState.update { current ->
            val newAngle = (current.rotationDegrees + 90) % 360
            val updated = current.copy(rotationDegrees = newAngle)
            updated.copy(cropRectNormalized = calculateInitialCropRect(updated))
        }
    }

    fun setZoomScale(scale: Float) {
        val newScale = scale.coerceIn(1.0f, 3.0f)
        _uiState.update { current ->
            current.copy(zoomScale = newScale)
        }
    }

    fun updateCropRect(rect: RectF) {
        _uiState.update { current ->
            // Ensure crop rect stays in bounds [0, 1]
            val safeLeft = rect.left.coerceIn(0f, 0.95f)
            val safeTop = rect.top.coerceIn(0f, 0.95f)
            val safeRight = rect.right.coerceIn(safeLeft + 0.05f, 1.0f)
            val safeBottom = rect.bottom.coerceIn(safeTop + 0.05f, 1.0f)
            current.copy(cropRectNormalized = RectF(safeLeft, safeTop, safeRight, safeBottom))
        }
    }

    fun togglePreviewMode(show: Boolean) {
        _uiState.update { current ->
            current.copy(isPreviewMode = show)
        }
    }

    fun exportSlices(context: Context) {
        val state = uiState.value
        val bitmap = state.originalBitmap ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportProgress = 0f) }

            val rotated = ImageUtils.rotateBitmap(bitmap, state.rotationDegrees)
            val slices = ImageUtils.generateSlices(
                bitmap = rotated,
                cropRectNorm = state.cropRectNormalized,
                sliceCount = state.sliceCount
            )

            val exportResult = ImageUtils.saveSlicesToGallery(
                context = context,
                slices = slices,
                originalMimeType = state.originalMimeType,
                baseFileName = state.originalFileName,
                onProgress = { progress ->
                    _uiState.update { it.copy(exportProgress = progress) }
                }
            )

            _uiState.update {
                it.copy(
                    isExporting = false,
                    exportResult = exportResult
                )
            }
        }
    }

    fun clearExportResult() {
        _uiState.update { it.copy(exportResult = null) }
    }

    // Helper to calculate or fit crop rect matching slice count & aspect ratio preset
    private fun calculateInitialCropRect(state: PanoramaState, currentRect: RectF? = null): RectF {
        if (!state.hasImage) return RectF(0f, 0f, 1f, 1f)

        val targetRatio = state.targetTotalAspectRatio // N * panelRatio
        val imgRatio = state.imageAspectRatio

        // K = targetRatio / imgRatio
        val k = targetRatio / imgRatio

        var normW: Float
        var normH: Float

        if (k >= 1.0f) {
            normW = 0.9f
            normH = normW / k
            if (normH > 0.95f) {
                normH = 0.95f
                normW = normH * k
            }
        } else {
            normH = 0.9f
            normW = normH * k
            if (normW > 0.95f) {
                normW = 0.95f
                normH = normW / k
            }
        }

        // Keep current center if available
        val centerX = currentRect?.centerX() ?: 0.5f
        val centerY = currentRect?.centerY() ?: 0.5f

        var left = centerX - (normW / 2f)
        var top = centerY - (normH / 2f)
        var right = left + normW
        var bottom = top + normH

        // Shift inside bounds if overflowing
        if (left < 0f) {
            right -= left
            left = 0f
        }
        if (right > 1f) {
            left -= (right - 1f)
            right = 1f
        }
        if (top < 0f) {
            bottom -= top
            top = 0f
        }
        if (bottom > 1f) {
            top -= (bottom - 1f)
            bottom = 1f
        }

        return RectF(left.coerceIn(0f, 0.9f), top.coerceIn(0f, 0.9f), right.coerceIn(0.1f, 1f), bottom.coerceIn(0.1f, 1f))
    }
}
