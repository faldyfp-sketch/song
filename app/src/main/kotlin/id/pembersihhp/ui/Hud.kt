package id.pembersihhp.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import id.pembersihhp.scan.RiskLevel
import id.pembersihhp.scan.ScannedApp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val Neon = Color(0xFF00D9FF)
val NeonDeep = Color(0xFF0A84FF)
val Danger = Color(0xFFFF4D6A)
val Caution = Color(0xFFFFB627)
private val Ink = Color(0xFF01060D)
private val Panel = Color(0xFF061522)

val HudShape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)

private val HudColors = darkColorScheme(
    primary = Neon,
    onPrimary = Ink,
    secondary = NeonDeep,
    secondaryContainer = Color(0xFF0B3A55),
    onSecondaryContainer = Color(0xFFD5F3FF),
    background = Ink,
    onBackground = Color(0xFFD5F3FF),
    surface = Ink,
    onSurface = Color(0xFFD5F3FF),
    onSurfaceVariant = Color(0xFF8DB9CC),
    outline = Color(0xFF1B6E8C),
    error = Danger,
)

@Composable
fun HudTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = HudColors) {
        // Latar digambar sendiri, bukan oleh Surface, jadi warna teks bawaan harus diatur di sini.
        CompositionLocalProvider(
            LocalContentColor provides HudColors.onBackground,
            content = content,
        )
    }

fun levelColor(level: RiskLevel): Color = when (level) {
    RiskLevel.SUSPICIOUS -> Danger
    RiskLevel.CHECK -> Caution
    RiskLevel.SAFE -> Neon
}

/** Latar hitam dengan garis kisi tipis. */
fun Modifier.hudBackground(): Modifier = background(Ink).drawBehind {
    val step = 32.dp.toPx()
    val line = Neon.copy(alpha = 0.045f)
    var x = 0f
    while (x < size.width) {
        drawLine(line, Offset(x, 0f), Offset(x, size.height))
        x += step
    }
    var y = 0f
    while (y < size.height) {
        drawLine(line, Offset(0f, y), Offset(size.width, y))
        y += step
    }
}

/** Panel gelap dengan siku bercahaya di dua sudut. */
fun Modifier.hudPanel(color: Color = Neon): Modifier = background(Panel, HudShape).drawBehind {
    val arm = 22.dp.toPx()
    val cut = 12.dp.toPx()
    val w = size.width
    val h = size.height
    val faint = color.copy(alpha = 0.25f)
    val thin = 1.dp.toPx()
    drawLine(faint, Offset(cut, 0f), Offset(w, 0f), thin)
    drawLine(faint, Offset(w, 0f), Offset(w, h - cut), thin)
    drawLine(faint, Offset(w - cut, h), Offset(0f, h), thin)
    drawLine(faint, Offset(0f, h), Offset(0f, cut), thin)
    fun corner(a: Offset, b: Offset) {
        drawLine(color.copy(alpha = 0.25f), a, b, 6.dp.toPx(), StrokeCap.Round)
        drawLine(color, a, b, 2.dp.toPx(), StrokeCap.Round)
    }
    corner(Offset(0f, cut), Offset(cut, 0f))
    corner(Offset(cut, 0f), Offset(cut + arm, 0f))
    corner(Offset(0f, cut), Offset(0f, cut + arm))
    corner(Offset(w, h - cut), Offset(w - cut, h))
    corner(Offset(w - cut, h), Offset(w - cut - arm, h))
    corner(Offset(w, h - cut), Offset(w, h - cut - arm))
}

/**
 * Lingkaran radar. [progress] null berarti siaga.
 * Setiap titik pada radar mewakili satu aplikasi yang ditandai.
 */
@Composable
fun Reactor(
    progress: Float?,
    flagged: List<ScannedApp>,
    modifier: Modifier = Modifier,
    color: Color = Neon,
    content: @Composable BoxScope.() -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "reaktor")
    val spin by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(if (progress == null) 14_000 else 6_000, easing = LinearEasing)),
        label = "putaran",
    )
    val sweep by transition.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(2_600, easing = LinearEasing)),
        label = "sapuan",
    )
    val pulse by transition.animateFloat(
        0.45f, 1f,
        infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "denyut",
    )

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(
                Brush.radialGradient(
                    0f to color.copy(alpha = 0.22f * pulse),
                    0.7f to NeonDeep.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                ),
                radius,
            )
            ticks(radius * 0.97f, progress ?: 0f, color)

            glowArc(radius * 0.87f, 0f, 360f, color.copy(alpha = 0.18f), 1.dp.toPx(), glow = false)
            if (progress != null) {
                glowArc(radius * 0.87f, -90f, 360f * progress, color, 5.dp.toPx())
            }
            rotate(spin) {
                repeat(3) { glowArc(radius * 0.78f, it * 120f, 70f, color, 2.dp.toPx()) }
            }
            rotate(-spin) {
                repeat(4) {
                    glowArc(radius * 0.72f, it * 90f, 35f, NeonDeep, 3.dp.toPx(), glow = false)
                }
            }

            val radar = radius * 0.67f
            drawCircle(color.copy(alpha = 0.3f), radar, style = Stroke(1.dp.toPx()))
            drawCircle(color.copy(alpha = 0.15f), radar * 0.62f, style = Stroke(1.dp.toPx()))
            if (progress != null) {
                rotate(sweep) {
                    drawCircle(
                        Brush.sweepGradient(
                            0f to Color.Transparent,
                            0.75f to Color.Transparent,
                            1f to color.copy(alpha = 0.45f),
                            center = center,
                        ),
                        radar,
                    )
                }
            }
            flagged.forEach { blip(it, radar, pulse) }
        }
        content()
    }
}

private fun DrawScope.pointAt(radius: Float, degrees: Float): Offset {
    val rad = degrees * PI.toFloat() / 180f
    return Offset(center.x + radius * cos(rad), center.y + radius * sin(rad))
}

private fun DrawScope.ticks(radius: Float, progress: Float, color: Color) {
    val count = 72
    repeat(count) { i ->
        val lit = i < progress * count
        val length = (if (i % 6 == 0) 9.dp else 5.dp).toPx()
        val angle = i * 360f / count - 90f
        drawLine(
            color.copy(alpha = if (lit) 1f else 0.28f),
            pointAt(radius - length, angle),
            pointAt(radius, angle),
            (if (lit) 2.dp else 1.dp).toPx(),
        )
    }
}

private fun DrawScope.glowArc(
    radius: Float,
    start: Float,
    sweep: Float,
    color: Color,
    width: Float,
    glow: Boolean = true,
) {
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2, radius * 2)
    fun arc(c: Color, w: Float) =
        drawArc(c, start, sweep, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
    if (glow) {
        arc(color.copy(alpha = 0.10f), width * 4f)
        arc(color.copy(alpha = 0.25f), width * 2.2f)
    }
    arc(color, width)
}

private fun DrawScope.blip(app: ScannedApp, radar: Float, pulse: Float) {
    // Posisi tetap per aplikasi, di luar area teks tengah.
    val hash = app.facts.packageName.hashCode()
    val at = pointAt(radar * (0.72f + Math.floorMod(hash / 360, 20) / 100f), Math.floorMod(hash, 360).toFloat())
    val color = levelColor(app.risk.level)
    drawCircle(color.copy(alpha = 0.3f * pulse), 11.dp.toPx() * pulse, at)
    drawCircle(color, 4.dp.toPx(), at)
}