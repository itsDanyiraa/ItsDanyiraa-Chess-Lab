package com.itsdanyiraa.chesslab

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import com.github.bhlangonijr.chesslib.Square

/** Solid purple is the move, pink a real attack, blue a defence, dashed lavender a longer idea, dashed orange the expected reply. */
@Composable
fun MarkCanvas(marks: List<Mark>, turned: Boolean, modifier: Modifier) = Canvas(modifier) {
    val c = size.width / 8
    fun centre(name: String): Offset {
        val sq = Square.valueOf(name.uppercase())
        val file = sq.ordinal % 8
        val rank = sq.ordinal / 8
        return Offset(((if (turned) 7 - file else file) + 0.5f) * c, ((if (turned) rank else 7 - rank) + 0.5f) * c)
    }
    marks.reversed().forEach { mark ->
        val tint = when (mark.kind) { Kind.MOVE -> Color(0xDD6A1FD8); Kind.THREAT -> Color(0xCCE0408A); Kind.GUARD -> Color(0xCC5B8CE8); Kind.PLAN -> Color(0xBB9D7BE8); Kind.EXPECTED -> Color(0xCCFF8A3D) }
        val width = c * if (mark.kind == Kind.MOVE) 0.13f else 0.08f
        val start = centre(mark.uci.substring(0, 2))
        val end = centre(mark.uci.substring(2, 4))
        val unit = (end - start) / (end - start).getDistance()
        val tip = end - unit * (c * 0.2f)
        val side = Offset(-unit.y, unit.x)
        val dash = if (mark.kind == Kind.PLAN || mark.kind == Kind.EXPECTED) PathEffect.dashPathEffect(floatArrayOf(c * 0.25f, c * 0.2f)) else null
        drawLine(tint, start, tip, width, StrokeCap.Round, pathEffect = dash)
        listOf(side, -side).forEach { drawLine(tint, tip, tip - unit * (c * 0.28f) + it * (c * 0.2f), width, StrokeCap.Round) }
    }
}
