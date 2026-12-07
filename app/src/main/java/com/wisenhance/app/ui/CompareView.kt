package com.wisenhance.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Before/after slider. The "before" layer is clipped to the drag position, so
 * both bitmaps stay aligned at any card width.
 */
@Composable
fun CompareCard(
    before: Bitmap,
    after: Bitmap,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 420.dp,
    sizeLabel: String? = null,
    onOpen: (() -> Unit)? = null,
) {
    val p = Ios.palette
    var fraction by remember { mutableFloatStateOf(0.5f) }
    val beforeImage = remember(before) { before.asImageBitmap() }
    val afterImage = remember(after) { after.asImageBitmap() }
    val ratio = remember(after) { after.width.toFloat() / after.height.toFloat() }

    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = maxWidth
            val height = (cardWidth / ratio).coerceAtMost(maxHeight)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            },
                            onDrag = { change, _ ->
                                fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            },
                        )
                    },
            ) {
                Image(
                    bitmap = afterImage,
                    contentDescription = "Enhanced",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            val scope = this
                            clipRect(right = size.width * fraction) { scope.drawContent() }
                        },
                ) {
                    Image(
                        bitmap = beforeImage,
                        contentDescription = "Original",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.Medium,
                    )
                }

                Box(
                    Modifier
                        .offset(x = (cardWidth * fraction) - 0.75.dp)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.9f)),
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (cardWidth * fraction) - 17.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = IosIcons.Sliders,
                        contentDescription = null,
                        tint = Color(0xFF3A3A3C),
                        modifier = Modifier.size(17.dp),
                    )
                }

                PillLabel("Before", Modifier.align(Alignment.TopStart).padding(10.dp))
                PillLabel("After", Modifier.align(Alignment.TopEnd).padding(10.dp))

                if (onOpen != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(onClick = onOpen),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = IosIcons.Zoom,
                            contentDescription = "Open full screen",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = sizeLabel ?: "${after.width} × ${after.height} px",
            style = IosText.Footnote,
            color = p.secondaryLabel,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

@Composable
private fun PillLabel(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = IosText.Caption.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
        )
    }
}
