package com.itsdanyiraa.chesslab

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.github.bhlangonijr.chesslib.Square

/** Moves are best first. Draws only, so touches pass through to the board. */
@Composable
fun ArrowCanvas(moves: List<String>, turned: Boolean, modifier: Modifier) = Canvas(modifier) {
    val c = size.width / 8
    fun centre(name: String): Offset {
        val sq = Square.valueOf(name.uppercase())
        val file = sq.ordinal % 8
        val rank = sq.ordinal / 8
        return Offset(((if (turned) 7 - file else file) + 0.5f) * c, ((if (turned) rank else 7 - rank) + 0.5f) * c)
    }
    val tints = listOf(Color(0xE06A1FD8), Color(0xB89B6BFF), Color(0xA8D6C2FF))
    val widths = listOf(0.17f, 0.11f, 0.07f)
    val digits = android.graphics.Paint().apply {
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = c * 0.24f
        isFakeBoldText = true
        color = Color.White.toArgb()
    }
    // Weakest first, so the best move ends up on top.
    for (i in moves.indices.reversed()) {
        if (i > 2) continue
        val start = centre(moves[i].substring(0, 2))
        val end = centre(moves[i].substring(2, 4))
        val width = c * widths[i]
        val unit = (end - start) / (end - start).getDistance()
        val side = Offset(-unit.y, unit.x)
        drawLine(tints[i], start, end, width, StrokeCap.Round)
        listOf(side, -side).forEach {
            drawLine(tints[i], end, end - unit * (c * 0.34f) + it * (c * 0.24f), width, StrokeCap.Round)
        }
        if (moves.size > 1) {
            val badge = start + (end - start) * 0.6f
            drawCircle(Color(0xFF3B1470), c * 0.16f, badge)
            drawContext.canvas.nativeCanvas.drawText("${i + 1}", badge.x, badge.y + c * 0.085f, digits)
        }
    }
}
