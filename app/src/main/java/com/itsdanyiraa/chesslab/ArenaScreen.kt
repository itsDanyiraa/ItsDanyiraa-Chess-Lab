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

private val strengths = listOf(600, 1000, 1400, 1800, 2200, 2600, 3190)

/** Exhibition only: nothing here touches your games, rating or Tina's memory. */
@Composable
fun ArenaScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    val wing = remember { attackedWing(habits(since(loadGames(context), context.getSharedPreferences("game", 0).getLong("memorySince", 0)))) }
    var moves by remember { mutableStateOf(listOf<String>()) }
    var running by remember { mutableStateOf(false) }
    var steps by remember { mutableStateOf(0) }
    var auto by remember { mutableStateOf(true) }
    var rival by remember { mutableStateOf(3) }
    var tina by remember { mutableStateOf(3) }
    var pace by remember { mutableStateOf(1) }
    var tinaWhite by remember { mutableStateOf(false) }
    var score by remember { mutableStateOf(0) }
    var says by remember { mutableStateOf("Set us up and press Start. I'm ready.") }
    var review by remember { mutableStateOf<Record?>(null) }
    var failed by remember { mutableStateOf(false) }
    var mood by remember { mutableStateOf(Mood.CALM) }
    var labels by remember { mutableStateOf(listOf<String>()) }
    var voice by remember { mutableStateOf(Voice()) }
    val board = boardOf(moves)
    val over = isOver(board) || moves.size >= 300

    val shown = review
    if (shown != null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp)) { Studio(shown) { review = null } }
        return
    }

    LaunchedEffect(moves, running, steps) {
        if (over || !(running && auto || steps > moves.size)) return@LaunchedEffect
        try {
            delay(listOf(300L, 1200L, 3000L)[pace])
            val tinaTurn = (moves.size % 2 == 0) == tinaWhite
            val result = withContext(Dispatchers.IO) {
                val options = engine.top(moves)
                val chosen = if (tinaTurn) tinaPick(options, moves, engine.think(moves, strengthFor(strengths[tina]), wing))
                    else engine.think(moves, strengthFor(strengths[rival]))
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
                // The move is named, so an older comment is never read as being about the current position.
                Triple(chosen, value, label to words?.let { "${sanOf(next).last()}: $it" })
            }
            val (move, after, told) = result
            val sign = if (tinaWhite) 1 else -1
            val next = moves + move
            val position = boardOf(next)
            if (isOver(position)) {
                mood = if (!position.isMated) Mood.CALM else if (tinaTurn) Mood.CELEBRATING else Mood.DISAPPOINTED
                arenaComment(next, tinaTurn, score * sign, after * sign)?.let { says = it }
            } else {
                val (face, exclaim) = tinaFeels(mood, told.first, tinaTurn, score * sign, after * sign, position.isKingAttacked)
                mood = face
                val text = listOfNotNull(exclaim, told.second).joinToString(" ")
                if (text.isNotEmpty()) says = text
            }
            score = after
            labels = labels + told.first
            moves = next
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { failed = true; running = false }
    }

    fun restart() { running = false; steps = 0; moves = emptyList(); labels = emptyList(); mood = Mood.CALM; score = 0; voice = Voice(); says = "Fresh board. Let's go again." }
    val white = if (tinaWhite) "Chery Tina" else "Stockfish"
    val black = if (tinaWhite) "Stockfish" else "Chery Tina"
    val result = if (board.isMated) (if (moves.size % 2 == 1) "1-0" else "0-1") else "1/2-1/2"
    val landscape = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val height = LocalConfiguration.current.screenHeightDp

    val boardArea: @Composable (Modifier) -> Unit = { size ->
        Column(size) {
        Text("Stockfish ${strengths[rival]}")
        BoardFrame(arenaTurned(tinaWhite), score, false, Modifier.fillMaxWidth()) {
            ChessBoard(moves, arenaTurned(tinaWhite), null, emptyList(), checkedKing(board), onTap = {},
                onDragStart = { false }, onDrop = { _, _ -> false }) { _, _, _ -> }
        }
        Text("Chery Tina ${strengths[tina]}", color = MaterialTheme.colorScheme.primary)
        }
    }
    val info: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("White: $white   Black: $black")
            Text(if (failed) "The engine stopped. Go back and reopen the Arena." else if (over) "Finished: $result"
                else "${if (moves.size % 2 == 0) white else black} to move" + if (running) "" else " (paused)",
                style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { Portrait(104, mood.title); Text(says, Modifier.padding(start = 8.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(enabled = !over && !failed, onClick = { if (auto) running = !running else { running = true; steps = moves.size + 1 } }) {
                    Text(if (!auto) "Next move" else if (running) "Pause" else if (moves.isEmpty()) "Start" else "Resume") }
                TextButton(onClick = { restart() }) { Text("Restart") }
                TextButton(enabled = moves.isNotEmpty(), onClick = { running = false; review = Record(System.currentTimeMillis(), white, black, if (over) result else "*", moves) }) {
                    Text(if (over) "Analyse" else "Stop and analyse") }
            }
            val idle = moves.isEmpty()
            FilterChip(false, { rival = (rival + 1) % strengths.size }, { Text("Stockfish ${strengths[rival]}") }, enabled = idle)
            FilterChip(false, { tina = (tina + 1) % strengths.size }, { Text("Tina ${strengths[tina]}") }, enabled = idle)
            FilterChip(false, { tinaWhite = !tinaWhite }, { Text("Tina plays ${if (tinaWhite) "White" else "Black"}") }, enabled = idle)
            FilterChip(false, { pace = (pace + 1) % 3 }, { Text("Pace: ${listOf("fast", "normal", "slow")[pace]}") })
            FilterChip(false, { auto = !auto; running = false; steps = 0 }, { Text(if (auto) "Automatic" else "Move by move") })
            MaterialPanel(moves, arenaTurned(tinaWhite))
            val sans = remember(moves) { sanOf(moves) }
            sans.indices.chunked(2).forEach { pair ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${pair.first() / 2 + 1}.", Modifier.width(34.dp))
                    pair.forEach { i ->
                        Column(Modifier.weight(1f)) {
                            Text(sans[i])
                            labels.getOrNull(i)?.let {
                                val (mark, colour) = badge(it)
                                Text("$mark ${labelName(it)}", color = Color(colour), style = MaterialTheme.typography.labelSmall)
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
