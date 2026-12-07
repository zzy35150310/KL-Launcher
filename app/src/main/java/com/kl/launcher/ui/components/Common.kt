package com.kl.launcher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kl.launcher.ui.theme.CreeperGreen
import com.kl.launcher.ui.theme.DeepBg
import com.kl.launcher.ui.theme.Diamond
import com.kl.launcher.ui.theme.Gold
import com.kl.launcher.ui.theme.OutlineDim
import com.kl.launcher.ui.theme.Redstone
import com.kl.launcher.ui.theme.Surface1
import com.kl.launcher.ui.theme.Surface2
import com.kl.launcher.ui.theme.TextDim
import com.kl.launcher.ui.theme.TextPrimary
import com.kl.launcher.ui.theme.TextSecondary

@Composable
fun MinecraftBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(DeepBg, Color(0xFF0E1710), DeepBg)
            )
        )
        val cell = size.width / 9f
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = 0f
            var col = 0
            while (x < size.width) {
                if ((row + col) % 5 == 0) {
                    drawRect(
                        color = Color(0xFF1E3324).copy(alpha = 0.35f),
                        topLeft = Offset(x + cell * 0.18f, y + cell * 0.18f),
                        size = Size(cell * 0.64f, cell * 0.64f)
                    )
                }
                x += cell
                col++
            }
            y += cell
            row++
        }
    }
}

@Composable
fun CreeperLogo(size: Int = 56, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1F3A26))
            .border(1.dp, CreeperGreen.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(size.dp / 7f)) {
            val s = this.size.width / 8f
            val green = CreeperGreen
            val dark = Color(0xFF0E1B12)
            // 像素风格苦力怕脸
            drawRect(green)
            fun px(x: Int, y: Int, color: Color) = drawRect(
                color,
                topLeft = Offset(x * s, y * s),
                size = Size(s, s)
            )
            px(1, 1, dark); px(2, 1, dark)
            px(5, 1, dark); px(6, 1, dark)
            px(1, 2, dark); px(2, 2, dark)
            px(5, 2, dark); px(6, 2, dark)
            px(3, 3, dark); px(4, 3, dark)
            px(3, 4, dark); px(4, 4, dark)
            px(3, 5, dark); px(4, 5, dark)
            px(2, 5, dark); px(5, 5, dark)
            px(2, 6, dark); px(5, 6, dark)
            px(3, 6, dark); px(4, 6, dark)
        }
    }
}

@Composable
fun BlockCard(
    modifier: Modifier = Modifier,
    accent: Color = CreeperGreen,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, OutlineDim, RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        color = Surface1,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.15f))))
            )
            Column(Modifier.padding(14.dp)) { content() }
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(width = 4.dp, height = 16.dp)
                .background(CreeperGreen)
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextDim)
            }
        }
        action?.invoke()
    }
}

@Composable
fun StatusPill(text: String, color: Color = CreeperGreen, filled: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (filled) color else color.copy(alpha = 0.12f),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (filled) DeepBg else color
        )
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = TextSecondary) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextDim)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 12.dp)
        )
    }
}

@Composable
fun EmptyState(title: String, desc: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CreeperLogo(48)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Text(
            desc,
            style = MaterialTheme.typography.bodyMedium,
            color = TextDim,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
fun LocalImage(path: String?, size: Int = 48, modifier: Modifier = Modifier) {
    val bitmap = remember(path) {
        path?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
    }
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier
                .size(size.dp)
                .clip(RoundedCornerShape(6.dp))
        )
    } else {
        Box(
            modifier
                .size(size.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Surface2)
                .border(1.dp, OutlineDim, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("KL", color = CreeperGreen, fontWeight = FontWeight.Black, fontSize = (size / 3).sp)
        }
    }
}

@Composable
fun RiskNote(text: String, color: Color = Gold) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
            .padding(10.dp)
    ) {
        Text("!", color = color, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text("←", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(6.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextDim)
        }
        actions?.invoke()
    }
}

val ErrorRed = Redstone
val InfoBlue = Diamond
