package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext


/** Exhibition only: nothing here touches your games, rating or Tina's memory. */
@Composable
fun ArenaScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    val prefs = remember { context.getSharedPreferences("game", 0) }
    var history by remember { mutableStateOf(bouts(prefs.getString("arena", ""))) }
    // Tina's memory reset also forgets what she learned about Stockfish; ratings stay.
    val known = remember(history) { tendencies(history.filter { it.id > prefs.getLong("memorySince", 0) }) }
    var saved by remember { mutableStateOf(resume(prefs.getString("arenaSaved", null))) }
    // A saved match waits here until you choose to continue or discard it.
    var waiting by remember { mutableStateOf(saved != null) }
    var match by remember { mutableStateOf(saved?.match ?: System.currentTimeMillis()) }
    var moves by remember { mutableStateOf(saved?.moves ?: listOf<String>()) }
    var running by remember { mutableStateOf(false) }
    var steps by remember { mutableStateOf(0) }
    var auto by remember { mutableStateOf(saved?.auto ?: true) }
    var pace by remember { mutableStateOf(saved?.pace ?: 1) }
    var seat by remember { mutableStateOf(saved?.seat ?: 2) }
    var tinaWhite by remember { mutableStateOf(saved?.tinaWhite ?: tinaGetsWhite(2)) }
    var score by remember { mutableStateOf(saved?.score ?: 0) }
    var says by remember { mutableStateOf(openingWords(known, history.size) +
        (ownLesson(history)?.let { " I've been careless about $it lately, so I'm checking for that." } ?: "")) }
    // Leaving the app pauses the match.
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val watch = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) { running = false; steps = 0 }
        }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    var review by remember { mutableStateOf<Record?>(null) }
    var failed by remember { mutableStateOf(false) }
    var mood by remember { mutableStateOf(Mood.CALM) }
    var labels by remember { mutableStateOf(saved?.labels ?: listOf<String>()) }
    var voice by remember { mutableStateOf(Voice(history.size)) }
    val board = boardOf(moves)
    val over = isOver(board) || moves.size >= 300

    val shown = review
    if (shown != null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp)) { Studio(shown) { review = null } }
        return
    }

    // Arrows belong to one position; they are only drawn while it is still on the board.
    var shownMarks by remember { mutableStateOf<Pair<List<String>, List<Mark>>?>(null) }
    var threats by remember { mutableStateOf<Pair<List<String>, List<Mark>>?>(null) }
    var lastShown by remember { mutableStateOf(-10) }
    LaunchedEffect(moves, running, steps) {
        shownMarks = null
        if (!running) threats = null
        if (over || !(running && auto || steps > moves.size)) return@LaunchedEffect
        try {
            delay(listOf(300L, 1200L, 3000L)[pace])
            val tinaTurn = (moves.size % 2 == 0) == tinaWhite
            var reaction: Reaction? = null
            var seen: Tactic? = null
            val result = withContext(Dispatchers.IO) {
                val options = engine.top(moves)
                // Both sides make the identical full-strength call, and its best move is the one played.
                val found = engine.best(moves)
                val chosen = found.move
                if (tinaTurn) seen = tactic(moves, found, moves.size / 2)
                val next = moves + chosen
                // White's view of the new position.
                // Her opponent's best answer comes from the same cached search as the evaluation.
                val terminal = terminalScore(boardOf(next))
                val reply = if (terminal == null) engine.top(next).first() else null
                val value = terminal ?: reply!!.score * if (next.size % 2 == 0) 1 else -1
                val mine = value * if (moves.size % 2 == 0) 1 else -1
                val label = rate(next, options, mine)
                val forTina = if (tinaTurn) mine else -mine
                val words = if (tinaTurn) tinaExplains(moves, chosen, options, label, reply, forTina, voice)
                    else tinaSpots(moves, chosen, label, voice)
                val note = words ?: if (tinaTurn && next.size % 6 < 2) (backRank(moves, chosen) ?: overloaded(moves, chosen) ?: pawnNote(moves, chosen, forTina) ?: strategy(moves, chosen)) else null
                // The move is named, so an older comment is never read as being about the current position.
                reaction = if (tinaTurn) null else react(next, options, mine, label,
                    labels.lastOrNull() in listOf("Inaccuracy", "Mistake", "Blunder", "Missed Win"), true, voice)
                Triple(chosen, value, label to note?.let { "${sanOf(next).last()}: $it" })
            }
            val (move, after, told) = result
            var announced = false
            var shownArrows: List<Mark> = emptyList()
            val insight = seen
            if (insight != null) {
                // She says what she sees before the piece moves, with the idea on the board.
                says = insight.text
                mood = Mood.FOCUSED
                shownMarks = moves to insight.marks
                delay((2000L + insight.text.length * 35L).coerceAtMost(9000L))
                lastShown = moves.size
                announced = true
            } else if ((moves.size % 2 == 0) == tinaWhite) {
                val team = teamwork(moves, move, moves.size / 2)
                // The team sentence replaces the single defender and attacker notes.
                val to = move.substring(2, 4)
                val basic = marks(moves, move).filter { team == null || it.kind == Kind.MOVE || it.uci.substring(2, 4) != to }
                val drawn = joined(basic, team?.marks.orEmpty())
                if (worthShowing(moves, move, drawn, moves.size - lastShown)) {
                    val answer = withContext(Dispatchers.IO) {
                        if (isOver(boardOf(moves + move))) "" else engine.top(moves + move).first().move
                    }
                    val likely = if (answer.isEmpty()) "" else predict(moves + move, answer, moves.size / 2)
                    val words = preview(moves, move, basic) + (team?.let { " " + it.text } ?: "") + likely
                    says = words
                    mood = Mood.FOCUSED
                    // The reply she mentions gets its own colour, so it is not mistaken for advice.
                    shownMarks = moves to (if (likely.isEmpty()) drawn else drawn + Mark(answer.take(4), Kind.EXPECTED))
                    delay((1500L + words.length * 30L).coerceAtMost(6000L))
                    lastShown = moves.size
                    announced = true
                }
            }
            val sign = if (tinaWhite) 1 else -1
            val next = moves + move
            val position = boardOf(next)
            if (isOver(position)) {
                mood = if (!position.isMated) Mood.CALM else if (tinaTurn) Mood.CELEBRATING else Mood.DISAPPOINTED
                arenaComment(next, tinaTurn, score * sign, after * sign)?.let { says = it }
            } else {
                val (face, exclaim) = tinaFeels(mood, told.first, tinaTurn, score * sign, after * sign, position.isKingAttacked)
                mood = face
                // Her explanation of a tactic stays up instead of being replaced by a general remark.
                val text = if (insight != null) "" else listOfNotNull(exclaim, told.second).joinToString(" ")
                told.second?.takeIf { insight == null }?.let { note ->
                    val words = note.substringAfter(": ")
                    // A later idea is drawn only when she names it.
                    val plan = withContext(Dispatchers.IO) { engine.top(moves) }.firstOrNull { it.move == move }?.pv?.takeIf { it.size >= 3 }
                        ?.let { pv -> pv[2].takeIf { runCatching { sanOf(moves + pv.take(3)).last() in words }.getOrDefault(false) } }
                    shownArrows = spokenArrows(moves, move, words, plan)
                }
                if (insight != null) shownArrows = insight.marks
                else if (tinaTurn) {
                    val turn = next.size / 2
                    val team = teamwork(moves, move, turn)
                    // A look ahead now and then, unless she has just spoken about the reply.
                    val idea = if (announced || turn % 3 != 0) null
                        else nextIdea(next, withContext(Dispatchers.IO) { engine.top(next) }.first().pv, turn)
                    // The team was already described before the move if she announced it; the arrows stay either way.
                    val extra = listOfNotNull(team?.text?.takeIf { !announced }, idea?.text).joinToString(" ")
                    val more = team?.marks.orEmpty() + idea?.marks.orEmpty()
                    if (more.isNotEmpty()) shownArrows = joined(shownArrows.ifEmpty { listOf(Mark(move.take(4), Kind.MOVE)) }, more)
                    // A pawn weakness is not a plan while tactics are still flying.
                    val plan = planAfter(next)?.takeUnless { it.key in listOf("isolated", "backward") && sharp(position) }
                    if (extra.isNotEmpty()) says = "${text.ifEmpty { "${sanOf(next).last()}:" }} $extra"
                    else if (text.isNotEmpty()) says = text
                    else if (plan != null) says = describe(plan, if (tinaWhite) com.github.bhlangonijr.chesslib.Side.WHITE
                        else com.github.bhlangonijr.chesslib.Side.BLACK, turn)
                    else if (announced) says = listOf("There it is.", "Done. Let's see the reply.", "That's the one.")[turn % 3]
                } else if (text.isNotEmpty()) says = text
            }
            // One write holds both the result and the saved match, so neither can happen twice.
            val edit = prefs.edit()
            if (isOver(position)) {
                val result = if (!position.isMated) 0.5 else if (tinaTurn) 1.0 else 0.0
                history = recordBout(history, match, result, opponentHabits(next, !tinaWhite) + tinaSlips(next, labels + told.first, tinaWhite), FULL)
                edit.putString("arena", history.joinToString(";") { it.encode() })
            }
            if (isOver(position) || next.size >= 300) edit.remove("arenaSaved")
            else edit.putString("arenaSaved", Suspended(match, tinaWhite, seat, auto, pace, after, next, labels + told.first).encode())
            edit.commit()
            reaction?.let {
                says = it.text
                mood = it.mood
                threats = next to it.arrows
            }
            if (reaction == null && shownArrows.size > 1) threats = next to shownArrows
            score = after
            labels = labels + told.first
            moves = next
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true; running = false }
    }

    fun restart() { prefs.edit().remove("arenaSaved").commit(); waiting = false; saved = null; threats = null; tinaWhite = tinaGetsWhite(seat); running = false; steps = 0; moves = emptyList(); labels = emptyList(); mood = Mood.CALM; score = 0; voice = Voice(history.size); match = System.currentTimeMillis(); says = openingWords(known, history.size) }
    val white = if (tinaWhite) "Chery Tina" else "Stockfish"
    val black = if (tinaWhite) "Stockfish" else "Chery Tina"
    val result = if (board.isMated) (if (moves.size % 2 == 1) "1-0" else "0-1") else "1/2-1/2"
    val landscape = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val height = LocalConfiguration.current.screenHeightDp

    val boardArea: @Composable (Modifier) -> Unit = { size ->
        Column(size) {
        Text("Stockfish · full strength")
        BoardFrame(arenaTurned(tinaWhite), score, false, Modifier.fillMaxWidth()) {
            ChessBoard(moves, arenaTurned(tinaWhite), null, emptyList(), checkedKing(board), onTap = {},
                onDragStart = { false }, onDrop = { _, _ -> false }) { cell, _, moving ->
                val marksNow = shownMarks ?: threats
                if (!moving && marksNow != null && marksNow.first == moves)
                    MarkCanvas(marksNow.second, arenaTurned(tinaWhite), Modifier.size(cell * 8))
            }
        }
        Text("Chery Tina · full strength",
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
    val info: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("White: $white   Black: $black")
            Text(if (failed) "The engine stopped. Go back and reopen the Arena." else if (over) "Finished: $result"
                else "${if (moves.size % 2 == 0) white else black} to move" + if (running) "" else " (paused)",
                style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { Portrait(104, mood.title); Text(says, Modifier.padding(start = 8.dp)) }
            if (waiting) {
                Text("You have an unfinished match, ${moves.size} moves in.", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { waiting = false; says = "Right where we left off."; if (auto) running = true }) { Text("Continue match") }
                    TextButton(onClick = { restart() }) { Text("Discard") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(enabled = !over && !failed && !waiting, onClick = { if (auto) running = !running else { running = true; steps = moves.size + 1 } }) {
                    Text(if (!auto) "Next move" else if (running) "Pause" else if (moves.isEmpty()) "Start" else "Resume") }
                TextButton(onClick = { restart() }) { Text("Restart") }
                TextButton(enabled = moves.isNotEmpty(), onClick = { running = false; review = Record(System.currentTimeMillis(), white, black, if (over) result else "*", moves) }) {
                    Text(if (over) "Analyse" else "Stop and analyse") }
            }
            val idle = moves.isEmpty()
            Text("Tina plays at her full strength.")
            Text("Tina's colour: ${if (tinaWhite) "White" else "Black"}" + if (seat == 2) " (drawn at random)" else "")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("White", "Black", "Random").forEachIndexed { i, label ->
                    FilterChip(seat == i, { seat = i; tinaWhite = tinaGetsWhite(i) }, { Text(label) }, enabled = idle)
                }
            }
            FilterChip(false, { pace = (pace + 1) % 3 }, { Text("Pace: ${listOf("fast", "normal", "slow")[pace]}") })
            FilterChip(false, { auto = !auto; running = false; steps = 0 }, { Text(if (auto) "Automatic" else "Move by move") })
            MaterialPanel(moves, arenaTurned(tinaWhite))
            Text("Both sides get the same search time and device resources. No rating limits either one.",
                style = MaterialTheme.typography.labelSmall)
            Text("Tina: ${history.count { it.score == 1.0 }} won, ${history.count { it.score == 0.5 }} drawn, ${history.count { it.score == 0.0 }} lost")
            history.takeLast(5).reversed().forEach {
                Text("${java.text.DateFormat.getDateInstance().format(java.util.Date(it.id))}: " +
                    "${if (it.score == 1.0) "Tina won" else if (it.score == 0.0) "Stockfish won" else "Draw"}, Tina ${it.rating}")
            }
            known.take(4).forEach {
                Text(tendencyLine(it),
                    style = MaterialTheme.typography.bodySmall)
            }
            val sans = remember(moves) { sanOf(moves) }
            sans.indices.chunked(2).forEach { pair ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${pair.first() / 2 + 1}.", Modifier.width(34.dp))
                    pair.forEach { i ->
                        Column(Modifier.weight(1f)) {
                            Text(sans[i])
                            labels.getOrNull(i)?.let {
                                val (mark, colour) = badge(it)
                                val art = badgeArt(it)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (art != null) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(art), null,
                                        Modifier.padding(end = 4.dp).size(28.dp))
                                    Text(if (art != null) labelName(it) else "$mark ${labelName(it)}", color = Color(colour),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        TextButton(onClick = onMenu) { Text("← Menu") }
        if (landscape) Row(Modifier.weight(1f)) {
            boardArea(Modifier.width((height - 130).dp)); info(Modifier.weight(1f).padding(start = 8.dp))
        } else {
            boardArea(Modifier.widthIn(max = (height * 0.45f).dp).fillMaxWidth().align(Alignment.CenterHorizontally))
            info(Modifier.weight(1f))
        }
    }
}
