package com.itsdanyiraa.chesslab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.github.bhlangonijr.chesslib.Square

/** Arrows are "e2e4"; circles are "e4". With onMark set it takes all touches, so pieces cannot move. */
@Composable
fun MarkLayer(marks: List<String>, turned: Boolean, color: Color, modifier: Modifier, onMark: ((String) -> Unit)? = null) {
    fun name(p: Offset, width: Int): String {
        val x = (p.x * 8 / width).toInt().coerceIn(0, 7)
        val y = (p.y * 8 / width).toInt().coerceIn(0, 7)
        return "${'a' + if (turned) 7 - x else x}${if (turned) y + 1 else 8 - y}"
    }
    val touch = if (onMark == null) Modifier else Modifier
        .pointerInput(turned) { detectTapGestures { onMark(name(it, size.width)) } }
        .pointerInput(turned) {
            var from = Offset.Zero
            var to = Offset.Zero
            detectDragGestures(
                onDragStart = { from = it; to = it },
                onDrag = { change, _ -> change.consume(); to = change.position },
                onDragEnd = {
                    val a = name(from, size.width)
                    val b = name(to, size.width)
                    onMark(if (a == b) a else a + b)
                })
        }
    Canvas(modifier.then(touch)) {
        val c = size.width / 8
        fun centre(s: String): Offset {
            val file = s[0] - 'a'
            val rank = s[1] - '1'
            return Offset(((if (turned) 7 - file else file) + 0.5f) * c, ((if (turned) rank else 7 - rank) + 0.5f) * c)
        }
        marks.forEach { mark ->
            val start = centre(mark.take(2))
            if (mark.length == 2) drawCircle(color, c * 0.45f, start, style = Stroke(c * 0.08f))
            else {
                val end = centre(mark.substring(2, 4))
                val unit = (end - start) / (end - start).getDistance()
                val side = Offset(-unit.y, unit.x)
                drawLine(color, start, end, c * 0.11f, StrokeCap.Round)
                listOf(side, -side).forEach {
                    drawLine(color, end, end - unit * (c * 0.3f) + it * (c * 0.22f), c * 0.11f, StrokeCap.Round)
                }
            }
        }
    }
}
