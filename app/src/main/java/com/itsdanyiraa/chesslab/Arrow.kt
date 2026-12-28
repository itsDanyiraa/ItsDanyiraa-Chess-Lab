package com.itsdanyiraa.chesslab

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
    val tints = listOf(1f, 0.7f, 0.5f).map { Color(0xFF6A1FD8).copy(alpha = it) }
    val widths = listOf(0.15f, 0.12f, 0.10f)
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
    }
}
