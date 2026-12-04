package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalChatNovaColors
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun ChatNovaLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val colors = LocalChatNovaColors.current
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h * 0.47f
        val r = w * 0.41f

        // Subtle emerald glow halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.accent.copy(alpha = 0.25f), Color.Transparent),
                center = Offset(cx, cy),
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = Offset(cx, cy)
        )

        // Outer futuristic speech bubble ring
        val bubblePath = Path().apply {
            moveTo(cx, cy - r)
            cubicTo(cx + r * 0.58f, cy - r, cx + r, cy - r * 0.56f, cx + r, cy)
            cubicTo(cx + r, cy + r * 0.56f, cx + r * 0.58f, cy + r, cx, cy + r)
            cubicTo(cx - r * 0.22f, cy + r, cx - r * 0.42f, cy + r * 0.93f, cx - r * 0.58f, cy + r * 0.80f)
            lineTo(cx - r * 0.96f, cy + r * 0.98f)
            lineTo(cx - r * 0.80f, cy + r * 0.56f)
            cubicTo(cx - r * 0.93f, cy + r * 0.40f, cx - r, cy + r * 0.21f, cx - r, cy)
            cubicTo(cx - r, cy - r * 0.56f, cx - r * 0.58f, cy - r, cx, cy - r)
            close()
        }
        drawPath(
            path = bubblePath,
            color = colors.accent,
            style = Stroke(width = w * 0.115f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Inner check/nova spark
        val checkPath = Path().apply {
            moveTo(cx - r * 0.36f, cy + r * 0.02f)
            lineTo(cx - r * 0.08f, cy + r * 0.30f)
            lineTo(cx + r * 0.40f, cy - r * 0.24f)
        }
        drawPath(
            path = checkPath,
            color = colors.accent,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ChatNovaBrandHeader(
    modifier: Modifier = Modifier,
    logoSize: Dp = 32.dp,
    fontSizeSp: Float = 22f
) {
    val colors = LocalChatNovaColors.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChatNovaLogoMark(size = logoSize)
        Spacer(Modifier.width(10.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) {
                    append("Chat")
                }
                withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) {
                    append("Nova")
                }
            },
            fontFamily = SpaceGroteskFontFamily,
            fontSize = fontSizeSp.sp,
            style = MaterialTheme.typography.titleLarge
        )
    }
}
