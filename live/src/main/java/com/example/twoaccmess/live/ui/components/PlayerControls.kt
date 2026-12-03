package com.example.twoaccmess.live.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/** Bộ icon vector vẽ trực tiếp bằng Canvas — không phụ thuộc material-icons-extended. */
enum class ControlIcon {
    EXPAND,
    COLLAPSE,
    RELOAD,
    CLOSE,
    PLAY,
    PAUSE,
    SOUND_ON,
    SOUND_MUTED,
    BACK,
    SETTINGS,
    ADD,
    SAVE,
    GRID,
    WEB,
    CHECK,
}

@Composable
fun Glyph(
    icon: ControlIcon,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(18.dp)) {
        val scale = size.minDimension / 24f
        val stroke = 1.9f * scale

        fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
            drawLine(
                color = tint,
                start = Offset(x1 * scale, y1 * scale),
                end = Offset(x2 * scale, y2 * scale),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }

        fun polygon(points: List<Pair<Float, Float>>) {
            val path = Path().apply {
                points.forEachIndexed { index, (x, y) ->
                    if (index == 0) moveTo(x * scale, y * scale) else lineTo(x * scale, y * scale)
                }
                close()
            }
            drawPath(path, tint)
        }

        fun ring(cx: Float, cy: Float, radius: Float, startAngle: Float = 0f, sweepAngle: Float = 360f) {
            drawArc(
                color = tint,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset((cx - radius) * scale, (cy - radius) * scale),
                size = Size(radius * 2 * scale, radius * 2 * scale),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }

        fun rect(x: Float, y: Float, w: Float, h: Float) {
            drawRect(
                color = tint,
                topLeft = Offset(x * scale, y * scale),
                size = Size(w * scale, h * scale),
            )
        }

        when (icon) {
            ControlIcon.EXPAND -> {
                line(4f, 9f, 4f, 4f); line(4f, 4f, 9f, 4f)
                line(15f, 4f, 20f, 4f); line(20f, 4f, 20f, 9f)
                line(20f, 15f, 20f, 20f); line(20f, 20f, 15f, 20f)
                line(9f, 20f, 4f, 20f); line(4f, 20f, 4f, 15f)
            }

            ControlIcon.COLLAPSE -> {
                line(4f, 4f, 9f, 9f); line(9f, 4f, 9f, 9f); line(4f, 9f, 9f, 9f)
                line(20f, 4f, 15f, 9f); line(15f, 4f, 15f, 9f); line(20f, 9f, 15f, 9f)
                line(20f, 20f, 15f, 15f); line(15f, 20f, 15f, 15f); line(20f, 15f, 15f, 15f)
                line(4f, 20f, 9f, 15f); line(9f, 20f, 9f, 15f); line(4f, 15f, 9f, 15f)
            }

            ControlIcon.RELOAD -> {
                ring(12f, 12f, 7f, startAngle = -55f, sweepAngle = 285f)
                polygon(listOf(16f to 3f, 20.5f to 8.5f, 13.5f to 8.5f))
            }

            ControlIcon.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(18f, 6f, 6f, 18f)
            }

            ControlIcon.PLAY -> polygon(
                listOf(8f to 5f, 19f to 12f, 8f to 19f),
            )

            ControlIcon.PAUSE -> {
                rect(7f, 5f, 3.6f, 14f)
                rect(13.4f, 5f, 3.6f, 14f)
            }

            ControlIcon.SOUND_ON -> {
                polygon(listOf(3f to 9f, 7f to 9f, 12f to 5f, 12f to 19f, 7f to 15f, 3f to 15f))
                ring(12f, 12f, 5f, startAngle = -50f, sweepAngle = 100f)
                ring(12f, 12f, 8f, startAngle = -45f, sweepAngle = 90f)
            }

            ControlIcon.SOUND_MUTED -> {
                polygon(listOf(3f to 9f, 7f to 9f, 12f to 5f, 12f to 19f, 7f to 15f, 3f to 15f))
                line(15f, 9f, 21f, 15f)
                line(21f, 9f, 15f, 15f)
            }

            ControlIcon.BACK -> {
                line(15f, 5f, 8f, 12f)
                line(8f, 12f, 15f, 19f)
            }

            ControlIcon.SETTINGS -> {
                ring(12f, 12f, 4.2f)
                for (step in 0 until 8) {
                    val angle = Math.toRadians((step * 45).toDouble())
                    val inner = 6.6f
                    val outer = 9f
                    line(
                        12f + (cos(angle) * inner).toFloat(),
                        12f + (sin(angle) * inner).toFloat(),
                        12f + (cos(angle) * outer).toFloat(),
                        12f + (sin(angle) * outer).toFloat(),
                    )
                }
            }

            ControlIcon.ADD -> {
                line(12f, 5f, 12f, 19f)
                line(5f, 12f, 19f, 12f)
            }

            ControlIcon.SAVE -> {
                line(12f, 4f, 12f, 15f)
                line(8f, 11f, 12f, 15f)
                line(16f, 11f, 12f, 15f)
                line(5f, 19f, 19f, 19f)
            }

            ControlIcon.GRID -> {
                rect(4f, 4f, 6.5f, 6.5f)
                rect(13.5f, 4f, 6.5f, 6.5f)
                rect(4f, 13.5f, 6.5f, 6.5f)
                rect(13.5f, 13.5f, 6.5f, 6.5f)
            }

            ControlIcon.WEB -> {
                ring(12f, 12f, 8f)
                line(4f, 12f, 20f, 12f)
                ring(12f, 12f, 4f)
            }

            ControlIcon.CHECK -> {
                line(5f, 12.5f, 10f, 17.5f)
                line(10f, 17.5f, 19f, 6.5f)
            }
        }
    }
}

@Composable
fun GlyphButton(
    icon: ControlIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    background: Color = Color.Black.copy(alpha = 0.55f),
    size: Dp = 30.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
            .clickable(enabled = enabled, onClickLabel = contentDescription, onClick = onClick)
            .padding(size * 0.23f),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(
            icon = icon,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 10.sp,
            maxLines = 1,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun NumberBadge(
    number: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.Black.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = number.toString(),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
