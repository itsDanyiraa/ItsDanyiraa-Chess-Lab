package com.itsdanyiraa.chesslab

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.github.bhlangonijr.chesslib.Square

/** Draws only, so touches pass through to the board underneath. */
@Composable
fun ArrowCanvas(uci: String, turned: Boolean, modifier: Modifier) = Canvas(modifier) {
    val c = size.width / 8
    fun centre(name: String): Offset {
        val sq = Square.valueOf(name.uppercase())
        val file = sq.ordinal % 8
        val rank = sq.ordinal / 8
        return Offset(((if (turned) 7 - file else file) + 0.5f) * c, ((if (turned) rank else 7 - rank) + 0.5f) * c)
    }
    val start = centre(uci.substring(0, 2))
    val end = centre(uci.substring(2, 4))
    val tint = Color(0xD09B4DFF)
    listOf(start, end).forEach { drawRect(tint, it - Offset(c / 2, c / 2), Size(c, c), style = Stroke(c * 0.08f)) }
    val unit = (end - start) / (end - start).getDistance()
    val side = Offset(-unit.y, unit.x)
    drawLine(tint, start, end, c * 0.14f, StrokeCap.Round)
    listOf(side, -side).forEach {
        drawLine(tint, end, end - unit * (c * 0.38f) + it * (c * 0.27f), c * 0.14f, StrokeCap.Round)
    }
}
