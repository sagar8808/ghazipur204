package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanBright
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.RoyalPurple

@Composable
fun PixelResizerLogoMark(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(
                Brush.linearGradient(
                    colors = listOf(RoyalPurple, ElectricBlue, CyanBright)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val w = this.size.width
            val h = this.size.height
            val strokeW = w * 0.11f

            // Inner photo frame
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.22f, h * 0.22f),
                size = Size(w * 0.56f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
                style = Stroke(width = strokeW)
            )

            // Stylized mountain inside frame
            val mountain = Path().apply {
                moveTo(w * 0.30f, h * 0.68f)
                lineTo(w * 0.45f, h * 0.46f)
                lineTo(w * 0.56f, h * 0.60f)
                lineTo(w * 0.63f, h * 0.52f)
                lineTo(w * 0.72f, h * 0.68f)
            }
            drawPath(
                path = mountain,
                color = Color.White,
                style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Top-left & bottom-right resize brackets
            val bLen = w * 0.22f
            drawLine(Color(0xFFA5F3FC), Offset(0f, bLen), Offset(0f, 0f), strokeW, StrokeCap.Round)
            drawLine(Color(0xFFA5F3FC), Offset(0f, 0f), Offset(bLen, 0f), strokeW, StrokeCap.Round)

            drawLine(Color(0xFFA5F3FC), Offset(w, h - bLen), Offset(w, h), strokeW, StrokeCap.Round)
            drawLine(Color(0xFFA5F3FC), Offset(w - bLen, h), Offset(w, h), strokeW, StrokeCap.Round)
        }
    }
}

@Composable
fun BrandHeaderRow(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelResizerLogoMark(size = 38.dp)
        Spacer(modifier = Modifier.width(10.dp))
        androidx.compose.foundation.layout.Column {
            Text(
                text = "PIXEL RESIZER",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Resize. Compress. Optimize.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
fun GradientBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                Brush.horizontalGradient(
                    listOf(RoyalPurple.copy(alpha = 0.16f), ElectricBlue.copy(alpha = 0.16f))
                )
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
