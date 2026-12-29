package com.itsdanyiraa.chesslab

import android.os.Bundle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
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
    val inbox = remember { Inbox("You're playing ${if (white) "White" else "Black"}. " + ((if (ai) memory(loadGames(context)) else null) ?: "Good luck!")) }
    val tina = remember { Persona() }
    LaunchedEffect(history) { inbox.moved(history.split(" ").count { it.isNotEmpty() }) }
    LaunchedEffect(inbox.current) {
        inbox.current?.let { kotlinx.coroutines.delay(inbox.millis(it)); inbox.dismiss() }
    }
    val sounds = remember { Sounds(context) }
    DisposableEffect(Unit) { onDispose { sounds.release() } }
    var queue by remember { mutableStateOf<List<String>>(emptyList()) }
    var drawing by remember { mutableStateOf(false) }
    var drawn by remember { mutableStateOf<List<String>>(emptyList()) }
    var settings by remember { mutableStateOf(false) }
    var askRestart by remember { mutableStateOf(false) }
    var marks by remember { mutableStateOf(prefs.getString("marks", "")!!) }
    val labels = marks.split(";").filter { "=" in it }
        .associate { it.substringBefore("=").toInt() to it.substringAfter("=") }
    val scope = rememberCoroutineScope()
    var tips by remember(history) { mutableStateOf<List<Line>>(emptyList()) }
    var drag by remember(history) { mutableStateOf<Square?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    val dropped = remember { booleanArrayOf(false) }
    fun help(reveal: Boolean) {
        val asked = history
        scope.launch {
            try {
                val lines = withContext(Dispatchers.IO) { engine.top(words(asked)) }
                val best = lines.first().move
                if (history != asked) return@launch
                val from = Square.valueOf(best.take(2).uppercase())
                if (reveal) tips = lines
                inbox.post(now = true, important = true, text = if (reveal) "${sanOf(words(asked) + best).last()}: ${idea(words(asked), best)} " +
                    lines.first().pv.drop(1).take(2).let { rest -> if (rest.isEmpty()) "" else
                        " Then maybe " + rest.joinToString(" ") { it.take(2) + "-" + it.drop(2) } + "." }
                else hintFor(words(asked), best))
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
        sounds.play(soundFor(moves + m.toString()))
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
                val (lines, after) = withContext(Dispatchers.IO) { engine.top(past) to engine.analyse(moves) }
                val before = lines.first()
                val label = rate(moves, lines, -after.score)
                marks = (labels + (moves.lastIndex to label)).entries.joinToString(";") { "${it.key}=${it.value}" }
                prefs.edit().putString("marks", marks).apply()
                tina.yourMove(moves, label, -after.score) { coach(moves, label, before.score, -after.score, after.move) }
                    ?.let { inbox.post(it.first, it.second) }
                if (past.isNotEmpty()) {
                    val earlier = withContext(Dispatchers.IO) { engine.top(past.dropLast(1)) }
                    val theirs = rate(past, earlier, -before.score)
                    marks = marks + ";${past.lastIndex}=$theirs"
                    prefs.edit().putString("marks", marks).apply()
                }
                val whiteScore = after.score * if (moves.size % 2 == 0) 1 else -1
                eval = if (kotlin.math.abs(whiteScore) > 9000) "forced mate" else "%+.2f".format(whiteScore / 100.0)
            }
            val reply = withContext(Dispatchers.IO) { engine.think(moves, level) }
            val next = boardOf(moves + reply)
            val yours = if (moves.isEmpty()) 0 else -withContext(Dispatchers.IO) { engine.analyse(moves) }.score
            play(legal.first { it.toString() == reply })
            tina.herMove(moves + reply, yours)?.let { inbox.post(it.first, it.second) }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = "Stockfish failed: ${e.message}" }
    }
    var bar by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(history) {
        val key = history
        val value = terminalScore(board) ?: try {
            val score = withContext(Dispatchers.IO) { engine.analyse(moves) }.score
            score * if (moves.size % 2 == 0) 1 else -1
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { null }
        bar = value?.let { key to it }
        if (moves.isNotEmpty() && value != null) runCatching {
            val prior = withContext(Dispatchers.IO) { engine.top(moves.dropLast(1)) }
            val mine = value * if (moves.size % 2 == 1) 1 else -1
            marks = marks + ";${moves.lastIndex}=" + rate(moves, prior, mine)
            prefs.edit().putString("marks", marks).apply()
        }
    }
    LaunchedEffect(history, queue.isEmpty()) {
        if (ai && !aiTurn && queue.isNotEmpty() && legal.isNotEmpty()) {
            kotlinx.coroutines.delay(250)
            val next = queue.firstOrNull() ?: return@LaunchedEffect
            val move = legal.filter { it.toString().startsWith(next) }
                .let { found -> found.firstOrNull { it.toString().endsWith("q") } ?: found.firstOrNull() }
            if (move == null) {
                queue = emptyList()
                inbox.post("That premove is no longer legal, so I cleared the queue.", true, true)
            } else { queue = queue.drop(1); play(move) }
        }
    }
    fun premove(sq: Square) {
        val pieces = Square.entries.filter { it.name != "NONE" }.associateWith { board.getPiece(it) }.toMutableMap()
        queue.forEach {
            val from = Square.valueOf(it.take(2).uppercase())
            pieces[Square.valueOf(it.drop(2).uppercase())] = pieces.getValue(from)
            pieces[from] = Piece.NONE
        }
        val from = selected
        val own = pieces[sq]?.pieceSide?.name == if (white) "WHITE" else "BLACK"
        if (own) selected = sq
        else if (from != null && queue.size < 10) {
            queue = queue + (from.name + sq.name).lowercase()
            selected = null
        }
    }
    fun tap(sq: Square) {
        if (aiTurn) { premove(sq); return }
        val hits = legal.filter { it.from == selected && it.to == sq }
        when {
            hits.size == 1 -> play(hits[0])
            hits.size > 1 -> promotions = hits
            else -> selected = sq.takeIf { s -> legal.any { it.from == s } }
        }
    }

    val seen = remember { intArrayOf(moves.size) }
    val slide = remember(history) {
        val forward = moves.size > seen[0] && !dropped[0]
        dropped[0] = false
        seen[0] = moves.size
        Animatable(if (forward) 0f else 1f)
    }
    LaunchedEffect(slide) { slide.animateTo(1f, tween(200)) }
    val moving by remember(slide) { derivedStateOf { slide.value < 1f } }
    val movers = remember(history) {
        moves.lastOrNull()?.let { uci ->
            val from = Square.valueOf(uci.substring(0, 2).uppercase())
            val to = Square.valueOf(uci.substring(2, 4).uppercase())
            val list = mutableListOf(from to to)
            val files = to.ordinal % 8 - from.ordinal % 8
            if (board.getPiece(to).pieceType?.name == "KING" && kotlin.math.abs(files) == 2) {
                val start = from.ordinal / 8 * 8
                list.add(Square.squareAt(start + if (files > 0) 7 else 0) to
                    Square.squareAt(start + if (files > 0) 5 else 3))
            }
            list
        } ?: emptyList()
    }
    val turned = flipped != (ai && !white)
    fun column(sq: Square) = if (turned) 7 - sq.ordinal % 8 else sq.ordinal % 8
    fun line(sq: Square) = if (turned) sq.ordinal / 8 else 7 - sq.ordinal / 8
    fun squareAt(p: Offset, width: Int): Square? {
        val c = width / 8f
        val x = (p.x / c).toInt()
        val y = (p.y / c).toInt()
        if (p.x < 0 || p.y < 0 || x > 7 || y > 7) return null
        return Square.squareAt((if (turned) y else 7 - y) * 8 + if (turned) 7 - x else x)
    }
    val check = checkedKing(board)
    val status = if (resigned.isNotEmpty())
        "$resigned resigned: " + (if (resigned == "White") "Black" else "White") + " wins"
        else statusOf(board)
    LaunchedEffect(status) {
        if (moves.isNotEmpty() && (isOver(board) || resigned.isNotEmpty())) {
            kotlinx.coroutines.delay(700)
            val loser = resigned.ifEmpty {
                if (!board.isMated()) "" else if (board.sideToMove.name == "WHITE") "White" else "Black"
            }
            sounds.play(if (loser.isEmpty()) "draw"
                else if (ai && loser == (if (white) "White" else "Black")) "lose" else "win")
        }
    }
    LaunchedEffect(status) {
        val mated = board.isMated()
        val youWon = mated && (board.sideToMove.name == "WHITE") != white
        // Her own mating move is announced by herMove.
        if (ai && moves.isNotEmpty() && (resigned.isNotEmpty() || isOver(board)) && !(mated && !youWon))
            inbox.post(tina.ending(moves, resigned.isNotEmpty(), mated, youWon), true, true)
        if (moves.isNotEmpty() && (isOver(board) || resigned.isNotEmpty())) {
            val result = when {
                resigned == "White" -> "0-1"
                resigned == "Black" -> "1-0"
                !board.isMated() -> "1/2-1/2"
                board.sideToMove.name == "WHITE" -> "0-1"
                else -> "1-0"
            }
            val you = if (ai) "You" else "White"
            val them = if (ai) "Chery Tina" else "Black"
            saveGame(context, Record(System.currentTimeMillis(), if (ai && !white) them else you,
                if (ai && !white) you else them, result, moves))
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row {
            TextButton(onClick = onMenu) { Text("\u2190 Menu") }
            TextButton(onClick = { drawing = !drawing; selected = null }) { Text("Draw: ${if (drawing) "On" else "Off"}") }
            if (drawn.isNotEmpty()) TextButton(onClick = { drawn = emptyList() }) { Text("Clear") }
            TextButton(onClick = { sounds.play("click"); settings = true }) { Text("\u2699") }
        }
        // Fixed height: nothing in here can push the board.
        Column(Modifier.height(176.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (check != null && !board.isMated()) "CHECK! $status" else status,
                color = if (check != null) Color(0xFFFF5C5C) else Color.Unspecified)
            if (ai) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Portrait(124)
                    Text(if (aiTurn && error.isEmpty()) "Thinking\u2026" else eval,
                        style = MaterialTheme.typography.labelSmall)
                }
                Card(Modifier.padding(6.dp).fillMaxWidth().fillMaxHeight()) {
                    val talk = if (error.isNotEmpty()) error else inbox.current?.text ?: ""
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(10.dp)) {
                        Text("CHERY TINA \u00B7 ${level.label}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary)
                        Crossfade(talk, animationSpec = tween(300), label = "talk") { Text(it) }
                        if (inbox.current != null) Text("\u2715", Modifier.align(Alignment.End)
                            .clickable { inbox.dismiss() }.padding(8.dp))
                    }
                }
            }
        }
        BoardFrame(turned, bar?.second, bar?.first != history, Modifier.widthIn(max = minOf(560, LocalConfiguration.current.screenHeightDp / 2).dp).fillMaxWidth()) {
          BoxWithConstraints(Modifier.fillMaxSize()) {
            val cell = maxWidth / 8
            val glyph = with(LocalDensity.current) { (cell * 0.72f).toSp() }
            Column(Modifier.pointerInput(history, turned, resigned) {
                detectDragGestures(
                    onDragStart = { p ->
                        val sq = squareAt(p, size.width)
                        val mine = sq != null && board.getPiece(sq).pieceSide?.name == if (white) "WHITE" else "BLACK"
                        if (if (aiTurn) mine else legal.any { it.from == sq }) { drag = sq; selected = sq; finger = p }
                    },
                    onDrag = { change, _ -> if (drag != null) { change.consume(); finger = change.position } },
                    onDragCancel = { drag = null },
                    onDragEnd = {
                        val from = drag
                        if (from != null) {
                            val to = squareAt(finger, size.width)
                            val hits = legal.filter { it.from == from && it.to == to }
                            if (aiTurn) {
                                if (to != null) { premove(from); premove(to) }
                                drag = null
                            } else                            if (hits.size == 1) { dropped[0] = true; drag = null; play(hits[0]) }
                            else if (hits.size > 1) { drag = null; promotions = hits }
                            else scope.launch {
                                val c = size.width / 8f
                                val home = Offset((column(from) + 0.5f) * c, (line(from) + 0.5f) * c)
                                animate(Offset.VectorConverter, finger, home, animationSpec = tween(150)) { v, _ -> finger = v }
                                drag = null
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
                        val base = if ((rank + file) % 2 == 0) Color(0xFF5B4B8A) else Color(0xFFB9B0D6)
                        val symbol = glyphOf(piece)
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
                            Text(if (sq == drag || moving && movers.any { it.second == sq }) "" else symbol, Modifier.align(Alignment.Center), fontSize = glyph,
                                color = if (piece.pieceSide?.name == "WHITE") Color.White else Color.Black)
                        }
                    }
                }
            }
            if (moving) movers.forEach { (from, to) ->
                val piece = board.getPiece(to)
                Box(Modifier.offset {
                    val c = cell.toPx()
                    val t = slide.value
                    IntOffset(((column(from) + (column(to) - column(from)) * t) * c).toInt(),
                        ((line(from) + (line(to) - line(from)) * t) * c).toInt())
                }.size(cell), contentAlignment = Alignment.Center) {
                    Text(glyphOf(piece), fontSize = glyph,
                        color = if (piece.pieceSide?.name == "WHITE") Color.White else Color.Black)
                }
            }
            val marked = labels.keys.filter { it < moves.size }.maxOrNull()
            if (marked != null && !moving) {
                val to = Square.valueOf(moves[marked].substring(2, 4).uppercase())
                val taken = marked < moves.lastIndex && moves.last().substring(2, 4) == moves[marked].substring(2, 4)
                if (!taken) {
                    val (mark, tint) = badgeOf(labels.getValue(marked))
                    Box(Modifier.offset(cell * column(to) + cell * 0.66f, cell * line(to))
                        .size(cell * 0.34f).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                        Text(mark, color = Color.White, fontSize = glyph * 0.25f)
                    }
                }
            }
            if (tips.isNotEmpty()) ArrowCanvas(tips.map { it.move }, turned, Modifier.size(maxWidth))
            if (queue.isNotEmpty()) MarkLayer(queue, turned, Color(0xB0FF8A3D), Modifier.size(maxWidth))
            if (drawing || drawn.isNotEmpty()) MarkLayer(drawn, turned, Color(0xC0C77DFF), Modifier.size(maxWidth),
                if (drawing) ({ mark: String -> drawn = if (mark in drawn) drawn - mark else drawn + mark }) else null)
            drag?.let { from ->
                val piece = board.getPiece(from)
                Box(Modifier.offset {
                    val half = cell.toPx() / 2
                    IntOffset((finger.x - half).toInt(), (finger.y - half).toInt())
                }.size(cell), contentAlignment = Alignment.Center) {
                    Text(glyphOf(piece), fontSize = glyph,
                        color = if (piece.pieceSide?.name == "WHITE") Color.White else Color.Black)
                }
            }
        }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
        if (ai) Row {
            TextButton(enabled = !aiTurn && legal.isNotEmpty(), onClick = { help(false) }) { Text("Hint") }
            TextButton(enabled = !aiTurn && legal.isNotEmpty(), onClick = { help(true) }) { Text("Show best moves") }
            TextButton(enabled = tips.isNotEmpty(), onClick = { tips = emptyList() }) { Text("Hide") }
        }
        if (queue.isNotEmpty()) {
            Text("Premoves ${queue.size}/10 (tap one to remove it)")
            queue.forEachIndexed { i, q ->
                TextButton(onClick = { queue = queue.filterIndexed { j, _ -> j != i } }) { Text("${i + 1}. ${q.take(2)}-${q.drop(2)}  \u2715") }
            }
            TextButton(onClick = { queue = emptyList() }) { Text("Clear premoves") }
        }
        tips.forEachIndexed { i, tip ->
            val points = tip.score * if (moves.size % 2 == 0) 1 else -1
            val value = if (kotlin.math.abs(points) > 9000) "mate" else "%+.2f".format(points / 100.0)
            OutlinedButton(onClick = { inbox.post(idea(moves, tip.move), important = true, now = true) }) {
                Text("${i + 1}. ${sanOf(moves + tip.move).last()}  $value")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(enabled = moves.isNotEmpty(), onClick = {
                val count = if (ai && !aiTurn && moves.size >= 2) 2 else 1
                redo = if (ai) "" else (words(redo) + moves.last()).joinToString(" ")
                queue = emptyList(); history = moves.dropLast(count).joinToString(" "); resigned = ""; eval = ""
                marks = labels.filterKeys { it < moves.size - count }.entries.joinToString(";") { "${it.key}=${it.value}" }
                prefs.edit().putString("marks", marks).apply(); clear()
            }) { Text("Undo") }
            TextButton(enabled = !ai && redo.isNotEmpty(), onClick = {
                history = (moves + words(redo).last()).joinToString(" ")
                redo = words(redo).dropLast(1).joinToString(" "); clear()
            }) { Text("Redo") }
        }
        }
    }

    if (settings) AlertDialog(
        onDismissRequest = { settings = false },
        title = { Text("Game settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SoundSettings()
                TextButton(onClick = { settings = false; askRestart = true }) { Text("Restart game") }
                TextButton(enabled = legal.isNotEmpty(), onClick = { settings = false; askResign = true }) { Text("Resign") }
                TextButton(onClick = { flipped = !flipped }) { Text("Flip board") }
                TextButton(onClick = { strength = (strength + 1) % 3 }) { Text("Vibration: " + listOf("Off", "Low", "High")[strength]) }
            }
        },
        confirmButton = { TextButton(onClick = { settings = false }) { Text("Close") } })

    if (askRestart) AlertDialog(
        onDismissRequest = { askRestart = false },
        title = { Text("Restart this game?") },
        confirmButton = { TextButton(onClick = {
            history = ""; redo = ""; resigned = ""; eval = ""; error = ""; marks = ""; prefs.edit().remove("marks").apply(); clear()
            queue = emptyList(); drawn = emptyList(); inbox.clear(); askRestart = false
        }) { Text("Restart") } },
        dismissButton = { TextButton(onClick = { askRestart = false }) { Text("Cancel") } })

    if (askResign) AlertDialog(
        onDismissRequest = { askResign = false },
        title = { Text("Resign this game?") },
        text = { Text(if (ai) "Chery Tina wins." else "The side to move resigns.") },
        confirmButton = { TextButton(onClick = {
            queue = emptyList(); resigned = if (if (ai) white else board.sideToMove.name == "WHITE") "White" else "Black"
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

private fun glyphOf(piece: Piece) = when (piece.pieceType?.name) {
    "KING" -> "\u265A"; "QUEEN" -> "\u265B"; "ROOK" -> "\u265C"
    "BISHOP" -> "\u265D"; "KNIGHT" -> "\u265E"; "PAWN" -> "\u265F\uFE0E"
    else -> ""
}

private fun badgeOf(label: String) = when (label) {
    "Best" -> "\u2605" to Color(0xFF2E9E5B)
    "Excellent", "Good" -> "\u2713" to Color(0xFF3B7DD8)
    "Brilliant" -> "!!" to Color(0xFF00A6A6)
    "Great" -> "!" to Color(0xFF2F6FED)
    "Book" -> "B" to Color(0xFF8D6E63)
    "Miss" -> "\u00D7" to Color(0xFF8E24AA)
    "Inaccuracy" -> "?!" to Color(0xFFB8860B)
    "Mistake" -> "?" to Color(0xFFE06C1F)
    else -> "??" to Color(0xFFD32F2F)
}
