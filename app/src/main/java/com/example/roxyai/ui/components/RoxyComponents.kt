package com.example.roxyai.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.roxyai.data.ChatAttachment
import com.example.roxyai.ui.theme.RoxyPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Pure OLED black background with a subtle bottom violet ambient glow (like the reference layout,
 * strictly in Black + Purple).
 */
@Composable
fun RoxyAmbientBackdrop(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(RoxyPalette.PureBlack)
    ) {
        val center = Offset(size.width * 0.5f, size.height * 0.96f)
        val radius = size.width * 0.95f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RoxyPalette.DeepPurple.copy(alpha = 0.42f),
                    RoxyPalette.PureBlack
                ),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
}

/**
 * Clean 4-point star emblem in Pure Purple & Pure White with gentle breathing animation.
 */
@Composable
fun RoxySparkleEmblem(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "sparkle_breath")
    val scale by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Canvas(
        modifier = modifier
            .size(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        val c = center
        val r = size.minDimension / 2f

        val starPath = Path().apply {
            moveTo(c.x, c.y - r)
            quadraticTo(c.x, c.y, c.x + r, c.y)
            quadraticTo(c.x, c.y, c.x, c.y + r)
            quadraticTo(c.x, c.y, c.x - r, c.y)
            quadraticTo(c.x, c.y, c.x, c.y - r)
            close()
        }

        drawPath(path = starPath, color = RoxyPalette.PurePurple)

        // Crisp inner white star highlight
        val innerR = r * 0.42f
        val innerPath = Path().apply {
            moveTo(c.x, c.y - innerR)
            quadraticTo(c.x, c.y, c.x + innerR, c.y)
            quadraticTo(c.x, c.y, c.x, c.y + innerR)
            quadraticTo(c.x, c.y, c.x - innerR, c.y)
            quadraticTo(c.x, c.y, c.x, c.y - innerR)
            close()
        }
        drawPath(path = innerPath, color = RoxyPalette.PureWhite)
    }
}

@Composable
fun RoxyGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    fillColor: Color = RoxyPalette.SurfaceBlack,
    purpleOutline: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (purpleOutline) RoxyPalette.PurePurple else RoxyPalette.White16

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillColor)
            .drawWithContent {
                drawContent()
                val rPx = cornerRadius.toPx()
                drawRoundRect(
                    color = RoxyPalette.White06,
                    cornerRadius = CornerRadius(rPx, rPx),
                    size = Size(size.width, size.height * 0.30f)
                )
            }
            .border(width = 1.dp, color = borderColor, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

enum class RoxyButtonTone {
    BLACK,
    PURPLE,
    WHITE
}

@Composable
fun RoxyIconTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: RoxyButtonTone = RoxyButtonTone.BLACK,
    shape: Shape = CircleShape,
    size: Dp = 40.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tile_scale"
    )

    val bgColor = when {
        !enabled -> RoxyPalette.ElevatedBlack
        tone == RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        tone == RoxyButtonTone.PURPLE -> RoxyPalette.PurePurple
        else -> RoxyPalette.SurfaceBlack
    }

    val borderColor = when {
        !enabled -> RoxyPalette.White10
        tone == RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        tone == RoxyButtonTone.PURPLE -> RoxyPalette.BrightPurple
        else -> RoxyPalette.White16
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.40f
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun RoxyPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: RoxyButtonTone = RoxyButtonTone.BLACK,
    purpleBorder: Boolean = false,
    shape: Shape = RoundedCornerShape(50),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pill_scale"
    )

    val bg = when (tone) {
        RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        RoxyButtonTone.PURPLE -> RoxyPalette.PurePurple
        RoxyButtonTone.BLACK -> RoxyPalette.ElevatedBlack
    }

    val border = when {
        tone == RoxyButtonTone.WHITE -> RoxyPalette.PureWhite
        tone == RoxyButtonTone.PURPLE -> RoxyPalette.BrightPurple
        purpleBorder -> RoxyPalette.PurePurple
        else -> RoxyPalette.White16
    }

    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun RoxyThinkingIndicator(
    statusText: String,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "roxy_thinking")

    val bar1 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, delayMillis = 0, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b1"
    )
    val bar2 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, delayMillis = 150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b2"
    )
    val bar3 by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, delayMillis = 300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "b3"
    )

    val bars = listOf(bar1, bar2, bar3)
    val barColors = listOf(
        RoxyPalette.PureWhite,
        RoxyPalette.PurePurple,
        RoxyPalette.PureWhite
    )

    RoxyGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        fillColor = RoxyPalette.SurfaceBlack,
        purpleOutline = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(16.dp)
            ) {
                bars.forEachIndexed { idx, fraction ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((16f * fraction).dp)
                            .clip(CircleShape)
                            .background(barColors[idx])
                    )
                }
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = RoxyPalette.PureWhite
            )
        }
    }
}

@Composable
fun AttachmentPreviewChip(
    attachment: ChatAttachment,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = attachment.localPath) {
        value = if (attachment.isImage && attachment.localPath.isNotBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val file = File(attachment.localPath)
                    if (!file.exists()) return@withContext null
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        } else {
            null
        }
    }

    if (attachment.isImage) {
        Box(
            modifier = modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(RoxyPalette.ElevatedBlack)
                .border(1.dp, RoxyPalette.White16, RoundedCornerShape(14.dp))
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded,
                    contentDescription = attachment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "IMG",
                        fontSize = 10.sp,
                        color = RoxyPalette.White60
                    )
                }
            }

            if (onRemove != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(RoxyPalette.PureBlack)
                        .border(1.dp, RoxyPalette.PureWhite, CircleShape)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Удалить",
                        tint = RoxyPalette.PureWhite,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    } else {
        Row(
            modifier = modifier
                .height(44.dp)
                .widthIn(max = 210.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(RoxyPalette.PureBlack)
                .border(1.dp, RoxyPalette.White16, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = RoxyPalette.BrightPurple,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = RoxyPalette.PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (attachment.sizeBytes > 0L) {
                    Text(
                        text = formatFileSize(attachment.sizeBytes),
                        fontSize = 10.sp,
                        color = RoxyPalette.White60
                    )
                }
            }
            if (onRemove != null) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Удалить",
                    tint = RoxyPalette.White60,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onRemove)
                )
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes Б"
        bytes < 1024L * 1024L -> "${bytes / 1024L} КБ"
        else -> String.format("%.1f МБ", bytes / (1024f * 1024f))
    }
}
