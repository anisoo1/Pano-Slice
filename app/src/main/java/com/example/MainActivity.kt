package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.PanoramaViewModel
import com.example.ui.components.BottomControls
import com.example.ui.components.CanvasOverlay
import com.example.ui.components.EmptyWorkspace
import com.example.ui.components.ExportSuccessDialog
import com.example.ui.components.PreviewDialog
import com.example.ui.components.TopNavBar
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val viewModel: PanoramaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                PanoramaApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun PanoramaApp(viewModel: PanoramaViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFF09090D)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF09090D))
        ) {
            // Top Navigation Bar
            TopNavBar(
                hasImage = uiState.hasImage,
                onBackClick = { viewModel.clearWorkspace() },
                onPreviewClick = { viewModel.togglePreviewMode(true) },
                sliceCount = uiState.sliceCount
            )

            // Main Canvas or Empty State
            if (uiState.hasImage && uiState.originalBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    CanvasOverlay(
                        bitmap = uiState.originalBitmap!!,
                        rotationDegrees = uiState.rotationDegrees,
                        cropRectNorm = uiState.cropRectNormalized,
                        sliceCount = uiState.sliceCount,
                        zoomScale = uiState.zoomScale,
                        onCropRectChange = { viewModel.updateCropRect(it) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom Control Panel
                BottomControls(
                    zoomScale = uiState.zoomScale,
                    onZoomScaleChange = { viewModel.setZoomScale(it) },
                    onRotateLeft = { viewModel.rotateLeft() },
                    onRotateRight = { viewModel.rotateRight() },
                    selectedAspectRatio = uiState.selectedAspectRatio,
                    onAspectRatioSelect = { viewModel.setAspectRatio(it) },
                    sliceCount = uiState.sliceCount,
                    onSliceCountSelect = { viewModel.setSliceCount(it) }
                )
            } else {
                EmptyWorkspace(
                    onImageSelected = { uri -> viewModel.loadImageFromUri(context, uri) },
                    onSampleSelected = { index -> viewModel.loadSamplePanorama(index) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Preview Dialog ("Aperçu")
        if (uiState.isPreviewMode && uiState.originalBitmap != null) {
            PreviewDialog(
                originalBitmap = uiState.originalBitmap!!,
                rotationDegrees = uiState.rotationDegrees,
                cropRectNorm = uiState.cropRectNormalized,
                sliceCount = uiState.sliceCount,
                aspectRatioPreset = uiState.selectedAspectRatio,
                onClose = { viewModel.togglePreviewMode(false) },
                onExport = { viewModel.exportSlices(context) },
                isExporting = uiState.isExporting
            )
        }

        // Export Success Dialog
        uiState.exportResult?.let { result ->
            ExportSuccessDialog(
                exportResult = result,
                onDismiss = { viewModel.clearExportResult() }
            )
        }
    }
}
