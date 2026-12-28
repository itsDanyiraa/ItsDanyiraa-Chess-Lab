package com.itsdanyiraa.chesslab

import android.os.Bundle
import kotlinx.coroutines.launch
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Piece
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.github.bhlangonijr.chesslib.move.Move

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFA77BFF), background = Color(0xFF0B0D1A))) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

private fun words(s: String) = s.split(" ").filter { it.isNotEmpty() }

@Composable
fun GameScreen(ai: Boolean, onMenu: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game", 0) }
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    var history by remember { mutableStateOf(prefs.getString("history", "")!!) }
    var redo by remember { mutableStateOf(prefs.getString("redo", "")!!) }
    var resigned by remember { mutableStateOf(prefs.getString("resigned", "")!!) }
    var strength by remember { mutableStateOf(prefs.getInt("strength", 2)) }
    var askResign by remember { mutableStateOf(false) }
    var showMate by remember { mutableStateOf(false) }
    LaunchedEffect(history, redo, resigned, strength) {
        prefs.edit().putString("history", history).putString("redo", redo)
            .putString("resigned", resigned).putInt("strength", strength).apply()
    }
    var flipped by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Square?>(null) }
    var promotions by remember { mutableStateOf<List<Move>>(emptyList()) }

    val moves = words(history)
    val board = remember(history) { boardOf(moves) }
    val legal = remember(history, resigned) { if (isOver(board) || resigned.isNotEmpty()) emptyList() else board.legalMoves() }

    val white = remember { prefs.getBoolean("white", true) }
    val level = remember { Level.entries[prefs.getInt("level", 2)] }
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    val aiTurn = ai && legal.isNotEmpty() && (board.sideToMove.name == "WHITE") != white
    var error by remember { mutableStateOf("") }
    var eval by remember { mutableStateOf("") }
    var bubble by remember { mutableStateOf("Your move! Let's see what you've got.") }
    var marks by remember { mutableStateOf(prefs.getString("marks", "")!!) }
    val labels = marks.split(";").filter { "=" in it }
        .associate { it.substringBefore("=").toInt() to it.substringAfter("=") }
    val scope = rememberCoroutineScope()
    fun help(reveal: Boolean) {
        val asked = history
        scope.launch {
            try {
                val best = withContext(Dispatchers.IO) { engine.analyse(words(asked)) }.move
                if (history != asked) return@launch
                val from = Square.valueOf(best.take(2).uppercase())
                bubble = if (reveal) "I recommend ${sanOf(words(asked) + best).last()}."
                else "Hint: look at your ${board.getPiece(from).pieceType.name.lowercase()}."
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = "Stockfish failed: ${e.message}" }
        }
    }

    fun clear() { selected = null; promotions = emptyList() }
    fun buzz(vararg timings: Long) {
        if (strength == 0) return
        val level = if (strength == 1) 80 else 255
        val levels = IntArray(timings.size) { if (it % 2 == 1) level else 0 }
        vibrator.vibrate(VibrationEffect.createWaveform(timings, levels, -1))
    }
    fun play(m: Move) {
        val capture = isCapture(board, m)
        val next = moves + m.toString()
        val after = boardOf(next)
        when {
            after.isMated() -> { buzz(0, 300, 100, 300); showMate = true }
            after.isKingAttacked() -> buzz(0, 120, 60, 120)
            capture -> buzz(0, 40, 50, 40)
            else -> buzz(0, 30)
        }
        history = next.joinToString(" "); redo = ""; clear()
    }
    LaunchedEffect(history, resigned) {
        if (aiTurn) try {
            if (moves.isNotEmpty()) {
                val past = moves.dropLast(1)
                val (before, after) = withContext(Dispatchers.IO) { engine.analyse(past) to engine.analyse(moves) }
                val label = classify(before.move == moves.last(), before.score, -after.score)
                marks = (labels + (moves.lastIndex to label)).entries.joinToString(";") { "${it.key}=${it.value}" }
                prefs.edit().putString("marks", marks).apply()
                bubble = comment(label, sanOf(past + before.move).last())
                val whiteScore = after.score * if (moves.size % 2 == 0) 1 else -1
                eval = if (kotlin.math.abs(whiteScore) > 9000) "forced mate" else "%+.2f".format(whiteScore / 100.0)
            }
            val reply = withContext(Dispatchers.IO) { engine.think(moves, level) }
            val next = boardOf(moves + reply)
            val queen = if (white) Piece.WHITE_QUEEN else Piece.BLACK_QUEEN
            val enemy = if (white) Side.BLACK else Side.WHITE
            if (next.isMated()) bubble = "Checkmate. Good game!"
            else if (next.isKingAttacked()) bubble += " Check! You must get your King out of it."
            else if (next.getPieceLocation(queen).any { next.squareAttackedBy(it, enemy) != 0L })
                bubble += " Careful! Your Queen is under attack."
            play(legal.first { it.toString() == reply })
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = "Stockfish failed: ${e.message}" }
    }
    fun tap(sq: Square) {
        if (aiTurn) return
        val hits = legal.filter { it.from == selected && it.to == sq }
        when {
            hits.size == 1 -> play(hits[0])
            hits.size > 1 -> promotions = hits
            else -> selected = sq.takeIf { s -> legal.any { it.from == s } }
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = onMenu) { Text("\u2190 Menu") }
        if (ai) {
            Portrait(72)
            Text("CHERY TINA \u00B7 ${level.label}", style = MaterialTheme.typography.titleMedium)
            if (aiTurn && error.isEmpty()) {
                Text("Chery Tina is thinking\u2026", color = MaterialTheme.colorScheme.primary)
                LinearProgressIndicator()
            }
            Card(Modifier.padding(6.dp).animateContentSize(tween(400))) {
                Crossfade(if (board.isMated() && !aiTurn && (board.sideToMove.name == "WHITE") != white)
                    "Well played! You found checkmate." else bubble, animationSpec = tween(400), label = "talk") {
                    Text(it, Modifier.padding(12.dp))
                }
            }
            Row {
                TextButton(enabled = !aiTurn && legal.isNotEmpty(), onClick = { help(false) }) { Text("Hint") }
                TextButton(enabled = !aiTurn && legal.isNotEmpty(), onClick = { help(true) }) { Text("Show best move") }
            }
            if (eval.isNotEmpty()) Text("Evaluation (White): $eval")
            if (error.isNotEmpty()) Text(error, color = Color(0xFFFF5C5C))
        }
        Text(if (resigned.isEmpty()) statusOf(board)
            else "$resigned resigned: " + (if (resigned == "White") "Black" else "White") + " wins",
            Modifier.padding(8.dp))
        val check = checkedKing(board)
        val side = if (board.sideToMove.name == "WHITE") "White" else "Black"
        if (check != null) Text("CHECK! $side King is in danger", color = Color(0xFFFF5C5C),
            style = MaterialTheme.typography.titleLarge)
        BoxWithConstraints(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            val cell = maxWidth / 8
            val glyph = with(LocalDensity.current) { (cell * 0.72f).toSp() }
            Column {
                for (row in 0..7) Row {
                    for (col in 0..7) {
                        val turned = flipped != (ai && !white)
                        val rank = if (turned) row else 7 - row
                        val file = if (turned) 7 - col else col
                        val sq = Square.squareAt(rank * 8 + file)
                        val piece = board.getPiece(sq)
                        val target = legal.any { it.from == selected && it.to == sq }
                        val base = if ((rank + file) % 2 == 0) Color(0xFF5B4B8A) else Color(0xFFB9B0D6)
                        val symbol = when (piece.pieceType?.name) {
                            "KING" -> "\u265A"; "QUEEN" -> "\u265B"; "ROOK" -> "\u265C"
                            "BISHOP" -> "\u265D"; "KNIGHT" -> "\u265E"; "PAWN" -> "\u265F\uFE0E"
                            else -> ""
                        }
                        Box(Modifier.size(cell)
                            .background(when {
                                sq == check -> Color(0xFFE53935)
                                sq == selected -> Color(0xFFE0B84C)
                                moves.lastOrNull()?.take(4)?.uppercase()?.chunked(2)?.contains(sq.name) == true ->
                                    Color(0xFFC9B458)
                                else -> base
                            })
                            .border(if (target) 4.dp else 0.dp, if (target) Color(0xFF2EE6A6) else Color.Transparent)
                            .semantics { contentDescription = "${sq.name} ${piece.name}" }
                            .clickable { tap(sq) }) {
                            Text(symbol, Modifier.align(Alignment.Center), fontSize = glyph,
                                color = if (piece.pieceSide?.name == "WHITE") Color.White else Color.Black)
                            val mark = (if (col == 0) "${rank + 1}" else "") +
                                (if (row == 7) "${'a' + file}" else "")
                            Text(mark, Modifier.align(Alignment.BottomStart).padding(start = 2.dp),
                                color = Color.Black, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(enabled = moves.isNotEmpty(), onClick = {
                val count = if (ai && !aiTurn && moves.size >= 2) 2 else 1
                redo = if (ai) "" else (words(redo) + moves.last()).joinToString(" ")
                history = moves.dropLast(count).joinToString(" "); resigned = ""; eval = ""
                marks = labels.filterKeys { it < moves.size - count }.entries.joinToString(";") { "${it.key}=${it.value}" }
                prefs.edit().putString("marks", marks).apply(); clear()
            }) { Text("Undo") }
            TextButton(enabled = !ai && redo.isNotEmpty(), onClick = {
                history = (moves + words(redo).last()).joinToString(" ")
                redo = words(redo).dropLast(1).joinToString(" "); clear()
            }) { Text("Redo") }
            TextButton(onClick = { flipped = !flipped }) { Text("Flip") }
            TextButton(onClick = { history = ""; redo = ""; resigned = ""; eval = ""; error = ""; marks = ""; prefs.edit().remove("marks").apply(); clear() }) { Text("Restart") }
        }
        Row {
            TextButton(enabled = legal.isNotEmpty(), onClick = { askResign = true }) { Text("Resign") }
            TextButton(onClick = { strength = (strength + 1) % 3 }) {
                Text("Vibration: " + listOf("Off", "Low", "High")[strength])
            }
        }
        val san = remember(history) { sanOf(moves) }
        Text(san.mapIndexed { i, s -> s + (labels[i]?.let { " ($it)" } ?: "") }.chunked(2).mapIndexed { i, p -> "${i + 1}. ${p.joinToString(" ")}" }.joinToString("  "))
    }

    if (askResign) AlertDialog(
        onDismissRequest = { askResign = false },
        title = { Text("Resign this game?") },
        text = { Text(if (ai) "Chery Tina wins." else "The side to move resigns.") },
        confirmButton = { TextButton(onClick = {
            resigned = if (if (ai) white else board.sideToMove.name == "WHITE") "White" else "Black"
            askResign = false; clear()
        }) { Text("Resign") } },
        dismissButton = { TextButton(onClick = { askResign = false }) { Text("Cancel") } })

    if (showMate) AlertDialog(
        onDismissRequest = { showMate = false },
        title = { Text("CHECKMATE") },
        text = { Text(statusOf(board)) },
        confirmButton = { TextButton(onClick = { showMate = false }) { Text("View board") } })

    if (promotions.isNotEmpty()) AlertDialog(
        onDismissRequest = { clear() },
        confirmButton = {},
        title = { Text("Promote to") },
        text = {
            Column {
                promotions.forEach { m ->
                    TextButton(onClick = { play(m) }) { Text(m.promotion.pieceType.name) }
                }
            }
        })
}
