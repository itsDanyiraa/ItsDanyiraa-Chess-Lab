package com.itsdanyiraa.chesslab

import android.content.Context
import androidx.compose.foundation.background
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
    if (loadGames(context).lastOrNull()?.moves != record.moves) file(context).appendText(record.encode() + "\n")
}

private data class Ply(val label: String, val best: String, val before: Int, val after: Int)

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
    var failed by remember { mutableStateOf(false) }
    var endBest by remember { mutableStateOf("") }
    var turned by remember { mutableStateOf(false) }

    LaunchedEffect(game) {
        try {
            suspend fun look(count: Int): Line = withContext(Dispatchers.IO) {
                val moves = game.moves.take(count)
                val board = boardOf(moves)
                if (isOver(board)) Line("", if (board.isMated()) -10000 else 0) else engine.analyse(moves)
            }
            var previous = look(0)
            game.moves.forEachIndexed { i, move ->
                val next = look(i + 1)
                val label = classify(previous.move == move, previous.score, -next.score)
                plies = plies + Ply(label, previous.move, previous.score, -next.score)
                previous = next
            }
            endBest = previous.move
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true }
    }

    Text("${game.white} vs ${game.black}: ${game.result}, ${(game.moves.size + 1) / 2} moves")
    if (failed) Text("Stockfish could not analyse this game.")
    else if (plies.size < game.moves.size) {
        Text("Analysing ${plies.size} of ${game.moves.size}\u2026")
        LinearProgressIndicator()
    } else listOf(game.white, game.black).forEachIndexed { colour, name ->
        val own = plies.filterIndexed { i, _ -> i % 2 == colour }
        if (own.isNotEmpty()) {
            val score = own.map { accuracy(it.before, it.after) }.average()
            val loss = own.map { (it.before.coerceIn(-1000, 1000) - it.after.coerceIn(-1000, 1000)).coerceAtLeast(0) }.average()
            val counts = own.groupingBy { it.label }.eachCount().entries.joinToString { "${it.key} ${it.value}" }
            Text("$name: accuracy ${score.toInt()}%, average loss ${loss.toInt()} cp\n$counts", Modifier.padding(4.dp))
        }
    }

    val board = boardOf(game.moves.take(shown))
    val best = plies.getOrNull(shown)?.best ?: if (shown == game.moves.size) endBest else ""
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
        if (best.isNotEmpty()) ArrowCanvas(listOf(best), turned, Modifier.fillMaxSize())
    }
    if (best.isNotEmpty()) Text("Best here: ${sanOf(game.moves.take(shown) + best).last()}")
    TextButton(onClick = { turned = !turned }) { Text("Flip board") }
    Row {
        TextButton(enabled = shown > 0, onClick = { shown-- }) { Text("\u25C0 Previous") }
        TextButton(enabled = shown < game.moves.size, onClick = { shown++ }) { Text("Next \u25B6") }
    }
    plies.getOrNull(shown - 1)?.let { ply ->
        val past = game.moves.take(shown - 1)
        fun pawns(cp: Int) = if (kotlin.math.abs(cp) > 9000) "mate" else "%+.2f".format(cp / 100.0)
        Text("Played ${sanOf(game.moves.take(shown)).last()}: ${ply.label}")
        if (ply.best.isNotEmpty()) Text("Before this move, best was ${sanOf(past + ply.best).last()}. ${idea(past, ply.best)}")
        Text("Evaluation for the mover: ${pawns(ply.before)} \u2192 ${pawns(ply.after)}")
        if (ply.label in listOf("Inaccuracy", "Mistake", "Blunder")) {
            var why by remember(shown) { mutableStateOf("") }
            LaunchedEffect(shown) {
                why = withContext(Dispatchers.IO) {
                    val moves = game.moves.take(shown)
                    if (isOver(boardOf(moves))) "" else hint(moves, engine.analyse(moves).move)
                }
            }
            Text(why)
        }
    }
}
