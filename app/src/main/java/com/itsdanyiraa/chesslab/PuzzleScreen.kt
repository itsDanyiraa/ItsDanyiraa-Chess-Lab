package com.itsdanyiraa.chesslab

import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun file(context: Context) = java.io.File(context.filesDir, "puzzles.txt")

fun loadPuzzles(context: Context): List<Puzzle> =
    file(context).takeIf { it.exists() }?.readLines()?.mapNotNull { decodePuzzle(it) } ?: emptyList()

private fun store(context: Context, puzzles: List<Puzzle>) =
    file(context).writeText(puzzles.joinToString("") { it.encode() + "\n" })

fun addPuzzles(context: Context, found: List<Puzzle>) {
    val old = loadPuzzles(context)
    val fresh = found.filter { new -> old.none { it.moves == new.moves } }
    if (fresh.isNotEmpty()) store(context, old + fresh)
}

@Composable
fun PuzzleScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    val sounds = remember { Sounds(context) }
    DisposableEffect(Unit) { onDispose { engine.close(); sounds.release() } }
    var puzzles by remember { mutableStateOf(loadPuzzles(context)) }
    // Unsolved and least practised first.
    val order = remember { puzzles.indices.sortedWith(compareBy({ puzzles[it].solved > 0 }, { puzzles[it].tries })) }
    var at by remember { mutableStateOf(0) }
    var streak by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = onMenu) { Text("\u2190 Menu") }
        if (order.isEmpty()) {
            Text("No puzzles yet. Finish a game, then open it in Saved games & review and let the analysis finish.",
                Modifier.padding(16.dp))
            return@Column
        }
        val index = order[at % order.size]
        val puzzle = puzzles[index]
        var answer by remember(at) { mutableStateOf<String?>(null) }
        var message by remember(at) { mutableStateOf("Find a better move than the one you played.") }
        var picked by remember(at) { mutableStateOf<Square?>(null) }
        var promotions by remember(at) { mutableStateOf<List<Move>>(emptyList()) }
        var checking by remember(at) { mutableStateOf(false) }
        var missed by remember(at) { mutableStateOf(false) }
        val line = puzzle.moves + listOfNotNull(answer)
        val board = boardOf(line)
        val legal = if (answer == null && !checking) board.legalMoves() else emptyList()
        val white = puzzle.moves.size % 2 == 0

        fun finish(move: String, correct: Boolean) {
            val now = puzzles[index]
            puzzles = puzzles.toMutableList().also {
                it[index] = now.copy(tries = now.tries + 1, solved = now.solved + if (correct && !missed) 1 else 0)
            }
            store(context, puzzles)
            if (correct) {
                sounds.play(soundFor(puzzle.moves + move))
                answer = move
                if (!missed) streak++
                message = say("puzzleRight") + " " + idea(puzzle.moves, move)
            } else {
                streak = 0
                missed = true
                message = say("puzzleWrong")
            }
        }
        fun attempt(move: String) {
            picked = null
            promotions = emptyList()
            if (move == puzzle.best) { finish(move, true); return }
            checking = true
            message = say("puzzleThink")
            scope.launch {
                try {
                    // Another move counts if it is nearly as strong as the engine's choice.
                    val correct = withContext(Dispatchers.IO) {
                        fun value(m: String): Int {
                            val after = puzzle.moves + m
                            val position = boardOf(after)
                            return if (isOver(position)) (if (position.isMated()) 10000 else 0)
                                else -engine.analyse(after).score
                        }
                        value(move) >= value(puzzle.best) - 30
                    }
                    finish(move, correct)
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { message = say("puzzleStuck") }
                checking = false
            }
        }
        fun drop(a: Square, b: Square?): Boolean {
            val found = legal.filter { it.from == a && it.to == b }
            if (found.size > 1) promotions = found
            if (found.size == 1) attempt(found[0].toString())
            return false
        }

        Text("Puzzle ${at % order.size + 1} of ${order.size} (${difficulty(puzzle)}). ${if (white) "White" else "Black"} to move.")
        Text("Streak $streak. Solved first try: ${puzzles.count { it.solved > 0 }}")
        BoardFrame(!white, null, false, Modifier.widthIn(max = minOf(448, LocalConfiguration.current.screenHeightDp - 120).coerceAtLeast(200).dp).fillMaxWidth()) {
            ChessBoard(line, !white, picked, legal, checkedKing(board),
                onTap = { sq -> val from = picked
                    if (from != null && legal.any { it.from == from && it.to == sq }) drop(from, sq)
                    else picked = sq.takeIf { s -> legal.any { it.from == s } } },
                onDragStart = { sq -> val ok = legal.any { it.from == sq }; if (ok) picked = sq; ok },
                onDrop = { a, b -> drop(a, b) })
        }
        Portrait(96, when {
            checking -> "Focused"
            answer != null -> if (missed) "Calm" else "Happy"
            missed -> "Cautious"
            else -> "Calm"
        })
        Text(message, Modifier.padding(8.dp))
        Row {
            TextButton(enabled = answer == null && !checking, onClick = { message = hintFor(puzzle.moves, puzzle.best); missed = true; streak = 0 }) { Text("Hint") }
            TextButton(enabled = answer == null && !checking, onClick = {
                missed = true; streak = 0; answer = puzzle.best
                message = "${sanOf(puzzle.moves + puzzle.best).last()}: ${idea(puzzle.moves, puzzle.best)} " +
                    "In the game you played ${sanOf(puzzle.moves + puzzle.played).last()}."
            }) { Text("Show solution") }
            TextButton(enabled = !checking, onClick = { at++ }) { Text("Next") }
        }
        if (promotions.isNotEmpty()) PromotionDialog(promotions, { attempt(it.toString()) }) { promotions = emptyList() }
    }
}
