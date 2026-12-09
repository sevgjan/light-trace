package io.github.sevgjan.trace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput

/**
 * The writing square: a dashed cross like a practice sheet, the grey guide (when shown), the strokes
 * already written in white, and the ink you're drawing now. Coordinates are a 1000 x 1000 box.
 */
@Composable
fun Pad(
    glyph: Glyph,
    done: Int,
    guide: Boolean,
    hint: Int?,
    animate: Float?,
    onStroke: (List<Pt>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var ink by remember { mutableStateOf<List<Pt>>(emptyList()) }
    Canvas(
        modifier.aspectRatio(1f).pointerInput(glyph.char) {
            awaitEachGesture {
                val d = awaitFirstDown()
                val k = 1000f / size.width
                var pts = listOf(Pt(d.position.x * k, d.position.y * k))
                ink = pts
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == d.id } ?: break
                    pts = pts + Pt((ch.position.x * k).coerceIn(0f, 1000f), (ch.position.y * k).coerceIn(0f, 1000f))
                    ink = pts
                    ch.consume()
                    if (!ch.pressed) break
                }
                onStroke(pts)
                ink = emptyList()
            }
        },
    ) {
        val k = size.width / 1000f
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 12f))
        drawRect(Color(0xFF2A2A2A), style = Stroke(2f))
        drawLine(Color(0xFF222222), Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 2f, pathEffect = dash)
        drawLine(Color(0xFF222222), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f, pathEffect = dash)
        val w = 64f * k
        if (animate != null) {
            // Watching: strokes appear one after another, each drawn from its start.
            val total = glyph.strokes.size
            glyph.strokes.forEachIndexed { i, s -> stroke(s, k, w, Color(0xFF2E2E2E), 1f) }
            glyph.strokes.forEachIndexed { i, s -> val f = (animate * total - i).coerceIn(0f, 1f); if (f > 0) stroke(s, k, w, Color.White, f) }
        } else {
            if (guide) glyph.strokes.forEachIndexed { i, s -> if (i >= done) stroke(s, k, w, Color(0xFF353535), 1f) }
            hint?.let { i -> glyph.strokes.getOrNull(i)?.let { s -> stroke(s, k, w, Color(0xFF777777), 1f); drawCircle(Color.White, w * 0.42f, Offset(s.first().x * k, s.first().y * k)) } }
            for (i in 0 until done.coerceAtMost(glyph.strokes.size)) stroke(glyph.strokes[i], k, w, Color.White, 1f)
        }
        if (ink.size > 1) stroke(ink, k, 44f * k, Color.White, 1f)
        else if (ink.size == 1) drawCircle(Color.White, 22f * k, Offset(ink[0].x * k, ink[0].y * k))
    }
}

private fun DrawScope.stroke(s: List<Pt>, k: Float, w: Float, c: Color, fraction: Float) {
    val n = (s.size * fraction).toInt().coerceIn(1, s.size)
    if (n == 1 || Matcher.length(s) < 60f) { drawCircle(c, w * 0.55f, Offset(s[0].x * k, s[0].y * k)); return }
    val p = Path()
    for (j in 0 until n) { val x = s[j].x * k; val y = s[j].y * k; if (j == 0) p.moveTo(x, y) else p.lineTo(x, y) }
    drawPath(p, c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
