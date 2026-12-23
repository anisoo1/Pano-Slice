package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AspectRatioPreset

@Composable
fun BottomControls(
    zoomScale: Float,
    onZoomScaleChange: (Float) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    selectedAspectRatio: AspectRatioPreset,
    onAspectRatioSelect: (AspectRatioPreset) -> Unit,
    sliceCount: Int,
    onSliceCountSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = Color(0xFF111116),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            // 1. Zoom Slider & Rotation Tools Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Rotation Left (CCW)
                IconButton(
                    onClick = onRotateLeft,
                    modifier = Modifier
                        .background(Color(0xFF1E1E28), CircleShape)
                        .size(42.dp)
                        .testTag("rotate_ccw_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RotateLeft,
                        contentDescription = "Rotate 90 Counter Clockwise",
                        tint = Color.White
                    )
                }

                // Zoom Slider
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "Zoom",
                        tint = Color(0xFFA5B4FC),
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Slider(
                        value = zoomScale,
                        onValueChange = onZoomScaleChange,
                        valueRange = 1.0f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF818CF8),
                            activeTrackColor = Color(0xFF6366F1),
                            inactiveTrackColor = Color(0xFF2E2E3E)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("zoom_slider")
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        text = String.format("%.1fx", zoomScale),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFA5B4FC),
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                // Rotation Right (CW)
                IconButton(
                    onClick = onRotateRight,
                    modifier = Modifier
                        .background(Color(0xFF1E1E28), CircleShape)
                        .size(42.dp)
                        .testTag("rotate_cw_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RotateRight,
                        contentDescription = "Rotate 90 Clockwise",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Aspect Ratio Presets Row
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "PANEL ASPECT RATIO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.Gray,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AspectRatioPreset.entries) { preset ->
                        val isSelected = preset == selectedAspectRatio
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) Color(0xFF6366F1) else Color(0xFF1E1E28),
                            label = "aspect_bg"
                        )
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else Color(0xFF9CA3AF),
                            label = "aspect_text"
                        )

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(bgColor)
                                .clickable { onAspectRatioSelect(preset) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .testTag("aspect_ratio_${preset.label}")
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = textColor,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3. Slice Count Selector Row (2 to 15)
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "SLICE COUNT (PANELS)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.Gray,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                val sliceListState = rememberLazyListState(initialFirstVisibleItemIndex = (sliceCount - 2).coerceAtLeast(0))

                LazyRow(
                    state = sliceListState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items((2..15).toList()) { count ->
                        val isSelected = count == sliceCount
                        val circleColor by animateColorAsState(
                            targetValue = if (isSelected) Color(0xFF6366F1) else Color(0xFF1E1E28),
                            label = "slice_bg"
                        )

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(circleColor)
                                .then(
                                    if (isSelected) Modifier.border(2.dp, Color.White, CircleShape) else Modifier
                                )
                                .clickable { onSliceCountSelect(count) }
                                .testTag("slice_count_$count"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = Color.White,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
