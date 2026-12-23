package com.example.model

import android.graphics.Bitmap
import android.net.Uri

data class SlicedPanel(
    val index: Int, // 1-based index (e.g. 1, 2, 3...)
    val bitmap: Bitmap,
    val fileName: String
)

data class ExportResult(
    val savedUris: List<Uri>,
    val directoryPath: String,
    val totalSlices: Int,
    val formatName: String
)
