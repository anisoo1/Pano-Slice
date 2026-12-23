package com.example.model

import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri

data class PanoramaState(
    val imageUri: Uri? = null,
    val originalBitmap: Bitmap? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val sliceCount: Int = 3, // 2 to 15
    val selectedAspectRatio: AspectRatioPreset = AspectRatioPreset.RATIO_1_1,
    val zoomScale: Float = 1.0f, // 1.0f to 3.0f
    
    // Normalized crop bounding box [0.0f, 1.0f] relative to rotated bitmap width & height
    val cropRectNormalized: RectF = RectF(0.0f, 0.2f, 1.0f, 0.8f),
    
    val isPreviewMode: Boolean = false,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val exportResult: ExportResult? = null,
    val originalMimeType: String = "image/jpeg",
    val originalFileName: String = "panorama"
) {
    val hasImage: Boolean
        get() = originalBitmap != null && imageWidth > 0 && imageHeight > 0

    // Effective width/height after rotation
    val rotatedWidth: Int
        get() = if (rotationDegrees % 180 == 0) imageWidth else imageHeight

    val rotatedHeight: Int
        get() = if (rotationDegrees % 180 == 0) imageHeight else imageWidth

    val imageAspectRatio: Float
        get() = if (rotatedHeight > 0) rotatedWidth.toFloat() / rotatedHeight.toFloat() else 1.0f

    // Total aspect ratio for bounding box: sliceCount * panelAspectRatio
    val targetTotalAspectRatio: Float
        get() = sliceCount * selectedAspectRatio.ratio
}
