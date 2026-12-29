package com.itsdanyiraa.chesslab

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun file(context: Context) = java.io.File(context.filesDir, "games.txt")

fun loadGames(context: Context): List<Record> =
    file(context).takeIf { it.exists() }?.readLines()?.mapNotNull { decode(it) } ?: emptyList()

fun saveGame(context: Context, record: Record) {
    val prefs = context.getSharedPreferences("game", 0)
    val fresh = loadGames(context).lastOrNull()?.moves != record.moves
    if (fresh && prefs.getBoolean("adaptiveGame", false)) {
        val result = if (record.result == "1/2-1/2") 0.5
            else if ((record.result == "1-0") == (record.black == "Chery Tina")) 1.0 else 0.0
        val level = prefs.getInt("adaptiveLevel", 3)
        val results = prefs.getString("results", "")!!.split(",").mapNotNull { it.toDoubleOrNull() } + result
        val next = adapt(level, results)
        prefs.edit().putInt("adaptiveLevel", next)
            .putString("results", if (next == level) results.takeLast(5).joinToString(",") else "").apply()
    }
    if (loadGames(context).lastOrNull()?.moves != record.moves) file(context).appendText(record.encode() + "\n")
}

private data class Ply(val label: String, val best: String, val before: Int, val after: Int, val top: List<String>, val reply: String)

@Composable
fun ReviewScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val games = remember { loadGames(context).reversed() }
    var game by remember { mutableStateOf<Record?>(null) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { if (game == null) onMenu() else game = null }) { Text("\u2190 Back") }
        val current = game
        if (current == null) {
            if (games.isEmpty()) Text("No finished games yet. Completed games appear here.")
            games.forEach { g ->
                val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(g.time))
                OutlinedButton(onClick = { game = g }, Modifier.fillMaxWidth()) {
                    Text("${g.white} vs ${g.black}  ${g.result}\n$date")
                }
            }
        } else {
            Analysis(current)
            TextButton(onClick = { clipboard.setText(AnnotatedString(current.pgn())) }) { Text("Copy PGN") }
        }
    }
}

@Composable
private fun Analysis(game: Record) {
    val context = LocalContext.current
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    var plies by remember { mutableStateOf<List<Ply>>(emptyList()) }
    var shown by remember { mutableStateOf(0) }
    var explore by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var endTop by remember { mutableStateOf<List<String>>(emptyList()) }
    var summary by remember { mutableStateOf(false) }
    var turned by remember { mutableStateOf(false) }

    LaunchedEffect(game) {
        try {
            suspend fun look(count: Int): List<Line> = withContext(Dispatchers.IO) {
                val moves = game.moves.take(count)
                val board = boardOf(moves)
                if (isOver(board)) listOf(Line("", if (board.isMated()) -10000 else 0)) else engine.top(moves)
            }
            var previous = look(0)
            game.moves.forEachIndexed { i, move ->
                val next = look(i + 1)
                val first = previous.first()
                val label = rate(game.moves.take(i + 1), previous, -next.first().score)
                plies = plies + Ply(label, first.move, first.score, -next.first().score,
                    previous.map { it.move }, next.first().move)
                previous = next
            }
            endTop = previous.map { it.move }.filter { it.isNotEmpty() }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true }
    }

    Text("${game.white} vs ${game.black}: ${game.result}, ${(game.moves.size + 1) / 2} moves")
    if (failed) Text("Stockfish could not analyse this game.")
    else if (plies.size < game.moves.size) {
        Text("Analysing ${plies.size} of ${game.moves.size}\u2026")
        LinearProgressIndicator()
    } else TextButton(onClick = { summary = !summary }) { Text(if (summary) "Back to moves" else "Game summary") }
    if (summary) {
        val winner = when (game.result) { "1-0" -> game.white; "0-1" -> game.black; else -> "Draw" }
        Text("Winner: $winner\nOpening: ${opening(game.moves)}")
        listOf(game.white, game.black).forEachIndexed { colour, name ->
            val own = plies.filterIndexed { i, _ -> i % 2 == colour }
            if (own.isNotEmpty()) {
                val score = own.map { accuracy(it.before, it.after) }.average()
                val loss = own.map { (it.before.coerceIn(-1000, 1000) - it.after.coerceIn(-1000, 1000)).coerceAtLeast(0) }.average()
                val counts = listOf("Brilliant", "Great", "Book", "Best", "Excellent", "Good", "Inaccuracy", "Mistake", "Blunder", "Miss")
                    .joinToString("\n") { label -> "$label: ${own.count { it.label == label }}" }
                Text("$name: accuracy ${score.toInt()}%, average loss ${loss.toInt()} cp\n$counts", Modifier.padding(8.dp))
            }
        }
        return
    }

    if (explore) { WhatIf(game, shown, engine) { explore = false }; return }
    val board = boardOf(game.moves.take(shown))
    val top = plies.getOrNull(shown)?.top ?: if (shown == game.moves.size) endTop else emptyList()
    val sign = if (shown % 2 == 0) 1 else -1
    val score = terminalScore(board) ?: plies.getOrNull(shown)?.let { it.before * sign }
        ?: plies.getOrNull(shown - 1)?.let { -it.after * sign }
    BoardFrame(turned, score, false, Modifier.widthIn(max = 448.dp).fillMaxWidth()) {
        Column {
            for (row in 0..7) Row(Modifier.weight(1f)) {
                for (col in 0..7) {
                    val rank = if (turned) row else 7 - row
                    val file = if (turned) 7 - col else col
                    val square = Square.squareAt(rank * 8 + file)
                    val piece = board.getPiece(square)
                    val last = shown > 0 && game.moves[shown - 1].take(4).uppercase().chunked(2).contains(square.name)
                    Box(Modifier.weight(1f).fillMaxHeight().background(
                        if (last) Color(0xFFC9B458) else if ((rank + file) % 2 == 0) Color(0xFF5B4B8A) else Color(0xFFB9B0D6)),
                        contentAlignment = Alignment.Center) {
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
        if (top.isNotEmpty()) ArrowCanvas(top, turned, Modifier.fillMaxSize())
    }
    if (top.isNotEmpty()) Text("Candidates: " + top.joinToString(", ") { sanOf(game.moves.take(shown) + it).last() })
    OutlinedButton(onClick = { explore = true }) { Text("What if? Explore from here") }
    TextButton(onClick = { turned = !turned }) { Text("Flip board") }
    Row {
        TextButton(enabled = shown > 0, onClick = { shown-- }) { Text("\u25C0 Previous") }
        TextButton(enabled = shown < game.moves.size, onClick = { shown++ }) { Text("Next \u25B6") }
    }
    plies.getOrNull(shown - 1)?.let { ply ->
        val moves = game.moves.take(shown)
        fun pawns(cp: Int) = if (kotlin.math.abs(cp) > 9000) "mate" else "%+.2f".format(cp / 100.0)
        val player = if (shown % 2 == 1) game.white else game.black
        Text("Move ${(shown + 1) / 2}, $player: ${sanOf(moves).last()} (${ply.label})")
        Text("Evaluation for $player: ${pawns(ply.before)} \u2192 ${pawns(ply.after)}")
        if (ply.best.isNotEmpty()) Text("Engine's first choice: ${sanOf(moves.dropLast(1) + ply.best).last()}")
        Text(explainPlayed(moves, ply.label, ply.best, ply.reply, ply.after), Modifier.padding(8.dp))
    }
    val sans = remember(game) { sanOf(game.moves) }
    sans.indices.chunked(2).forEach { pair ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${pair.first() / 2 + 1}.")
            pair.forEach { i ->
                TextButton(onClick = { shown = i + 1 }) {
                    Text(sans[i] + (plies.getOrNull(i)?.let { " (${it.label})" } ?: ""))
                }
            }
        }
    }
}
