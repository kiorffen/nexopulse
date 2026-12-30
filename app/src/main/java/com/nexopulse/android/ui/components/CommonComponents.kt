package com.nexopulse.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexopulse.android.data.model.CpuCoreInfo
import com.nexopulse.android.ui.theme.NexoTheme
import java.util.Locale

/** 等宽数字样式（防止实时跳动时宽度抖动） */
fun monoStyle(
    size: Int = 12,
    weight: FontWeight = FontWeight.Normal,
    color: Color
): TextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = size.sp,
    fontWeight = weight,
    color = color,
    fontFeatureSettings = "tnum"
)

/**
 * 哑光圆角容器卡片
 */
@Composable
fun NexoCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val c = NexoTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceBg)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

/**
 * 哑光几何 Logo（对齐 NexoGrip / NexoSpeed 家族视觉：双色脉冲折轨 + 方角锚点，跟随主题实时变色）
 */
@Composable
fun NexoLogoMark(modifier: Modifier = Modifier.size(26.dp)) {
    val c = NexoTheme.colors
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(c.logoTile)
            .border(1.dp, c.logoBorder, RoundedCornerShape(7.dp))
    ) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.088f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // 完整折轨（冷白主色）
        val fullLine = Path().apply {
            moveTo(w * 0.16f, h * 0.54f)
            lineTo(w * 0.30f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.28f)
            lineTo(w * 0.52f, h * 0.72f)
            lineTo(w * 0.63f, h * 0.42f)
            lineTo(w * 0.71f, h * 0.54f)
            lineTo(w * 0.84f, h * 0.54f)
        }
        drawPath(path = fullLine, color = c.logoPrimary, style = stroke)
        // 前半强调段（主题主色）
        val accentLine = Path().apply {
            moveTo(w * 0.16f, h * 0.54f)
            lineTo(w * 0.30f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.28f)
            lineTo(w * 0.52f, h * 0.72f)
        }
        drawPath(path = accentLine, color = c.logoAccent, style = stroke)
        // 两个哑光方角锚点（呼应 NexoSpeed / NexoGrip）
        val dotSize = w * 0.105f
        val dotRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f, w * 0.03f)
        drawRoundRect(
            color = c.logoMuted,
            topLeft = Offset(w * 0.17f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(dotSize, dotSize),
            cornerRadius = dotRadius
        )
        drawRoundRect(
            color = c.logoMuted,
            topLeft = Offset(w * 0.72f, h * 0.72f),
            size = androidx.compose.ui.geometry.Size(dotSize, dotSize),
            cornerRadius = dotRadius
        )
    }
}

/**
 * 实时折线面积图
 */
@Composable
fun SparklineChart(
    data: List<Float>,
    color: Color,
    modifier: Modifier = Modifier.fillMaxWidth().height(56.dp),
    fixedMax: Float? = null,
    fillAlpha: Float = 0.16f
) {
    val safeData = if (data.size < 2) listOf(0f, 0f) else data
    val maxVal = (fixedMax ?: (safeData.maxOrNull() ?: 1f) * 1.2f).coerceAtLeast(1f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topPad = 4.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val usableH = (h - topPad - bottomPad).coerceAtLeast(1f)

        val linePath = Path()
        val areaPath = Path()
        val step = w / (safeData.size - 1).coerceAtLeast(1)

        var lastPt = Offset.Zero
        safeData.forEachIndexed { idx, v ->
            val x = idx * step
            val y = h - bottomPad - (v.coerceIn(0f, maxVal) / maxVal) * usableH
            val pt = Offset(x, y)
            if (idx == 0) {
                linePath.moveTo(x, y)
                areaPath.moveTo(x, h)
                areaPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                areaPath.lineTo(x, y)
            }
            lastPt = pt
        }
        areaPath.lineTo(w, h)
        areaPath.close()

        drawPath(path = areaPath, color = color.copy(alpha = fillAlpha))
        drawPath(
            path = linePath,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(color = color, radius = 3.dp.toPx(), center = lastPt)
    }
}

/**
 * 多核负载柱状条
 */
@Composable
fun CoreBarGrid(cores: List<CpuCoreInfo>) {
    val c = NexoTheme.colors
    if (cores.isEmpty()) return
    val visibleCores = cores.take(8)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        visibleCores.forEach { core ->
            val barColor = when {
                core.loadPercent >= 75f -> c.amber
                else -> c.accent
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.barTrack),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val frac = (core.loadPercent / 100f).coerceIn(0.08f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(frac)
                            .clip(RoundedCornerShape(4.dp))
                            .background(barColor)
                    )
                }
                Text(
                    text = "C${core.index}",
                    style = monoStyle(size = 10, color = c.textMuted)
                )
            }
        }
    }
}

/**
 * 分段占比进度条
 */
@Composable
fun SegmentedBar(
    segments: List<Pair<Float, Color>>,
    height: Dp = 10.dp
) {
    val c = NexoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(c.barTrack),
        horizontalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        var sum = 0f
        segments.forEach { (frac, col) ->
            val safe = frac.coerceIn(0f, (1f - sum).coerceAtLeast(0f))
            if (safe > 0.005f) {
                sum += safe
                Box(
                    modifier = Modifier
                        .weight(safe)
                        .fillMaxHeight()
                        .background(col)
                )
            }
        }
        val remain = (1f - sum).coerceAtLeast(0f)
        if (remain > 0.005f) {
            Box(modifier = Modifier.weight(remain).fillMaxHeight())
        }
    }
}

/**
 * 紧凑语义微章
 */
@Composable
fun NexoBadge(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, style = monoStyle(size = 10, weight = FontWeight.Medium, color = fg))
    }
}

/**
 * 键值对信息行
 */
@Composable
fun KvRow(label: String, value: String, valueColor: Color = NexoTheme.colors.textPrimary) {
    val c = NexoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, color = c.textMuted, maxLines = 1)
        Text(
            text = value,
            style = monoStyle(size = 12, weight = FontWeight.Medium, color = valueColor),
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 16.dp)
        )
    }
}

/** 字节格式化工具 */
fun formatBytes(bytes: Long): String {
    val b = bytes.coerceAtLeast(0L).toDouble()
    return when {
        b >= 1024.0 * 1024.0 * 1024.0 -> String.format(Locale.US, "%.2f GB", b / (1024.0 * 1024.0 * 1024.0))
        b >= 1024.0 * 1024.0 -> String.format(Locale.US, "%.1f MB", b / (1024.0 * 1024.0))
        b >= 1024.0 -> String.format(Locale.US, "%.0f KB", b / 1024.0)
        else -> "${bytes.coerceAtLeast(0L)} B"
    }
}

fun formatRate(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

fun formatKbToMb(kb: Long): String = when {
    kb >= 1024L * 1024L -> String.format(Locale.US, "%.2fG", kb / (1024.0 * 1024.0))
    kb >= 1024L -> String.format(Locale.US, "%.0fM", kb / 1024.0)
    else -> "${kb}K"
}
