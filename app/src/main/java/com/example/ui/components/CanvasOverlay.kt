package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.util.ImageUtils

private enum class HandleType {
    NONE, CENTER, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT
}

@Composable
fun CanvasOverlay(
    bitmap: Bitmap,
    rotationDegrees: Int,
    cropRectNorm: RectF,
    sliceCount: Int,
    zoomScale: Float,
    onCropRectChange: (RectF) -> Unit,
    modifier: Modifier = Modifier
) {
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var activeHandle by remember { mutableStateOf(HandleType.NONE) }

    // Rotate bitmap on demand
    val rotatedBitmap = remember(bitmap, rotationDegrees) {
        ImageUtils.rotateBitmap(bitmap, rotationDegrees)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF09090C))
            .onGloballyPositioned { viewportSize = it.size }
            .testTag("main_canvas")
            .pointerInput(rotatedBitmap, cropRectNorm, viewportSize, zoomScale) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val vW = viewportSize.width.toFloat()
                        val vH = viewportSize.height.toFloat()
                        if (vW <= 0f || vH <= 0f) return@detectDragGestures

                        val imgW = rotatedBitmap.width.toFloat()
                        val imgH = rotatedBitmap.height.toFloat()

                        val fitScale = minOf(vW / imgW, vH / imgH) * zoomScale
                        val imgDrawW = imgW * fitScale
                        val imgDrawH = imgH * fitScale

                        val imgOffsetX = (vW - imgDrawW) / 2f
                        val imgOffsetY = (vH - imgDrawH) / 2f

                        val cropLeft = imgOffsetX + (cropRectNorm.left * imgDrawW)
                        val cropTop = imgOffsetY + (cropRectNorm.top * imgDrawH)
                        val cropRight = imgOffsetX + (cropRectNorm.right * imgDrawW)
                        val cropBottom = imgOffsetY + (cropRectNorm.bottom * imgDrawH)

                        val touchRadius = 48.dp.toPx()

                        // Check handles
                        activeHandle = when {
                            Offset(cropLeft, cropTop).distanceTo(offset) <= touchRadius -> HandleType.TOP_LEFT
                            Offset(cropRight, cropTop).distanceTo(offset) <= touchRadius -> HandleType.TOP_RIGHT
                            Offset(cropLeft, cropBottom).distanceTo(offset) <= touchRadius -> HandleType.BOTTOM_LEFT
                            Offset(cropRight, cropBottom).distanceTo(offset) <= touchRadius -> HandleType.BOTTOM_RIGHT
                            offset.x in cropLeft..cropRight && offset.y in cropTop..cropBottom -> HandleType.CENTER
                            else -> HandleType.NONE
                        }
                    },
                    onDragEnd = { activeHandle = HandleType.NONE },
                    onDragCancel = { activeHandle = HandleType.NONE },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val vW = viewportSize.width.toFloat()
                        val vH = viewportSize.height.toFloat()
                        if (vW <= 0f || vH <= 0f || activeHandle == HandleType.NONE) return@detectDragGestures

                        val imgW = rotatedBitmap.width.toFloat()
                        val imgH = rotatedBitmap.height.toFloat()

                        val fitScale = minOf(vW / imgW, vH / imgH) * zoomScale
                        val imgDrawW = imgW * fitScale
                        val imgDrawH = imgH * fitScale

                        val dxNorm = dragAmount.x / imgDrawW
                        val dyNorm = dragAmount.y / imgDrawH

                        val newRect = RectF(cropRectNorm)

                        when (activeHandle) {
                            HandleType.CENTER -> {
                                val w = newRect.width()
                                val h = newRect.height()
                                var l = (newRect.left + dxNorm).coerceIn(0f, 1f - w)
                                var t = (newRect.top + dyNorm).coerceIn(0f, 1f - h)
                                newRect.set(l, t, l + w, t + h)
                            }
                            HandleType.TOP_LEFT -> {
                                newRect.left = (newRect.left + dxNorm).coerceIn(0f, newRect.right - 0.05f)
                                newRect.top = (newRect.top + dyNorm).coerceIn(0f, newRect.bottom - 0.05f)
                            }
                            HandleType.TOP_RIGHT -> {
                                newRect.right = (newRect.right + dxNorm).coerceIn(newRect.left + 0.05f, 1f)
                                newRect.top = (newRect.top + dyNorm).coerceIn(0f, newRect.bottom - 0.05f)
                            }
                            HandleType.BOTTOM_LEFT -> {
                                newRect.left = (newRect.left + dxNorm).coerceIn(0f, newRect.right - 0.05f)
                                newRect.bottom = (newRect.bottom + dyNorm).coerceIn(newRect.top + 0.05f, 1f)
                            }
                            HandleType.BOTTOM_RIGHT -> {
                                newRect.right = (newRect.right + dxNorm).coerceIn(newRect.left + 0.05f, 1f)
                                newRect.bottom = (newRect.bottom + dyNorm).coerceIn(newRect.top + 0.05f, 1f)
                            }
                            else -> {}
                        }

                        onCropRectChange(newRect)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val vW = size.width
            val vH = size.height
            if (vW <= 0f || vH <= 0f) return@Canvas

            val imgW = rotatedBitmap.width.toFloat()
            val imgH = rotatedBitmap.height.toFloat()

            val fitScale = minOf(vW / imgW, vH / imgH) * zoomScale
            val imgDrawW = imgW * fitScale
            val imgDrawH = imgH * fitScale

            val imgOffsetX = (vW - imgDrawW) / 2f
            val imgOffsetY = (vH - imgDrawH) / 2f

            // Draw image bitmap scaled
            drawContext.canvas.nativeCanvas.save()
            drawContext.canvas.nativeCanvas.translate(imgOffsetX, imgOffsetY)
            drawContext.canvas.nativeCanvas.scale(fitScale, fitScale)
            drawContext.canvas.nativeCanvas.drawBitmap(rotatedBitmap, 0f, 0f, null)
            drawContext.canvas.nativeCanvas.restore()

            // Calculate crop box pixel coordinates in canvas space
            val cropLeft = imgOffsetX + (cropRectNorm.left * imgDrawW)
            val cropTop = imgOffsetY + (cropRectNorm.top * imgDrawH)
            val cropRight = imgOffsetX + (cropRectNorm.right * imgDrawW)
            val cropBottom = imgOffsetY + (cropRectNorm.bottom * imgDrawH)

            val cropWidth = cropRight - cropLeft
            val cropHeight = cropBottom - cropTop

            // 1. Dimmed background outside crop box
            val cropPath = Path().apply {
                addRect(Rect(cropLeft, cropTop, cropRight, cropBottom))
            }

            clipPath(cropPath, clipOp = ClipOp.Difference) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.65f),
                    size = size
                )
            }

            // 2. Crop Bounding Box Border
            drawRect(
                color = Color.White,
                topLeft = Offset(cropLeft, cropTop),
                size = Size(cropWidth, cropHeight),
                style = Stroke(width = 2.dp.toPx())
            )

            // 3. Vertical White Segment Guidelines
            if (sliceCount >= 2 && cropWidth > 0f) {
                val segmentW = cropWidth / sliceCount.toFloat()
                for (i in 1 until sliceCount) {
                    val lineX = cropLeft + (i * segmentW)
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = Offset(lineX, cropTop),
                        end = Offset(lineX, cropBottom),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                }
            }

            // 4. Circular Draggable White Corner Handles
            val handleRadius = 10.dp.toPx()
            val handleOuterRadius = 14.dp.toPx()
            val corners = listOf(
                Offset(cropLeft, cropTop),
                Offset(cropRight, cropTop),
                Offset(cropLeft, cropBottom),
                Offset(cropRight, cropBottom)
            )

            corners.forEach { center ->
                // Outer glow / shadow ring
                drawCircle(
                    color = Color.Black.copy(alpha = 0.4f),
                    radius = handleOuterRadius,
                    center = center
                )
                // Solid white circular handle
                drawCircle(
                    color = Color.White,
                    radius = handleRadius,
                    center = center
                )
                // Accent dot inside handle
                drawCircle(
                    color = Color(0xFF6366F1),
                    radius = 4.dp.toPx(),
                    center = center
                )
            }
        }
    }
}

private fun Offset.distanceTo(other: Offset): Float {
    val dx = x - other.x
    val dy = y - other.y
    return kotlin.math.sqrt(dx * dx + dy * dy)
}
