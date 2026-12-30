package com.itsdanyiraa.chesslab

import androidx.compose.animation.core.*
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.launch

fun glyphOf(piece: Piece) = when (piece.pieceType?.name) {
    "KING" -> "\u265A"; "QUEEN" -> "\u265B"; "ROOK" -> "\u265C"
    "BISHOP" -> "\u265D"; "KNIGHT" -> "\u265E"; "PAWN" -> "\u265F\uFE0E"
    else -> ""
}

private val art = HashMap<String, ImageBitmap?>()

/** Artwork from assets/pieces; the text symbol is only a fallback if a file is missing. */
@Composable
private fun Man(piece: Piece, size: TextUnit, modifier: Modifier = Modifier) {
    val kind = piece.pieceType?.name ?: return
    val name = "pieces/" + (if (piece.pieceSide?.name == "WHITE") "w_" else "b_") + kind + ".png"
    val context = LocalContext.current
    if (name !in art) art[name] = runCatching {
        context.assets.open(name).use { BitmapFactory.decodeStream(it).asImageBitmap() }
    }.getOrNull()
    val image = art[name]
    if (image != null) Image(image, null, modifier.fillMaxSize().padding(1.dp))
    else Text(glyphOf(piece), modifier, fontSize = size,
        color = if (piece.pieceSide?.name == "WHITE") Color.White else Color.Black)
}

/**
 * The one board used by play, analysis and What If. It draws, slides and drags; callers decide what
 * moves are allowed. onDrop returns true when it made the move, so the piece is not slid twice.
 */
@Composable
fun ChessBoard(
    moves: List<String>,
    turned: Boolean,
    selected: Square? = null,
    legal: List<Move> = emptyList(),
    check: Square? = null,
    onTap: (Square) -> Unit = {},
    onDragStart: (Square) -> Boolean = { false },
    onDrop: (Square, Square?) -> Boolean = { _, _ -> false },
    overlay: @Composable (cell: Dp, glyph: TextUnit, moving: Boolean) -> Unit = { _, _, _ -> }
) {
    val board = remember(moves) { boardOf(moves) }
    val travelling = remember(moves) { movers(moves) }
    val seen = remember { intArrayOf(moves.size) }
    val dropped = remember { booleanArrayOf(false) }
    val slide = remember(moves) {
        val forward = moves.size > seen[0] && !dropped[0]
        seen[0] = moves.size
        dropped[0] = false
        Animatable(if (forward) 0f else 1f)
    }
    LaunchedEffect(slide) { slide.animateTo(1f, tween(200)) }
    val moving by remember(slide) { derivedStateOf { slide.value < 1f } }
    var drag by remember(moves) { mutableStateOf<Square?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    val start by rememberUpdatedState(onDragStart)
    val drop by rememberUpdatedState(onDrop)
    val scope = rememberCoroutineScope()
    fun column(sq: Square) = if (turned) 7 - sq.ordinal % 8 else sq.ordinal % 8
    fun line(sq: Square) = if (turned) sq.ordinal / 8 else 7 - sq.ordinal / 8
    fun squareAt(p: Offset, width: Int): Square? {
        val x = (p.x * 8 / width).toInt()
        val y = (p.y * 8 / width).toInt()
        if (p.x < 0 || p.y < 0 || x > 7 || y > 7) return null
        return Square.squareAt((if (turned) y else 7 - y) * 8 + if (turned) 7 - x else x)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = maxWidth / 8
        val glyph = with(LocalDensity.current) { (cell * 0.72f).toSp() }
        Column(Modifier.pointerInput(moves, turned) {
            detectDragGestures(
                onDragStart = { p ->
                    val sq = squareAt(p, size.width)
                    if (sq != null && start(sq)) { drag = sq; finger = p }
                },
                onDrag = { change, _ -> if (drag != null) { change.consume(); finger = change.position } },
                onDragCancel = { drag = null },
                onDragEnd = {
                    val from = drag
                    if (from != null) {
                        if (drop(from, squareAt(finger, size.width))) { dropped[0] = true; drag = null }
                        else {
                            val c = size.width / 8f
                            val home = Offset((column(from) + 0.5f) * c, (line(from) + 0.5f) * c)
                            scope.launch {
                                animate(Offset.VectorConverter, finger, home, animationSpec = tween(150)) { v, _ -> finger = v }
                                drag = null
                            }
                        }
                    }
                })
        }) {
            for (row in 0..7) Row {
                for (col in 0..7) {
                    val rank = if (turned) row else 7 - row
                    val file = if (turned) 7 - col else col
                    val sq = Square.squareAt(rank * 8 + file)
                    val piece = board.getPiece(sq)
                    val target = legal.any { it.from == selected && it.to == sq }
                    Box(Modifier.size(cell)
                        .background(when {
                            sq == check -> Color(0xFFE53935)
                            sq == selected -> Color(0xFFE0B84C)
                            moves.lastOrNull()?.take(4)?.uppercase()?.chunked(2)?.contains(sq.name) == true -> Color(0xFFC9B458)
                            (rank + file) % 2 == 0 -> Color(0xFF7D5CC6)
                            else -> Color(0xFFDDD3F5)
                        })
                        .border(if (target) 4.dp else 0.dp, if (target) Color(0xFF2EE6A6) else Color.Transparent)
                        .semantics { contentDescription = "${sq.name} ${piece.name}" }
                        .clickable { onTap(sq) }, contentAlignment = Alignment.Center) {
                        if (sq != drag && !(moving && travelling.any { it.second == sq })) Man(piece, glyph)
                    }
                }
            }
        }
        if (moving) travelling.forEach { (from, to) ->
            Box(Modifier.offset {
                val c = cell.toPx()
                val t = slide.value
                IntOffset(((column(from) + (column(to) - column(from)) * t) * c).toInt(),
                    ((line(from) + (line(to) - line(from)) * t) * c).toInt())
            }.size(cell), contentAlignment = Alignment.Center) { Man(board.getPiece(to), glyph) }
        }
        overlay(cell, glyph, moving)
        drag?.let { from ->
            Box(Modifier.offset {
                val half = cell.toPx() / 2
                IntOffset((finger.x - half).toInt(), (finger.y - half).toInt())
            }.size(cell), contentAlignment = Alignment.Center) { Man(board.getPiece(from), glyph) }
        }
    }
}

@Composable
fun PromotionDialog(options: List<Move>, onPick: (Move) -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    confirmButton = {},
    title = { Text("Promote to") },
    text = { Column { options.forEach { m -> TextButton(onClick = { onPick(m) }) { Text(m.promotion.pieceType.name) } } } })
