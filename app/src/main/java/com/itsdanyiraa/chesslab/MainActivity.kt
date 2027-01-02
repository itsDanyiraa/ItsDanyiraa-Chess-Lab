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
                primary = Color(0xFFA855F7), onPrimary = Color.White, background = Color(0xFF0A0616),
                surface = Color(0xFF0F0920), surfaceVariant = Color(0xFF1C1038), outline = Color(0xFF7C3AED))) {
                Surface(Modifier.fillMaxSize()) { App() }
            }
        }
    }
}

private fun words(s: String) = s.split(" ").filter { it.isNotEmpty() }

@Composable
fun GameScreen(ai: Boolean, onReview: () -> Unit, onMenu: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game", 0) }
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    var history by remember { mutableStateOf(prefs.getString("history", "")!!) }
    var redo by remember { mutableStateOf(prefs.getString("redo", "")!!) }
    var resigned by remember { mutableStateOf(prefs.getString("resigned", "")!!) }
    var strength by remember { mutableStateOf(prefs.getInt("strength", 2)) }
    var askResign by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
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
    val gameElo = remember { prefs.getInt("gameElo", 0) }
    val power = remember { if (gameElo > 0) strengthFor(gameElo) else level.strength() }
    var ratingNote by remember { mutableStateOf("") }
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    val aiTurn = ai && legal.isNotEmpty() && (board.sideToMove.name == "WHITE") != white
    var error by remember { mutableStateOf("") }
    var eval by remember { mutableStateOf("") }
    // Reading every saved game takes a while in a large library, so it happens in the background.
    val remembered by produceState(emptyList<Habit>()) {
        if (ai) value = withContext(Dispatchers.Default) {
            runCatching { habits(since(loadGames(context), prefs.getLong("memorySince", 0))) }.getOrDefault(emptyList())
        }
    }
    val wing = attackedWing(remembered)
    val inbox = remember { Inbox("You're playing ${if (white) "White" else "Black"}. " +
        (if (ai) memory(since(loadGames(context), prefs.getLong("memorySince", 0))) ?: "Good luck!" else "Good luck!")) }
    // One recurring weakness for this colour, worked out in the background and only at the start of a game.
    LaunchedEffect(Unit) {
        if (!ai || !prefs.getString("history", "").isNullOrEmpty()) return@LaunchedEffect
        val words = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                val games = since(loadGames(context), prefs.getLong("memorySince", 0))
                val events = tactics(games) { cachedPlies(context, it) }
                val colour = if (white) 0 else 1
                weaknesses(games, events, events.map { it.time }.toSet(), colour)
                    .firstNotNullOfOrNull { growthWords(it, games.size) }
                    ?: strengths(events, colour).firstOrNull()?.let { strengthWords(it, games.size) }
            }.getOrNull()
        }
        if (words != null && prefs.getString("history", "").isNullOrEmpty()) inbox.post(words, true)
    }
    val known = remember(remembered) { remembered.map { it.key }.toSet() }
    val mentioned = remember { mutableSetOf<String>() }
    val earlierSlips = remember { pastSlips(if (ai) since(loadGames(context), prefs.getLong("memorySince", 0)) else emptyList()) }
    val recalled = remember { mutableSetOf<String>() }
    val tina = remember { Persona() }
    val voice = remember { Voice(loadGames(context).size) }
    LaunchedEffect(history) { inbox.moved(history.split(" ").count { it.isNotEmpty() }) }
    // At most two memories a game, and only about your own move.
    LaunchedEffect(history, known) {
        val line = history.split(" ").filter { it.isNotEmpty() }
        if (ai && line.isNotEmpty() && (line.size % 2 == 1) == white && mentioned.size < 2)
            remark(known, line, (System.currentTimeMillis() / 1000 % 97).toInt())?.let { (key, text) ->
                if (mentioned.add(key)) inbox.post(text, true)
            }
    }
    // Links what just happened to your saved games: each habit once, three a game at most.
    LaunchedEffect(history) {
        val line = history.split(" ").filter { it.isNotEmpty() }
        if (ai && recalled.size < 3) pastRemark(line, white, earlierSlips, line.size / 2)?.let { (key, text) ->
            if (recalled.add(key)) inbox.post(text, true)
        }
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
    fun unrate() {
        if (prefs.getBoolean("adaptiveGame", false)) {
            prefs.edit().putBoolean("adaptiveGame", false).apply()
            ratingNote = "This game is now unrated because you used help or undo."
        }
    }
    fun help(reveal: Boolean) {
        unrate()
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
            catch (e: Exception) { error = "I lost my train of thought: the engine stopped (${e.message}). Reopen the game from the menu." }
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
            after.isMated() -> { buzz(0, 300, 100, 300) }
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
                var herSlip = false
                if (past.isNotEmpty()) {
                    val earlier = withContext(Dispatchers.IO) { engine.top(past.dropLast(1)) }
                    val theirs = rate(past, earlier, -before.score)
                    marks = marks + ";${past.lastIndex}=$theirs"
                    prefs.edit().putString("marks", marks).apply()
                    herSlip = theirs in listOf("Inaccuracy", "Mistake", "Blunder", "Missed Win")
                }
                // A genuine surprise replaces the usual coaching line, so she never says both.
                val surprise = react(moves, lines, -after.score, label, herSlip, false, voice)
                if (surprise != null) inbox.post(surprise.text, true)
                else tina.yourMove(moves, label, -after.score) { coach(moves, label, before.score, -after.score, after.move) }
                    ?.let { inbox.post(it.first, it.second) }
                val whiteScore = after.score * if (moves.size % 2 == 0) 1 else -1
                eval = if (kotlin.math.abs(whiteScore) > 9000) "forced mate" else "%+.2f".format(whiteScore / 100.0)
            }
            val reply = withContext(Dispatchers.IO) {
                val picked = engine.think(moves, power, wing, known)
                if (power.slack == 0) engine.steady(moves, picked) else picked
            }
            kotlinx.coroutines.delay(600L + (0L..600L).random() + minOf(legal.size, 40) * 8L)
            val next = boardOf(moves + reply)
            val yours = if (moves.isEmpty()) 0 else -withContext(Dispatchers.IO) { engine.analyse(moves) }.score
            play(legal.first { it.toString() == reply })
            tina.herMove(moves + reply, yours)?.let { inbox.post(it.first, it.second) }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = "I lost my train of thought: the engine stopped (${e.message}). Reopen the game from the menu." }
    }
    var mood by remember { mutableStateOf(Mood.CALM) }
    val herScore = remember { intArrayOf(0) }
    var bar by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(history) {
        val key = history
        val value = terminalScore(board) ?: try {
            val score = withContext(Dispatchers.IO) { engine.analyse(moves) }.score
            score * if (moves.size % 2 == 0) 1 else -1
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { null }
        bar = value?.let { key to it }
        if (ai && value != null) {
            val hers = if (white) -value else value
            val next = nextMood(mood, herScore[0], hers, board.isKingAttacked(), isOver(board))
            herScore[0] = hers
            // She remarks on a change of mood only if nothing else was said about this move.
            if (next != mood && !isOver(board) && (inbox.current?.ply ?: 0) < moves.size - 1)
                inbox.post(next.line(moves.size))
            mood = next
        }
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

    val turned = flipped != (ai && !white)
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
        if (ai && moves.isNotEmpty() && (resigned.isNotEmpty() || isOver(board)))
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
            val change = saveGame(context, Record(System.currentTimeMillis(), if (ai && !white) them else you,
                if (ai && !white) you else them, result, moves))
            if (change != null) ratingNote = change
        }
    }

    val toolbar: @Composable () -> Unit = {
        Row {
            TextButton(onClick = onMenu) { Text("\u2190 Menu") }
            TextButton(onClick = { drawing = !drawing; if (!drawing) drawn = emptyList(); selected = null }) { Text("Draw: ${if (drawing) "On" else "Off"}") }
            if (drawn.isNotEmpty()) TextButton(onClick = { drawn = emptyList() }) { Text("Clear") }
            TextButton(onClick = { sounds.play("click"); settings = true }) { Text("\u2699") }
        }
    }
    val panel: @Composable () -> Unit = {
        // Fixed height: nothing in here can push the board.
        Column((if (ai) Modifier.heightIn(min = 140.dp, max = 220.dp) else Modifier.height(32.dp)).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (check != null && !board.isMated()) "CHECK! $status" else status,
                color = if (check != null) Color(0xFFFF5C5C) else Color.Unspecified)
            if (ai) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.border(3.dp, Color(mood.color), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.BottomCenter) {
                        Portrait(104, mood.title)
                        Text(if (aiTurn && error.isEmpty()) "Thinking\u2026" else if (isOver(board)) mood.title else "${mood.title}  $eval",
                            Modifier.background(Color(0xCC0A0616)).padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                Card(Modifier.padding(6.dp).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = BrandPanel),
                    border = androidx.compose.foundation.BorderStroke(2.dp, Color(mood.color))) {
                    val ended = isOver(board) || resigned.isNotEmpty()
                    val talk = error.ifEmpty { inbox.current?.text.orEmpty() }
                        .ifBlank { if (ended) status else if (aiTurn) "Let me think." else "Your move." }
                    val talkScroll = rememberScrollState()
                    LaunchedEffect(talk) { talkScroll.scrollTo(0) }
                    Column(Modifier.verticalScroll(talkScroll).padding(8.dp)) {
                        Text("Tina", style = MaterialTheme.typography.titleSmall)
                        Text(if (gameElo > 0) "Matched strength $gameElo" else level.label, style = MaterialTheme.typography.labelSmall,
                            color = Color(mood.color))
                        Crossfade(talk, animationSpec = tween(300), label = "talk") { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        if (inbox.current != null) Text("\u2715", Modifier.align(Alignment.End)
                            .clickable { inbox.dismiss() }.padding(8.dp))
                    }
                }
            }
        }
    }
    val boardArea: @Composable (Modifier) -> Unit = { size ->
        BoardFrame(turned, bar?.second, bar?.first != history, size) {
            ChessBoard(moves, turned, selected, legal, check, onTap = { tap(it) },
                onDragStart = { sq ->
                    val mine = board.getPiece(sq).pieceSide?.name == if (white) "WHITE" else "BLACK"
                    val allowed = if (aiTurn) mine else legal.any { it.from == sq }
                    if (allowed) selected = sq
                    allowed
                },
                onDrop = { from, to ->
                    if (aiTurn) {
                        if (to != null) { premove(from); premove(to) }
                        false
                    } else {
                        val hits = legal.filter { it.from == from && it.to == to }
                        if (hits.size > 1) promotions = hits
                        if (hits.size == 1) play(hits[0])
                        hits.size == 1
                    }
                }) { cell, glyph, moving ->
            fun column(sq: Square) = if (turned) 7 - sq.ordinal % 8 else sq.ordinal % 8
            fun line(sq: Square) = if (turned) sq.ordinal / 8 else 7 - sq.ordinal / 8
            val marked = labels.keys.filter { it < moves.size }.maxOrNull()
            if (marked != null && !moving) {
                val to = Square.valueOf(moves[marked].substring(2, 4).uppercase())
                val taken = marked < moves.lastIndex && moves.last().substring(2, 4) == moves[marked].substring(2, 4)
                if (!taken) {
                    val (mark, tint) = badgeOf(labels.getValue(marked))
                    val art = badgeArt(labels.getValue(marked))
                    // A little larger than the old dot, so the artwork can be recognised.
                    if (art != null) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(art), labels.getValue(marked),
                        Modifier.offset(cell * column(to) + cell * 0.54f, cell * line(to)).size(cell * 0.46f))
                    else Box(Modifier.offset(cell * column(to) + cell * 0.66f, cell * line(to))
                        .size(cell * 0.34f).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                        Text(mark, color = Color.White, fontSize = glyph * 0.25f)
                    }
                }
            }
            if (tips.isNotEmpty()) ArrowCanvas(tips.map { it.move }, turned, Modifier.size(cell * 8))
            if (queue.isNotEmpty()) MarkLayer(queue, turned, Color(0xB0FF8A3D), Modifier.size(cell * 8))
            if (drawing || drawn.isNotEmpty()) MarkLayer(drawn, turned, Color(0xC0C77DFF), Modifier.size(cell * 8),
                if (drawing) ({ mark: String -> drawn = if (mark in drawn) drawn - mark else drawn + mark }) else null)
            }
        }
    }
    val controls: @Composable (Modifier) -> Unit = { rest ->
        Column(rest.fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
        MaterialPanel(moves, turned)
        if (ai) Text("Undo makes this game unrated. Look back does not.", style = MaterialTheme.typography.labelSmall)
        if (ai) Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { help(false) }, enabled = !aiTurn && legal.isNotEmpty(), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Hint", maxLines = 1) }
            FilledTonalButton(onClick = { help(true) }, enabled = !aiTurn && legal.isNotEmpty(), modifier = Modifier.weight(1.8f),
                contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Show best moves", maxLines = 1) }
            FilledTonalButton(onClick = { tips = emptyList() }, enabled = tips.isNotEmpty(), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Hide", maxLines = 1) }
        }
        if (ratingNote.isNotEmpty()) Text(ratingNote)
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
        var askUndo by remember { mutableStateOf(false) }
        val undo: () -> Unit = {
                val count = if (ai && !aiTurn && moves.size >= 2) 2 else 1
                redo = if (ai) "" else (words(redo) + moves.last()).joinToString(" ")
                unrate(); queue = emptyList(); history = moves.dropLast(count).joinToString(" "); resigned = ""; eval = ""
                marks = labels.filterKeys { it < moves.size - count }.entries.joinToString(";") { "${it.key}=${it.value}" }
                prefs.edit().putString("marks", marks).apply(); clear()
        }
        if (askUndo) AlertDialog(onDismissRequest = { askUndo = false },
            title = { Text("Undo this move?") },
            text = { Text("This game will become unrated. Look back shows earlier positions without that.") },
            confirmButton = { TextButton(onClick = { askUndo = false; undo() }) { Text("Undo, unrated") } },
            dismissButton = { TextButton(onClick = { askUndo = false }) { Text("Cancel") } })
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(enabled = moves.isNotEmpty(), onClick = {
                if (ai && prefs.getBoolean("adaptiveGame", false)) askUndo = true else undo()
            }) { Text("Undo") }
            TextButton(enabled = !ai && redo.isNotEmpty(), onClick = {
                history = (moves + words(redo).last()).joinToString(" ")
                redo = words(redo).dropLast(1).joinToString(" "); clear()
            }) { Text("Redo") }
        }
        }
    }

    val screen = LocalConfiguration.current
    val root = Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)
    if (screen.screenWidthDp > screen.screenHeightDp) Row(root, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        boardArea(Modifier.width(minOf(screen.screenHeightDp - 56, screen.screenWidthDp / 2).dp))
        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            toolbar(); panel(); controls(Modifier.weight(1f))
        }
    } else Column(root, horizontalAlignment = Alignment.CenterHorizontally) {
        toolbar(); panel()
        boardArea(Modifier.widthIn(max = minOf(560, screen.screenHeightDp / 2).dp).fillMaxWidth())
        controls(Modifier.weight(1f))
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
            history = ""; redo = ""; resigned = ""; eval = ""; error = ""; marks = ""; prefs.edit().remove("marks").putString("savedMoves", "").apply(); clear()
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

    LaunchedEffect(isOver(board) || resigned.isNotEmpty()) {
        showEnd = false
        if (moves.isNotEmpty() && (isOver(board) || resigned.isNotEmpty())) {
            kotlinx.coroutines.delay(900)
            showEnd = true
        }
    }
    if (showEnd) {
        val loser = resigned.ifEmpty {
            if (!board.isMated()) "" else if (board.sideToMove.name == "WHITE") "White" else "Black" }
        val outcome = if (loser.isEmpty()) "draw" else if (!ai) "mate"
            else if (loser == (if (white) "White" else "Black")) "lose" else "win"
        EndGameDialog(ai, outcome, status, moves.size, ratingNote, onReview = { showEnd = false; onReview() },
            onMenu = { showEnd = false; onMenu() }, onBoard = { showEnd = false })
    }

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

private fun badgeOf(label: String) = when (label) {
    "Best" -> "\u2605" to Color(0xFF2E9E5B)
    "Excellent", "Good" -> "\u2713" to Color(0xFF3B7DD8)
    "Brilliant" -> "!!" to Color(0xFF00A6A6)
    "Great" -> "!" to Color(0xFF2F6FED)
    "Book" -> "B" to Color(0xFF8D6E63)
    "Missed Win" -> "\u00D7" to Color(0xFF8E24AA)
    "Inaccuracy" -> "?!" to Color(0xFFB8860B)
    "Mistake" -> "?" to Color(0xFFE06C1F)
    else -> "??" to Color(0xFFD32F2F)
}
