package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun EndgameScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game", 0) }
    val engine = remember { Engine(context.applicationInfo.nativeLibraryDir) }
    DisposableEffect(Unit) { onDispose { engine.close() } }
    var drills by remember { mutableStateOf(exercises.indices.map { drill(prefs.getString("endgame$it", null)) }) }
    var extra by remember { mutableStateOf(exercises.indices.map { tries(prefs.getString("endgameTries$it", null)) }) }
    var open by remember { mutableStateOf<Int?>(null) }
    val list = rememberScrollState()

    fun save(i: Int, value: Drill) {
        prefs.edit().putString("endgame$i", value.encode()).apply()
        drills = drills.toMutableList().also { it[i] = value }
    }
    fun note(i: Int, value: Tries) {
        prefs.edit().putString("endgameTries$i", value.encode()).apply()
        extra = extra.toMutableList().also { it[i] = value }
    }

    val index = open
    if (index == null) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(list).padding(12.dp)) {
            TextButton(onClick = onMenu) { Text("← Menu") }
            Text("Endgame training", style = MaterialTheme.typography.headlineSmall)
            val tries = drills.sumOf { it.attempts }
            val wins = drills.sumOf { it.solved }
            val solvedOnes = drills.filter { it.first > 0 }
            Text("$tries attempts · $wins solved" + (if (tries >= 5) " (${wins * 100 / tries}%)" else "") +
                " · ${extra.sumOf { it.misses }} incorrect moves · ${extra.sumOf { it.retries }} retries" +
                if (solvedOnes.isEmpty()) "" else " · %.1f attempts to first solve".format(solvedOnes.map { it.first }.average()))
            Button(onClick = { open = nextExercise(drills) }) { Text("Recommended: ${exercises[nextExercise(drills)].category}") }
            exercises.forEachIndexed { i, e ->
                val d = drills[i]
                val recommended = i == nextExercise(drills)
                val level = listOf(1, 1, 2, 2, 1, 2, 2, 3, 3, 3)[i]
                Surface(onClick = { open = i }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), color = BrandPanel,
                    border = if (recommended) androidx.compose.foundation.BorderStroke(2.dp, BrandViolet) else null) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        MiniBoard(e.fen, 80.dp)
                        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row {
                                Text("${i + 1}. ${e.category}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                Text("●".repeat(level) + "○".repeat(3 - level), color = BrandLilac, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(e.intro, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            ThinBar(if (d.attempts == 0) 0f else d.solved.toFloat() / d.attempts, BrandWin, Modifier.fillMaxWidth())
                            Text((if (mastered(d, extra[i])) "Mastered" else if (d.attempts == 0) "Not tried" else "${d.solved} of ${d.attempts} solved") +
                                if (recommended) " · Recommended" else "", style = MaterialTheme.typography.labelSmall, color = BrandLilac)
                        }
                    }
                }
            }
        }
        return
    }

    val exercise = exercises[index]
    val start = "fen:${exercise.fen}"
    var line by remember(index) { mutableStateOf(savedLine(start, prefs.getString("endgameLine$index", null))) }
    var picked by remember(line) { mutableStateOf<Square?>(null) }
    var done by remember(index) { mutableStateOf(false) }
    var thinking by remember(index) { mutableStateOf(false) }
    var says by remember(index) { mutableStateOf(exercise.intro) }
    // Wrong moves in a row from the same position, to offer a way out.
    var stuck by remember(index) { mutableStateOf(0 to 0) }
    val board = boardOf(line)
    androidx.activity.compose.BackHandler { open = null }
    LaunchedEffect(line, done) {
        prefs.edit().putString("endgameLine$index", if (done) "" else line.drop(1).joinToString(" ")).apply()
    }
    val legal = if (done || thinking || line.size % 2 == 0) emptyList() else board.legalMoves()

    // After your move: judge it, then let the engine defend as well as it can.
    LaunchedEffect(line) {
        if (line.size % 2 == 1) return@LaunchedEffect
        thinking = true
        try {
            val reply = withContext(Dispatchers.IO) { if (isOver(board)) null else engine.top(line).first() }
            val result = judge(exercise.goal, board.isMated, isOver(board) && !board.isMated,
                if (board.isMated) 10000 else -(reply?.score ?: 0), line.drop(1).filterIndexed { i, _ -> i % 2 == 0 }.any { it.length == 5 }, line.size / 2)
            val made = line.last()
            val reason = why(line.dropLast(1), made).firstOrNull()
            when (result) {
                true -> { done = true; save(index, drills[index].won()); note(index, extra[index].solved()); says = "Solved! That's exactly the technique." }
                false -> {
                    note(index, extra[index].missed())
                    stuck = line.size to if (stuck.first == line.size) stuck.second + 1 else 1
                    says = endgameMistake(exercise.goal, line, reply?.move, reply?.pv.orEmpty()) + " I'll take it back."
                    delay(1800)
                    says = says.removeSuffix(" I'll take it back.") + " Try another move." +
                        if (stuck.second >= 3) " Still stuck? Tap Hint, or Start over." else ""
                    // Only the wrong move goes; everything before it stays.
                    line = line.dropLast(1)
                }
                null -> {
                    says = if (reason != null) "Good. That $reason." else listOf("Good, keep the grip.", "Still on track.", "Yes. Now what's his best try?")[line.size / 2 % 3]
                    delay(500)
                    reply?.let { line = line + it.move }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { says = "I couldn't check that move, so I've taken it back. If it happens again, reopen the exercise."; line = line.dropLast(1) }
        finally { thinking = false }
    }

    var promotions by remember(line) { mutableStateOf<List<Move>>(emptyList()) }
    fun play(uci: String) {
        if (line.size == 1 && !extra[index].running) save(index, drills[index].started())
        note(index, extra[index].moved())
        line = line + uci
    }
    fun attempt(a: Square, b: Square?): Boolean {
        val found = legal.filter { it.from == a && it.to == b }
        if (found.size > 1) promotions = found else if (found.size == 1) play(found[0].toString())
        return found.size == 1
    }
    val screen = LocalConfiguration.current
    val boardArea: @Composable (Modifier) -> Unit = { size ->
        BoardFrame(false, null, false, size) {
            ChessBoard(line, false, picked, legal, checkedKing(board),
                onTap = { sq -> val from = picked
                    if (from != null && legal.any { it.from == from && it.to == sq }) attempt(from, sq)
                    else picked = sq.takeIf { s -> legal.any { it.from == s } } },
                onDragStart = { sq -> val ok = legal.any { it.from == sq }; if (ok) picked = sq; ok },
                onDrop = { a, b -> attempt(a, b) }) { _, _, _ -> }
        }
    }
    val info: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(exercise.category + " · " + mapOf("mate" to "Deliver checkmate", "win" to "Promote or mate", "draw" to "Hold the draw")[exercise.goal],
                style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) { Portrait(72); Text(says, Modifier.padding(start = 8.dp)) }
            Row {
                TextButton(onClick = { says = exercise.hint }) { Text("Hint") }
                TextButton(enabled = !thinking, onClick = { line = listOf(start); done = false; stuck = 0 to 0; note(index, extra[index].restarted()); says = "Again. Take your time." }) { Text("Start over") }
                TextButton(onClick = { open = null }) { Text("All exercises") }
            }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { open = null }) { Text("\u2190 Back") }
            TextButton(onClick = onMenu) { Text("Home") }
        }
        if (screen.screenWidthDp > screen.screenHeightDp) Row {
            boardArea(Modifier.width((screen.screenHeightDp - 60).dp)); info(Modifier.weight(1f).padding(start = 8.dp))
        } else {
            boardArea(Modifier.widthIn(max = (screen.screenHeightDp * 0.55f).dp).fillMaxWidth().align(Alignment.CenterHorizontally))
            info(Modifier.weight(1f))
        }
    }
    if (promotions.isNotEmpty()) PromotionDialog(promotions, { play(it.toString()) }) { promotions = emptyList() }
}
