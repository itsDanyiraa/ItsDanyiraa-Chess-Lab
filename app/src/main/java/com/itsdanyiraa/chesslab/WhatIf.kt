package com.itsdanyiraa.chesslab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }

/** Explores branches from a saved game. The game itself is only read. */
@Composable
fun WhatIf(game: Record, start: Int, engine: Engine, onExit: () -> Unit) {
    var base by remember { mutableStateOf(start) }
    var tried by remember { mutableStateOf<List<String>>(emptyList()) }
    var turned by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Snapshot?>(null) }
    var failed by remember { mutableStateOf(false) }
    val past = game.moves.take(base)
    val line = past + tried
    val board = boardOf(line)
    var picked by remember(base, tried) { mutableStateOf<Square?>(null) }
    val key = base to tried

    LaunchedEffect(base, tried) {
        failed = false
        try {
            result = withContext(Dispatchers.IO) { snapshot(engine::top, game.moves, base, tried) }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true }
    }
    val now = result?.takeIf { it.key == key }
    fun san(moves: List<String>, move: String) = sanOf(moves + move).last()

    TextButton(onClick = onExit) { Text("\u2190 Back to review") }
    Section("Current Position") {
        Text("${sideName(line.size)} to move" + if (tried.isEmpty()) " (original game)" else " (your variation)")
        if (board.isMated()) Text("Checkmate")
        now?.let { val score = whiteView(it.here.first().score, line.size); Text("${evalText(score)}  ${assess(score)}") }
    }
    val legal = board.legalMoves()
    val from = picked
    BoardFrame(turned, now?.let { whiteView(it.here.first().score, line.size) }, false,
        Modifier.widthIn(max = 448.dp).fillMaxWidth()) {
        Column {
            for (row in 0..7) Row(Modifier.weight(1f)) {
                for (col in 0..7) {
                    val rank = if (turned) row else 7 - row
                    val file = if (turned) 7 - col else col
                    val square = Square.squareAt(rank * 8 + file)
                    val piece = board.getPiece(square)
                    val last = line.lastOrNull()?.take(4)?.uppercase()?.chunked(2)?.contains(square.name) == true
                    val target = legal.any { it.from == from && it.to == square }
                    Box(Modifier.weight(1f).fillMaxHeight().background(when {
                        square == from -> Color(0xFFE0B84C)
                        target -> Color(0xFF2EE6A6)
                        last && tried.isNotEmpty() -> Color(0xFF4DB6AC)
                        last -> Color(0xFFC9B458)
                        (rank + file) % 2 == 0 -> Color(0xFF5B4B8A)
                        else -> Color(0xFFB9B0D6)
                    }).clickable {
                        val found = legal.filter { it.from == from && it.to == square }
                        val move = found.firstOrNull { it.toString().endsWith("q") } ?: found.firstOrNull()
                        if (move != null) tried = tried + move.toString()
                        else picked = square.takeIf { s -> legal.any { it.from == s } }
                    }, contentAlignment = Alignment.Center) {
                        val symbol = when (piece.pieceType?.name) {
                            "KING" -> "\u265A"; "QUEEN" -> "\u265B"; "ROOK" -> "\u265C"
                            "BISHOP" -> "\u265D"; "KNIGHT" -> "\u265E"; "PAWN" -> "\u265F\uFE0E"
                            else -> ""
                        }
                        Text(symbol, fontSize = 30.sp,
                            color = if (piece.pieceSide?.name == "WHITE") Color.White else Color.Black)
                    }
                }
            }
        }
        val candidates = now?.here?.map { it.move }?.filter { it.isNotEmpty() }.orEmpty()
        if (candidates.isNotEmpty()) ArrowCanvas(candidates, turned, Modifier.fillMaxSize())
        val played = game.moves.getOrNull(base)
        if (tried.isEmpty() && played != null && played !in candidates)
            MarkLayer(listOf(played.take(4)), turned, Color(0xB0FF8A3D), Modifier.fillMaxSize())
    }
    Text("Purple: engine ideas. Orange: game move, if different.", style = MaterialTheme.typography.labelSmall)
    Row {
        TextButton(enabled = base > 0, onClick = { base--; tried = emptyList() }) { Text("\u25C0 Previous") }
        TextButton(enabled = base < game.moves.size, onClick = { base++; tried = emptyList() }) { Text("Next \u25B6") }
        TextButton(onClick = { turned = !turned }) { Text("Flip") }
    }
    Row {
        TextButton(enabled = tried.isNotEmpty(), onClick = { tried = tried.dropLast(1) }) { Text("Undo step") }
        TextButton(enabled = tried.isNotEmpty(), onClick = { tried = emptyList() }) { Text("Clear variation") }
    }
    if (failed) Text("Stockfish could not analyse this position.")
    else if (now == null) LinearProgressIndicator()
    else {
        val candidates = now.here.filter { it.move.isNotEmpty() }
        if (candidates.isNotEmpty()) Section("Try a move for ${sideName(line.size)}") {
            candidates.forEach {
                OutlinedButton(onClick = { tried = tried + it.move }) {
                    Text("${san(line, it.move)}   ${evalText(whiteView(it.score, line.size))}")
                }
            }
        }
    }
    Section("Original Game") {
        val next = numbered(game.moves, base).take(2)
        Text(if (next.isEmpty()) "The game ended here." else next.joinToString("\n"))
    }
    if (tried.isNotEmpty()) Section("Your Variation") { Text(numbered(line, base).joinToString("\n")) }
    if (now != null && now.options.isNotEmpty()) {
        val white = base % 2 == 0
        val top = now.options.maxOf { if (white) it.score else -it.score }
        Section("Evaluation Comparison") {
            Text("Positive favours White, negative favours Black.", style = MaterialTheme.typography.labelSmall)
            now.options.forEach {
                val preferred = top - (if (white) it.score else -it.score) <= 20
                Text("${it.title}: ${san(past, it.move)}\n${evalText(it.score)}  ${assess(it.score)}" +
                    (if (preferred) "  \u2605 preferred" else "") + "\n${idea(past, it.move)}", Modifier.padding(vertical = 4.dp))
            }
        }
        val reply = now.here.first().move
        if (tried.isNotEmpty() && reply.isNotEmpty()) Section("Opponent's Best Response") {
            Text("${sideName(line.size)}: ${san(line, reply)}")
            Text(idea(line, reply))
            OutlinedButton(onClick = { tried = tried + reply }) { Text("Show it on the board") }
        }
        val mine = now.options.firstOrNull { it.title == "Your alternative" }
        val played = now.options.firstOrNull { it.title == "Original game move" }
        if (mine != null && played != null) Section("Tina's Explanation") {
            val gain = (mine.score - played.score) * if (white) 1 else -1
            Text(if (mine.move == played.move) "That's the move from the game."
                else if (gain > 30) "Your idea does better for ${sideName(base)} than the game move."
                else if (gain < -30) "The game move was better for ${sideName(base)} than this one."
                else "Both moves lead to a similar position.")
        }
    }
}
