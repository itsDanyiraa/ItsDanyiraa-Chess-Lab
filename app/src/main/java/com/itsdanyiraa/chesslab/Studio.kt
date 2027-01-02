package com.itsdanyiraa.chesslab

import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val panelColor = Color(0xFF1C1038)

private fun look(engine: Engine, moves: List<String>): List<Line> {
    val board = boardOf(moves)
    return if (isOver(board)) listOf(Line("", if (board.isMated) -10000 else 0)) else engine.top(moves)
}

internal fun measure(engine: Engine, line: List<String>): Ply {
    val before = look(engine, line.dropLast(1))
    val next = look(engine, line)
    val after = -next.first().score
    return Ply(rate(line, before, after), before.first().move, before.first().score, after,
        before.map { it.move }, next.first().move, next.first().pv)
}

@Composable
private fun Coach(mood: Mood, text: String) = Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)
    .background(panelColor, RoundedCornerShape(16.dp)).padding(8.dp)) {
    Portrait(72, mood.title)
    Crossfade(text, Modifier.padding(start = 8.dp), label = "coach") { Text(it, style = MaterialTheme.typography.bodyMedium) }
}

/** Review, analysis and What If on one board. The saved game is only read. */
@Composable
fun Studio(game: Record, onBack: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    var plies by remember { mutableStateOf<List<Ply>>(emptyList()) }
    var shown by remember { mutableStateOf(0) }
    var tried by remember { mutableStateOf<List<String>>(emptyList()) }
    var branch by remember { mutableStateOf<Pair<List<String>, Ply>?>(null) }
    var tab by remember { mutableStateOf(0) }
    var turned by remember { mutableStateOf(game.white == "Chery Tina") }
    var side by remember { mutableStateOf(if (game.white == "Chery Tina") 1 else 0) }
    var category by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    var picked by remember(shown, tried) { mutableStateOf<Square?>(null) }
    var promotions by remember(shown, tried) { mutableStateOf<List<Move>>(emptyList()) }

    LaunchedEffect(game) {
        try {
            val file = java.io.File(context.filesDir, "analysis/${game.time}.txt")
            val saved = if (file.exists()) decodeAnalysis(game.moves, file.readText()) else null
            if (saved != null) plies = saved
            else {
                for (i in game.moves.indices) plies = plies + withContext(Dispatchers.IO) { measure(engine, game.moves.take(i + 1)) }
                runCatching { writeSafely(file, encodeAnalysis(game.moves, plies)) }
            }
            addPuzzles(context, plies.mapIndexedNotNull { i, p ->
                val yours = "Stockfish" !in listOf(game.white, game.black) && (if (i % 2 == 0) game.white else game.black) != "Chery Tina"
                if (yours && worthLearning(p.label, p.best, game.moves[i], p.before, p.after))
                    Puzzle(game.moves.take(i), p.best, game.moves[i]) else null
            })
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true }
    }

    val line = game.moves.take(shown) + tried
    LaunchedEffect(line) {
        if (tried.isNotEmpty()) try { branch = line to withContext(Dispatchers.IO) { measure(engine, line) } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true }
    }
    val board = boardOf(line)
    val current = if (tried.isEmpty()) plies.getOrNull(shown - 1) else branch?.takeIf { it.first == line }?.second
    val original = plies.getOrNull(shown)
    val sign = if (line.size % 2 == 1) 1 else -1
    val score = terminalScore(board) ?: current?.let { it.after * sign }
        ?: if (tried.isEmpty()) original?.let { it.before * if (shown % 2 == 0) 1 else -1 } else null
    val legal = if (isOver(board)) emptyList() else board.legalMoves()
    // Ideas are the best moves in the position on the board.
    var ideas by remember(line) { mutableStateOf<List<Line>>(emptyList()) }
    LaunchedEffect(line, plies.size == game.moves.size) {
        if (plies.size == game.moves.size && !isOver(board)) runCatching {
            ideas = withContext(Dispatchers.IO) { engine.top(line) }
        }
    }

    fun go(n: Int) { tried = emptyList(); shown = n.coerceIn(0, game.moves.size) }
    fun play(uci: String) {
        if (tried.isEmpty() && game.moves.getOrNull(shown) == uci) shown++ else tried = tried + uci
    }
    fun attempt(a: Square, b: Square?): Boolean {
        val found = legal.filter { it.from == a && it.to == b }
        if (found.size > 1) promotions = found
        if (found.size == 1) play(found[0].toString())
        return found.size == 1
    }

    // A move tried here is yours; otherwise it belongs to whoever had that colour in the saved game.
    val owner = if (tried.isNotEmpty()) "You" else if ((line.size - 1) % 2 == 0) game.white else game.black
    val advice = remember(line, current, owner) { current?.let { advise(line, it, owner) } }
    val known by produceState(emptyList<Weakness>(), game) {
        value = withContext(Dispatchers.Default) {
            runCatching { growth(mistakeThemes(loadGames(context).filter { it.time < game.time }) { cachedPlies(context, it) }) }
                .getOrDefault(emptyList())
        }
    }
    val text = when {
        failed -> "I couldn't analyse this one, so I won't guess."
        line.isEmpty() -> "Step through the game, or move a piece to try your own idea."
        advice == null -> if (tried.isEmpty()) "Let me study the game first…" else "Interesting choice. Let's see how this changes things…"
        tried.isEmpty() -> advice.text + listOfNotNull(current?.let { pawnNote(line.dropLast(1), line.last(), it.after) }, overloaded(line.dropLast(1), line.last()), backRank(line.dropLast(1), line.last()),
            // Your own repeated mistakes get the longer explanation.
            if (current?.label in badLabels && (if (line.size % 2 == 1) game.white else game.black) == "You") deeper(advice.theme, known, line.size) else null).joinToString("") { " $it" }
        else -> "Your variation. " + advice.text
    }
    val mood = when (current?.label) {
        null -> Mood.FOCUSED
        "Brilliant", "Great" -> Mood.SURPRISED
        "Blunder" -> Mood.DISAPPOINTED
        "Mistake", "Missed Win" -> Mood.CAUTIOUS
        "Best" -> Mood.HAPPY
        else -> Mood.CALM
    }

    // The opponent's other defences, asked for once per position.
    var defences by remember(line) { mutableStateOf<List<Line>>(emptyList()) }
    LaunchedEffect(line, ideas) {
        val first = ideas.firstOrNull()?.move.orEmpty()
        if (first.isNotEmpty() && !isOver(boardOf(line + first))) runCatching {
            defences = withContext(Dispatchers.IO) { engine.top(line + first) }
        }
    }
    val explained = if (tab == 1) emptyList()
        else current?.let { steps(line, it.label, it.best, it.reply) }.orEmpty() +
            ideas.firstOrNull()?.let { pvSteps(line, it.pv, it.score, defences) }.orEmpty()
    // Start on the move her words name.
    var chosen by remember(line, explained.size) {
        val named = explained.indexOfFirst { it.title.startsWith("Better") && text.contains("${it.san} was") }
        mutableStateOf(if (named >= 0) named else explained.indexOfFirst { text.contains(it.san) }.coerceAtLeast(0))
    }
    val step = explained.getOrNull(chosen)
    val boardArea: @Composable (Modifier) -> Unit = { size ->
        Column(size) {
        BoardFrame(turned, score, false, Modifier.fillMaxWidth()) {
            val shownLine = step?.moves ?: line
            ChessBoard(shownLine, turned, picked, if (shownLine == line) legal else emptyList(), checkedKing(boardOf(shownLine)),
                onTap = { sq -> val from = picked
                    if (from != null && legal.any { it.from == from && it.to == sq }) attempt(from, sq)
                    else picked = sq.takeIf { s -> legal.any { it.from == s } } },
                onDragStart = { sq -> val ok = legal.any { it.from == sq }; if (ok) picked = sq; ok },
                onDrop = { a, b -> attempt(a, b) }) { cell, _, moving ->
                val reveal = discoveredArrow(line)
                val arrows = (if (tab == 1) ideas.map { it.move } else emptyList()) + listOfNotNull(reveal)
                // These belong to the position after the move, so hide them while an earlier one is shown.
                if (!moving && arrows.isNotEmpty() && shownLine == line) ArrowCanvas(arrows, turned, Modifier.size(cell * 8))
                if (!moving && step != null) {
                    MarkLayer(step.marks - step.follow.toSet(), turned, Color(step.colour), Modifier.size(cell * 8))
                    MarkLayer(step.follow, turned, Color(0xD0FFC107), Modifier.size(cell * 8))
                }
            }
        }
        if (explained.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState())) {
            explained.forEachIndexed { i, s ->
                TextButton(onClick = { picked = null; chosen = i }) { Text((if (i == chosen) "\u25CF " else "") + s.title) }
            }
            TextButton(onClick = { chosen = -1 }) { Text("Position") }
        }
        if (step != null && step.follow.isNotEmpty()) Text(
            (if (step.title.startsWith("Better")) "Purple: the recommended move" else "Red: the expected reply") + " · Amber: what it would then attack",
            style = MaterialTheme.typography.labelSmall)
        if (step != null && step.note.isNotEmpty()) Text(step.note, style = MaterialTheme.typography.bodyMedium)
        if (step != null && step.moves != line) Text("Showing the position before the move",
            style = MaterialTheme.typography.labelSmall)
        }
    }

    val details: @Composable (Modifier) -> Unit = { rest ->
        Column(rest.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = shown > 0 || tried.isNotEmpty(),
                    onClick = { if (tried.isEmpty()) go(shown - 1) else tried = tried.dropLast(1) }) { Text("◀") }
                Text(if (line.isEmpty()) "Start" else "${(line.size + 1) / 2}. ${sanOf(line).last()}  ${current?.label ?: ""}  ${score?.let { evalText(it) } ?: ""}",
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(enabled = tried.isEmpty() && shown < game.moves.size, onClick = { go(shown + 1) }) { Text("▶") }
                TextButton(onClick = { turned = !turned }) { Text("Flip") }
            }
            if (tried.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Variation, not your game", Modifier.weight(1f), color = Color(0xFFFFB74D))
                TextButton(onClick = { tried = emptyList() }) { Text("Back to game") }
            }
            if (plies.size < game.moves.size && !failed)
                LinearProgressIndicator({ plies.size / game.moves.size.toFloat() }, Modifier.fillMaxWidth())
            TabRow(tab, containerColor = Color.Transparent) {
                listOf("Moves", "Ideas", "Summary").forEachIndexed { i, name ->
                    Tab(tab == i, { tab = i; if (i == 2) tried = emptyList() }, text = { Text(name) })
                }
            }
            key(tab) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Coach(if (tab == 2) Mood.FOCUSED else mood,
                        if (tab != 2) text else if (plies.size < game.moves.size) "Still analysing. Your summary is nearly ready."
                        else insight(game.moves, plies, side, if (side == 0) game.white else game.black))
                    if (tab == 0) {
                        val sans = remember(game) { sanOf(game.moves) }
                        sans.indices.chunked(2).forEach { pair ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${pair.first() / 2 + 1}.", Modifier.width(32.dp))
                                pair.forEach { i ->
                                    FilterChip(shown == i + 1 && tried.isEmpty(), { go(i + 1) }, { Text(sans[i]) },
                                        Modifier.weight(1f).padding(end = 6.dp))
                                }
                            }
                        }
                        TextButton(onClick = { clipboard.setText(AnnotatedString(game.pgn())) }) { Text("Copy PGN") }
                    }
                    if (tab == 1) {
                        if (tried.isEmpty() && original != null) Text("Game continued ${sanOf(game.moves.take(shown + 1)).last()} (${evalText(original.after * if (shown % 2 == 0) 1 else -1)})")
                        if (tried.isNotEmpty() && original != null && current != null) Text(
                            "Game move ${sanOf(game.moves.take(shown + 1)).last()}: ${evalText(original.after * if (shown % 2 == 0) 1 else -1)}\n" +
                                "Your ${sanOf(game.moves.take(shown) + tried.first()).last()} line now: ${score?.let { evalText(it) }}")
                        Text("Tap an idea to try it", style = MaterialTheme.typography.labelMedium)
                        ideas.filter { it.move.isNotEmpty() }.forEach {
                            TextButton(onClick = { play(it.move) }) {
                                Text("${sanOf(line + it.move).last()}   ${evalText(whiteView(it.score, line.size))}" +
                                    if (it == ideas.first()) "  · top move" else "  · " + weaker(line, ideas.first().move, it.move, ideas.first().score - it.score))
                            }
                        }
                    }
                    if (tab == 2 && plies.size == game.moves.size) Summary(game, plies, side, category,
                        { side = it; category = "" }, { category = it }) { i -> go(i + 1); tab = 0 }
                }
            }
        }
    }

    val screen = LocalConfiguration.current
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back") }
            Text("${game.white} vs ${game.black}  ${game.result}", style = MaterialTheme.typography.titleSmall)
        }
        if (screen.screenWidthDp > screen.screenHeightDp) Row(Modifier.weight(1f)) {
            boardArea(Modifier.width(minOf(screen.screenHeightDp - 80, screen.screenWidthDp / 2).dp))
            details(Modifier.weight(1f).padding(start = 8.dp))
        } else {
            boardArea(Modifier.widthIn(max = (screen.screenHeightDp * 0.48f).dp).fillMaxWidth().align(Alignment.CenterHorizontally))
            details(Modifier.weight(1f))
        }
    }
    if (promotions.isNotEmpty()) PromotionDialog(promotions, { play(it.toString()) }) { promotions = emptyList() }
}

@Composable
private fun Summary(game: Record, plies: List<Ply>, side: Int, category: String,
    onSide: (Int) -> Unit, onCategory: (String) -> Unit, onJump: (Int) -> Unit) {
    if (plies.isEmpty()) return
    val both = listOf(0, 1).map { c -> plies.indices.filter { it % 2 == c } }
    val scores = both.map { own -> if (own.isEmpty()) 0.0 else own.map { accuracy(plies[it].before, plies[it].after) }.average() }
    val sans = remember(game) { sanOf(game.moves) }
    val loss = both.map { own -> if (own.isEmpty()) 0 else own.map {
        (plies[it].before.coerceIn(-1000, 1000) - plies[it].after.coerceIn(-1000, 1000)).coerceAtLeast(0) }.average().toInt() }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(game.white, game.black).forEachIndexed { c, name ->
            Column(Modifier.weight(1f).background(BrandPanel, RoundedCornerShape(18.dp)).padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                PieceImage(if (c == 0) "WHITE_KING" else "BLACK_KING", 30.dp)
                Text(name, style = MaterialTheme.typography.titleSmall)
                AccuracyRing(scores[c].toInt(), if (c == 0) BrandViolet else BrandLilac)
                Text("accuracy", style = MaterialTheme.typography.labelSmall)
                Text("${loss[c]} cp average loss", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    val labels = listOf("Brilliant" to 0xFF26C6DA, "Great" to 0xFF5C9DFF, "Book" to 0xFFC8A27A, "Best" to 0xFF6EE7B0,
        "Excellent" to 0xFF8BD17C, "Good" to 0xFFB5C99A, "Inaccuracy" to 0xFFFFD54F, "Mistake" to 0xFFFF9F43,
        "Blunder" to 0xFFFF6B81, "Missed Win" to 0xFFE879F9)
    val most = labels.maxOf { l -> both.maxOf { own -> own.count { plies[it].label == l.first } } }.coerceAtLeast(1)
    labels.forEach { (label, tint) ->
        val n = both.map { own -> own.count { plies[it].label == label } }
        Row(Modifier.fillMaxWidth().clickable { onCategory(label) }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("${n[0]}", Modifier.width(28.dp))
            ThinBar(n[0].toFloat() / most, Color(tint), Modifier.weight(1f), fromRight = true)
            Text(label, Modifier.width(92.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
            ThinBar(n[1].toFloat() / most, Color(tint), Modifier.weight(1f))
            Text("${n[1]}", Modifier.width(28.dp), textAlign = TextAlign.End)
        }
        if (category == label) (both[0] + both[1]).sorted().filter { plies[it].label == label }.forEach {
            TextButton(onClick = { onJump(it) }) { Text("${it / 2 + 1}${if (it % 2 == 0) "." else "..."} ${sans[it]}") }
        }
    }
    val gap = (scores[0] - scores[1]).toInt()
    Text(if (gap == 0) "Accuracy was about level." else "${if (gap > 0) "White" else "Black"} played more accurately, by ${kotlin.math.abs(gap)} points.")
    Text("Result ${game.result} · ${opening(game.moves)}")
    // Every lesson names its owner: yours and Tina's own, or both sides when you did not play.
    val names = listOf(game.white, game.black)
    Text("Tina's lessons", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
    names.indices.filter { "You" !in names || names[it] == "You" || names[it] == "Chery Tina" }
        .sortedBy { if (names[it] == "You") 0 else 1 }.forEach { c ->
            val name = names[c]
            val learn = remember(game, plies, c) { lessons(game.moves, plies, c, name) }
            Text(mistakeLabel(name),
                style = MaterialTheme.typography.titleSmall)
            if (learn.isEmpty()) Text("No costly mistake here.")
            learn.forEach { (i, text) ->
                Card(onClick = { onJump(i) }, Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("Move ${i / 2 + 1}. $text", Modifier.padding(12.dp))
                }
            }
        }
    Text("Game highlights", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
    listOf(0 to "White", 1 to "Black").forEach { (c, name) ->
        val tactic = remember(game, plies) { tacticalHighlight(game.moves, plies, c) }
        if (tactic != null) TextButton(onClick = { onJump(tactic) }) {
            Text("$name · Best tactic: ${tactic / 2 + 1}${if (tactic % 2 == 0) "." else "..."} ${sans[tactic]}") }
    }
    listOf(0 to "White", 1 to "Black").forEach { (c, name) ->
        moments(plies, c).filter { c == 0 || it.first != "Turning point" }.forEach { (title, i) ->
            Surface(onClick = { onJump(i) }, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                shape = RoundedCornerShape(16.dp), color = BrandPanel) {
                Row(Modifier.padding(12.dp)) {
                    Text("$name · $title", Modifier.weight(1f))
                    Text("${i / 2 + 1}${if (i % 2 == 0) "." else "..."} ${sans[i]} ›", color = BrandLilac)
                }
            }
        }
    }
}
