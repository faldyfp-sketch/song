package id.pembersihhp.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import id.pembersihhp.song.MouthShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** Wajah Song: permukaan 3D sederhana yang digambar sebagai garis-garis hologram. */
@Composable
fun SongFace(mouth: () -> MouthShape, active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wajah")
    val turn by transition.animateFloat(
        -1f, 1f, infiniteRepeatable(tween(4_200), RepeatMode.Reverse), label = "toleh",
    )
    val time by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing)), label = "waktu",
    )
    Canvas(modifier) {
        val unit = size.minDimension / 2f
        val face = FaceGeometry(center, unit * 0.86f, yaw = turn * 0.20f)
        val strength = if (active) 1f else 0.7f
        drawCircle(
            Brush.radialGradient(
                listOf(NeonDeep.copy(alpha = 0.28f * strength), Color.Transparent), center, unit,
            ),
            unit,
        )
        wireframe(face, time, strength)
        features(face, mouth(), blink = blinkAt(time))
    }
}

private fun blinkAt(time: Float): Float =
    if (time in 0.90f..0.96f) 1f - abs(time - 0.93f) / 0.03f else 0f

/** Titik wajah: [theta] sudut kiri-kanan, [v] dari -1 (puncak) sampai 1 (dagu). */
private class FaceGeometry(val center: Offset, val height: Float, val yaw: Float) {
    private fun halfWidth(v: Float): Float {
        val oval = sqrt((1f - v * v).coerceAtLeast(0f))
        val jaw = if (v > 0.1f) 1f - 0.24f * (v - 0.1f) else 1f
        return 0.74f * oval * jaw
    }

    fun point(theta: Float, v: Float): Offset {
        val w = halfWidth(v)
        // Tonjolan hidung membuat garis melengkung keluar di tengah wajah.
        val nose = 0.17f * gauss(theta / 0.17f) * gauss((v - 0.16f) / 0.17f)
        val socket = -0.05f * (gauss((theta - 0.45f) / 0.2f) + gauss((theta + 0.45f) / 0.2f)) *
            gauss((v + 0.1f) / 0.1f)
        val radius = w + nose + socket
        val x = radius * sin(theta + yaw)
        val z = radius * cos(theta + yaw)
        return Offset(center.x + x * height, center.y + (v * 0.97f + z * 0.10f - 0.05f) * height)
    }

    private fun gauss(x: Float) = exp(-x * x)
}

private fun DrawScope.wireframe(face: FaceGeometry, time: Float, strength: Float) {
    val steps = 36
    val half = (PI / 2).toFloat()
    val beam = time * 2.4f - 1.2f

    // Garis mendatar, seperti pemindaian hologram.
    for (row in 1 until 34) {
        val v = -1f + row * 2f / 34f
        val near = exp(-((v - beam) / 0.10f).let { it * it })
        val path = Path()
        for (i in 0..steps) {
            val p = face.point(-half - face.yaw + i * PI.toFloat() / steps, v)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(
            path, Neon.copy(alpha = ((0.26f + 0.55f * near) * strength).coerceAtMost(1f)),
            style = Stroke((1f + near).dp.toPx()),
        )
    }
    // Garis tegak.
    for (column in 0..10) {
        val theta = -half - face.yaw + column * PI.toFloat() / 10f
        val path = Path()
        for (i in 0..steps) {
            val p = face.point(theta, -cos(i * PI.toFloat() / steps))
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        val edge = column == 0 || column == 10
        drawPath(
            path, (if (edge) Neon else NeonDeep).copy(alpha = (if (edge) 0.9f else 0.38f) * strength),
            style = Stroke((if (edge) 2.dp else 1.dp).toPx()),
        )
    }
}

private fun DrawScope.features(face: FaceGeometry, mouth: MouthShape, blink: Float) {
    for (side in listOf(-1f, 1f)) {
        // Alis
        glowCurve(face, Neon, 2.5f) { t ->
            Pair(side * (0.20f + 0.55f * t), -0.27f - 0.05f * sin(PI.toFloat() * t.coerceAtMost(0.8f)))
        }
        // Kelopak atas dan bawah
        val open = 0.065f * (1f - blink)
        val lid = { sign: Float ->
            { t: Float -> Pair(side * (0.22f + 0.46f * t), -0.11f + sign * open * sin(PI.toFloat() * t)) }
        }
        glowCurve(face, Color.White, 2f, lid(-1f))
        glowCurve(face, Neon, 1.5f, lid(1f))
        if (blink < 0.6f) {
            val pupil = face.point(side * 0.45f, -0.11f)
            drawCircle(Neon.copy(alpha = 0.3f), 9.dp.toPx(), pupil)
            drawCircle(Color.White, 3.5.dp.toPx(), pupil)
        }
    }
    // Hidung
    glowCurve(face, Neon, 1.5f) { t -> Pair(-0.16f + 0.32f * t, 0.27f + 0.035f * sin(PI.toFloat() * t)) }

    // Bibir mengikuti huruf yang sedang diucapkan.
    val halfWidth = 0.20f + 0.26f * mouth.width
    val gap = 0.13f * mouth.open
    val y = 0.50f
    val upper = { t: Float -> Pair(-halfWidth + 2 * halfWidth * t, y - gap * 0.4f * sin(PI.toFloat() * t)) }
    val lower = { t: Float -> Pair(-halfWidth + 2 * halfWidth * t, y + gap * sin(PI.toFloat() * t)) }
    val inside = Path()
    for (i in 0..CURVE_STEPS) {
        val (a, b) = upper(i / CURVE_STEPS.toFloat())
        face.point(a, b).let { if (i == 0) inside.moveTo(it.x, it.y) else inside.lineTo(it.x, it.y) }
    }
    for (i in CURVE_STEPS downTo 0) {
        val (a, b) = lower(i / CURVE_STEPS.toFloat())
        face.point(a, b).let { inside.lineTo(it.x, it.y) }
    }
    inside.close()
    drawPath(inside, Color(0xFF01060D))
    glowCurve(face, Color.White, 2f, upper)
    glowCurve(face, Color.White, 2f, lower)
    glowCurve(face, Neon, 1.5f) { t ->
        val (a, b) = lower(t)
        Pair(a * 0.8f, b + 0.055f * sin(PI.toFloat() * t))
    }
}

private const val CURVE_STEPS = 16

private fun DrawScope.glowCurve(
    face: FaceGeometry,
    color: Color,
    width: Float,
    at: (Float) -> Pair<Float, Float>,
) {
    val path = Path()
    for (i in 0..CURVE_STEPS) {
        val (theta, v) = at(i / CURVE_STEPS.toFloat())
        val p = face.point(theta, v)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    fun stroke(w: Float) = Stroke(w.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(path, Neon.copy(alpha = 0.22f), style = stroke(width * 3.5f))
    drawPath(path, color, style = stroke(width))
}