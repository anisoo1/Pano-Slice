package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.ExportResult
import com.example.model.SlicedPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

object ImageUtils {

    suspend fun loadBitmapFromUri(context: Context, uri: Uri): ImageLoadResult = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
            
            // Get original filename
            var fileName = "panorama"
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    fileName = cursor.getString(nameIndex)?.substringBeforeLast(".") ?: "panorama"
                }
            }

            var bitmap: Bitmap? = null
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = android.graphics.ImageDecoder.createSource(contentResolver, uri)
                bitmap = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    bitmap = BitmapFactory.decodeStream(inputStream)
                }
            }

            val decodedBitmap = bitmap
            if (decodedBitmap == null) {
                return@withContext ImageLoadResult.Error("Could not decode image")
            }

            // Fix EXIF orientation if needed
            val orientation = getExifOrientation(context, uri)
            val correctedBitmap = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> rotateBitmap(decodedBitmap, 90)
                ExifInterface.ORIENTATION_ROTATE_180 -> rotateBitmap(decodedBitmap, 180)
                ExifInterface.ORIENTATION_ROTATE_270 -> rotateBitmap(decodedBitmap, 270)
                else -> decodedBitmap
            }

            ImageLoadResult.Success(
                bitmap = correctedBitmap,
                mimeType = mimeType,
                fileName = fileName
            )
        } catch (e: Exception) {
            ImageLoadResult.Error(e.localizedMessage ?: "Failed to load image")
        }
    }

    private fun getExifOrientation(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val exif = ExifInterface(inputStream)
                exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun generateSlices(
        bitmap: Bitmap,
        cropRectNorm: RectF,
        sliceCount: Int
    ): List<Bitmap> {
        val width = bitmap.width
        val height = bitmap.height

        val cropX = (cropRectNorm.left * width).coerceIn(0f, width.toFloat()).toInt()
        val cropY = (cropRectNorm.top * height).coerceIn(0f, height.toFloat()).toInt()
        val cropW = (cropRectNorm.width() * width).coerceIn(1f, (width - cropX).toFloat()).toInt()
        val cropH = (cropRectNorm.height() * height).coerceIn(1f, (height - cropY).toFloat()).toInt()

        val sliceW = cropW / sliceCount
        val slices = mutableListOf<Bitmap>()

        for (i in 0 until sliceCount) {
            val startX = cropX + (i * sliceW)
            // For the last slice, take any remaining pixels to avoid 1px rounding gaps
            val actualWidth = if (i == sliceCount - 1) cropW - (i * sliceW) else sliceW

            val safeX = startX.coerceIn(0, width - 1)
            val safeW = actualWidth.coerceAtMost(width - safeX)
            val safeY = cropY.coerceIn(0, height - 1)
            val safeH = cropH.coerceAtMost(height - safeY)

            if (safeW > 0 && safeH > 0) {
                val sliceBitmap = Bitmap.createBitmap(bitmap, safeX, safeY, safeW, safeH)
                slices.add(sliceBitmap)
            }
        }

        return slices
    }

    suspend fun saveSlicesToGallery(
        context: Context,
        slices: List<Bitmap>,
        originalMimeType: String,
        baseFileName: String,
        onProgress: (Float) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        val savedUris = mutableListOf<Uri>()
        val extension = getExtensionFromMimeType(originalMimeType)
        val compressFormat = getCompressFormat(originalMimeType)
        val folderName = "PanoramaSplitter"

        slices.forEachIndexed { index, sliceBitmap ->
            val fileName = "${baseFileName}_slice_${index + 1}.$extension"
            val uri = saveSingleImage(
                context = context,
                bitmap = sliceBitmap,
                fileName = fileName,
                mimeType = originalMimeType,
                compressFormat = compressFormat,
                folderName = folderName
            )
            if (uri != null) {
                savedUris.add(uri)
            }
            onProgress((index + 1).toFloat() / slices.size.toFloat())
        }

        ExportResult(
            savedUris = savedUris,
            directoryPath = "Pictures/$folderName",
            totalSlices = savedUris.size,
            formatName = extension.uppercase()
        )
    }

    private fun saveSingleImage(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        mimeType: String,
        compressFormat: Bitmap.CompressFormat,
        folderName: String
    ): Uri? {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$folderName")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { outputStream ->
                        bitmap.compress(compressFormat, 100, outputStream)
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                    return uri
                } catch (e: Exception) {
                    resolver.delete(uri, null, null)
                    e.printStackTrace()
                }
            }
        } else {
            val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val appDir = File(picturesDir, folderName)
            if (!appDir.exists()) {
                appDir.mkdirs()
            }
            val imageFile = File(appDir, fileName)
            try {
                FileOutputStream(imageFile).use { out ->
                    bitmap.compress(compressFormat, 100, out)
                }
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DATA, imageFile.absolutePath)
                    put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                }
                return resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }

    private fun getCompressFormat(mimeType: String): Bitmap.CompressFormat {
        return when (mimeType.lowercase()) {
            "image/png" -> Bitmap.CompressFormat.PNG
            "image/webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSLESS
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
    }

    private fun getExtensionFromMimeType(mimeType: String): String {
        return when (mimeType.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/bmp" -> "bmp"
            "image/heic" -> "heic"
            else -> "jpg"
        }
    }

    // Generate built-in high-resolution sample panoramas
    fun createSamplePanorama(sampleType: Int): Bitmap {
        val width = 2400
        val height = 800
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        when (sampleType) {
            0 -> drawSunsetMountains(canvas, width, height)
            1 -> drawCyberCity(canvas, width, height)
            else -> drawOceanBeach(canvas, width, height)
        }

        return bitmap
    }

    private fun drawSunsetMountains(canvas: Canvas, w: Int, h: Int) {
        // Sky Gradient
        val skyPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    Color.parseColor("#1B1B3A"),
                    Color.parseColor("#6B2D5C"),
                    Color.parseColor("#E05A47"),
                    Color.parseColor("#F79D65"),
                    Color.parseColor("#FFD166")
                ),
                floatArrayOf(0f, 0.35f, 0.65f, 0.85f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), skyPaint)

        // Sun
        val sunPaint = Paint().apply {
            color = Color.parseColor("#FFF275")
            isAntiAlias = true
        }
        canvas.drawCircle(w * 0.5f, h * 0.55f, 90f, sunPaint)

        // Far Mountains
        val mountainFar = Paint().apply {
            color = Color.parseColor("#4A2545")
            isAntiAlias = true
        }
        val pathFar = Path().apply {
            moveTo(0f, h.toFloat())
            lineTo(0f, h * 0.6f)
            lineTo(w * 0.15f, h * 0.45f)
            lineTo(w * 0.3f, h * 0.58f)
            lineTo(w * 0.5f, h * 0.38f)
            lineTo(w * 0.68f, h * 0.55f)
            lineTo(w * 0.85f, h * 0.42f)
            lineTo(w.toFloat(), h * 0.6f)
            lineTo(w.toFloat(), h.toFloat())
            close()
        }
        canvas.drawPath(pathFar, mountainFar)

        // Near Mountains
        val mountainNear = Paint().apply {
            color = Color.parseColor("#1D1A2F")
            isAntiAlias = true
        }
        val pathNear = Path().apply {
            moveTo(0f, h.toFloat())
            lineTo(0f, h * 0.72f)
            lineTo(w * 0.22f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.68f)
            lineTo(w * 0.62f, h * 0.48f)
            lineTo(w * 0.82f, h * 0.65f)
            lineTo(w.toFloat(), h * 0.75f)
            lineTo(w.toFloat(), h.toFloat())
            close()
        }
        canvas.drawPath(pathNear, mountainNear)
    }

    private fun drawCyberCity(canvas: Canvas, w: Int, h: Int) {
        val skyPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(
                    Color.parseColor("#050515"),
                    Color.parseColor("#100826"),
                    Color.parseColor("#2A0845")
                ),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), skyPaint)

        val gridPaint = Paint().apply {
            color = Color.parseColor("#3300FFCC")
            strokeWidth = 2f
        }
        for (x in 0..w step 80) {
            canvas.drawLine(x.toFloat(), h * 0.7f, x.toFloat(), h.toFloat(), gridPaint)
        }

        val bldgPaint = Paint().apply {
            color = Color.parseColor("#0B071A")
            isAntiAlias = true
        }
        val neonPink = Paint().apply { color = Color.parseColor("#FF007F") }
        val neonCyan = Paint().apply { color = Color.parseColor("#00F0FF") }

        var x = 20f
        while (x < w) {
            val bWidth = (60..140).random().toFloat()
            val bHeight = (200..550).random().toFloat()
            canvas.drawRect(x, h - bHeight, x + bWidth, h.toFloat(), bldgPaint)

            // Neon roof trim
            val colorPaint = if ((0..1).random() == 0) neonPink else neonCyan
            canvas.drawRect(x, h - bHeight, x + bWidth, h - bHeight + 6f, colorPaint)

            x += bWidth + (10..30).random()
        }
    }

    private fun drawOceanBeach(canvas: Canvas, w: Int, h: Int) {
        val skyPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.6f,
                intArrayOf(Color.parseColor("#00B4DB"), Color.parseColor("#0083B0")),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h * 0.6f, skyPaint)

        val seaPaint = Paint().apply {
            shader = LinearGradient(
                0f, h * 0.6f, 0f, h * 0.85f,
                intArrayOf(Color.parseColor("#0288D1"), Color.parseColor("#00ACC1"), Color.parseColor("#26A69A")),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, h * 0.6f, w.toFloat(), h * 0.85f, seaPaint)

        val sandPaint = Paint().apply {
            color = Color.parseColor("#F7D070")
            isAntiAlias = true
        }
        canvas.drawRect(0f, h * 0.85f, w.toFloat(), h.toFloat(), sandPaint)
    }
}

sealed class ImageLoadResult {
    data class Success(val bitmap: Bitmap, val mimeType: String, val fileName: String) : ImageLoadResult()
    data class Error(val message: String) : ImageLoadResult()
}
