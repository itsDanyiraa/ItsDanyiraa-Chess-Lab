package com.itsdanyiraa.chesslab

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reviewed games only, oldest first. */
fun studied(context: android.content.Context, key: String = "statsSince"): List<GameStat> =
    since(loadGames(context), context.getSharedPreferences("game", 0).getLong(key, 0)).mapNotNull { game ->
    val file = java.io.File(context.filesDir, "analysis/${game.time}.txt")
    if (!file.exists()) null
    else runCatching { decodeAnalysis(game.moves, file.readText())?.let { gameStat(game, it) } }.getOrNull()
}

private val card = Color(0xFF1C1038)
private val lilac = Color(0xFFC9A6FF)
private val win = Color(0xFF66D19E)
private val drawn = Color(0xFF9AA4C0)
private val loss = Color(0xFFFF6B81)

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = lilac)
        content()
    }

@Composable
private fun RowScope.Stat(value: String, label: String, tint: Color = Color.White) =
    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(card).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = lilac)
    }

/** A labelled horizontal bar; share is 0 to 1. */
@Composable
private fun Meter(name: String, value: String, share: Float, tint: Color) {
    val filled by animateFloatAsState(share.coerceIn(0f, 1f), tween(600), label = "meter")
    Column {
        Row { Text(name, Modifier.weight(1f)); Text(value, color = lilac) }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFF2E2150))) {
            Box(Modifier.fillMaxWidth(filled).fillMaxHeight().background(tint))
        }
    }
}

/** Oldest on the left, with the range written so a fall can't read as a rise. */
@Composable
fun LineChart(values: List<Int>) {
    Canvas(Modifier.fillMaxWidth().height(110.dp).padding(6.dp)) {
        val low = values.min()
        val span = (values.max() - low).coerceAtLeast(1)
        val points = values.mapIndexed { i, v ->
            Offset(size.width * i / (values.size - 1), size.height * (1f - (v - low).toFloat() / span))
        }
        points.zipWithNext().forEach { (a, b) -> drawLine(lilac, a, b, 3.dp.toPx(), StrokeCap.Round) }
        points.forEach { drawCircle(Color.White, 4.dp.toPx(), it) }
    }
    Text("First ${values.first()} · now ${values.last()} · range ${values.min()} to ${values.max()}",
        style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun Ring(wins: Int, draws: Int, losses: Int, rate: String) = Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize().padding(6.dp)) {
        val total = (wins + draws + losses).coerceAtLeast(1)
        var from = -90f
        drawArc(Color(0x33FFFFFF), 0f, 360f, false, style = Stroke(10.dp.toPx()))
        listOf(wins to win, draws to drawn, losses to loss).forEach { (n, tint) ->
            val sweep = 360f * n / total
            drawArc(tint, from, sweep, false, style = Stroke(10.dp.toPx()))
            from += sweep
        }
    }
    Text(rate, fontWeight = FontWeight.Bold, color = Color.White)
}

@Composable
fun ProfileScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game", 0) }
    val games = remember { since(loadGames(context), prefs.getLong("statsSince", 0)) }
    val learned = remember { since(loadGames(context), prefs.getLong("memorySince", 0)) }
    val stats = remember { profile(games) }
    val loaded by produceState<List<Pair<Long, GameStat>>?>(null) {
        value = withContext(Dispatchers.Default) {
            games.mapNotNull { game ->
                val file = java.io.File(context.filesDir, "analysis/${game.time}.txt")
                if (!file.exists()) null else runCatching {
                    decodeAnalysis(game.moves, file.readText())?.let { gameStat(game, it) }
                }.getOrNull()?.let { game.time to it }
            }
        }
    }
    val reviewed = loaded.orEmpty().map { it.second }
    val accuracy = loaded.orEmpty().associate { it.first to it.second.accuracy }
    var tab by rememberSaveable { mutableStateOf(0) }
    var unit by rememberSaveable { mutableStateOf(0) }
    val rated = prefs.getInt("ratedGames", 0)
    val history = prefs.getString("ratingHistory", "")!!.split(",").mapNotNull { it.toIntOrNull() }

    var opened by remember { mutableStateOf<Record?>(null) }
    val scroll = rememberScrollState()
    opened?.let { game ->
        androidx.activity.compose.BackHandler { opened = null }
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp)) { Studio(game) { opened = null } }
        return
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(scroll).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(onClick = onMenu) { Text("\u2190 Menu") }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3D1D78), BrandPanel))).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Portrait(64, "confident")
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("${prefs.getInt("rating", 300)}", style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold, color = Color.White)
                        Text((if (rated < PROVISIONAL_GAMES) "Provisional rating" else "Your rating") + ", $rated rated games",
                            style = MaterialTheme.typography.bodySmall, color = lilac)
                    }
                }
                if (history.size >= 2) LineChart(history) else Text("Two rated games are needed to draw your progress.",
                    style = MaterialTheme.typography.bodySmall)
            }
            TabRow(tab, containerColor = Color.Transparent) {
                listOf("Profile", "Trends", "Skills", "Rivalry").forEachIndexed { i, name ->
                    Tab(tab == i, { tab = i }, text = { Text(name) })
                }
            }
            if (tab == 0) {
                Panel("Results against Tina") {
                    Row {
                        Text("${stats.wins} wins", Modifier.weight(1f), color = win)
                        Text("${stats.draws} draws", Modifier.weight(1f), color = drawn)
                        Text("${stats.losses} losses", color = loss)
                    }
                    ThinBar(if (stats.games == 0) 0f else stats.wins.toFloat() / stats.games, win, Modifier.fillMaxWidth())
                    if (stats.games >= NEEDED) Text("Win rate ${stats.winRate}%", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat("${stats.streak}", "Current streak"); Stat("${stats.bestStreak}", "Best streak"); Stat("${stats.games}", "Games vs Tina")
                }
                var studying by remember { mutableStateOf(false) }
                var finished by remember { mutableStateOf(0) }
                val waitingGames = remember(finished) {
                    learned.filter { (it.white == "You" || it.black == "You") && !java.io.File(context.filesDir, "analysis/${it.time}.txt").exists() }
                }
                // Runs only when asked, one game at a time, and stops if you leave this screen.
                if (studying) LaunchedEffect(Unit) {
                    val engine = Engine(context.applicationInfo.nativeLibraryDir)
                    try {
                        for (g in waitingGames) {
                            val plies = g.moves.indices.map { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { measure(engine, g.moves.take(it + 1)) } }
                            val file = java.io.File(context.filesDir, "analysis/${g.time}.txt")
                            file.parentFile?.mkdirs()
                            writeSafely(file, encodeAnalysis(g.moves, plies))
                            finished++
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { }
                    finally { engine.close(); studying = false }
                }
                if (waitingGames.isNotEmpty()) OutlinedButton(enabled = !studying, onClick = { studying = true }) {
                    Text(if (studying) "Studying\u2026 ${waitingGames.size} left" else "Let Tina study ${waitingGames.size} unreviewed games")
                }
                val progress by produceState(emptyList<Pair<Weakness, String>>(), finished) {
                    value = withContext(Dispatchers.Default) {
                        runCatching {
                            growth(mistakeThemes(learned) { cachedPlies(context, it) })
                                .mapIndexedNotNull { i, w -> growthWords(w, i)?.let { w to it } }.take(4)
                        }.getOrDefault(emptyList())
                    }
                }
                if (progress.isNotEmpty()) Panel("Your progress") {
                    progress.forEach { (w, words) ->
                        Text(words)
                        Text(practice(w.theme), style = MaterialTheme.typography.bodySmall)
                        Text("${w.games} of ${w.total} analysed games", style = MaterialTheme.typography.labelSmall, color = lilac)
                    }
                }
                TrackerPanel(context, learned)
                Text("What Tina remembers", style = MaterialTheme.typography.titleMedium, color = lilac)
                val known by produceState<List<Habit>?>(null) {
                    value = withContext(Dispatchers.Default) { runCatching { habits(learned) }.getOrDefault(emptyList()) }
                }
                if (known == null) Text("Reading your games\u2026")
                else if (known!!.isEmpty()) Text("I need to see a habit in at least three games before I trust it.")
                known.orEmpty().forEachIndexed { i, h ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(card).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(sentence(h, i))
                        ThinBar(h.games.toFloat() / h.total, lilac, Modifier.fillMaxWidth())
                        Text("${h.games} of ${h.total} games · confidence ${h.confidence}, ${h.trend} · last seen " +
                            java.text.DateFormat.getDateInstance().format(java.util.Date(h.last)),
                            style = MaterialTheme.typography.labelSmall, color = lilac)
                    }
                }
            }
            if (tab == 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Daily", "Weekly", "Monthly").forEachIndexed { i, name ->
                        FilterChip(unit == i, { unit = i }, { Text(name) })
                    }
                }
                val list = remember(unit, accuracy) { periods(games, accuracy, unit) }
                if (list.isEmpty()) Panel("No games yet") { Text("Finish a game against Tina to start your history.") }
                if (list.size >= 2) Panel("Latest compared with the one before") {
                    val change = list[0].score - list[1].score
                    Text("Result score ${list[1].score}% → ${list[0].score}% (${list[1].games} and ${list[0].games} games)")
                    Text(if (list[0].games < NEEDED || list[1].games < NEEDED) "Too few games to call this a trend."
                        else if (change > 0) "Results are up." else if (change < 0) "Results are down." else "Results are level.")
                }
                list.take(12).forEach { p ->
                    Panel((if (unit == 2) "${p.start.month} ${p.start.year}" else if (unit == 1) "Week of ${p.start}" else "${p.start}")) {
                        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
                            listOf(p.wins to win, p.draws to drawn, p.losses to loss).filter { it.first > 0 }.forEach {
                                Box(Modifier.weight(it.first.toFloat()).fillMaxHeight().background(it.second))
                            }
                        }
                        Text("${p.wins} won · ${p.draws} drawn · ${p.losses} lost" +
                            (p.accuracy?.let { " · $it% accuracy" } ?: ""))
                    }
                }
            }
            if (tab == 3) {
                val rivals = games.filter { it.white == "Chery Tina" || it.black == "Chery Tina" }.reversed()
                if (rivals.isEmpty()) Panel("No matches yet") { Text("Finish a game against Tina to start your rivalry.") }
                else Panel("You against Tina") { Text("${stats.wins} wins, ${stats.draws} draws, ${stats.losses} losses in ${stats.games} games") }
                rivals.take(40).forEach { g ->
                    val mine = if (g.white == "Chery Tina") "0-1" else "1-0"
                    val result = if (g.result == "1/2-1/2") "Draw" else if (g.result == mine) "Won" else "Lost"
                    Surface(onClick = { opened = g }, modifier = Modifier.fillMaxWidth(), color = card, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("$result · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(g.time))}",
                                color = if (result == "Won") win else if (result == "Lost") loss else drawn)
                            Text("${(g.moves.size + 1) / 2} moves" + (accuracy[g.time]?.let { " · ${it.toInt()}% accuracy" } ?: "") + " · Analyse \u203A",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (tab == 3 && games.count { it.white == "Chery Tina" || it.black == "Chery Tina" } > 40)
                Text("Older games are all in Saved games & review.", style = MaterialTheme.typography.bodySmall, color = lilac)
            if (tab == 2) {
                if (reviewed.size >= 2) Panel("Accuracy by game") { LineChart(reviewed.takeLast(20).map { it.accuracy.toInt() }) }
                val labels = reviewed.flatMap { it.labels }
                if (labels.isNotEmpty()) Panel("Move quality") {
                    listOf("Brilliant" to Color(0xFF26C6DA), "Great" to Color(0xFF5C9DFF), "Best" to win,
                        "Excellent" to Color(0xFF8BD17C), "Good" to Color(0xFFB5C99A), "Book" to Color(0xFFC8A27A),
                        "Inaccuracy" to Color(0xFFFFD54F), "Mistake" to Color(0xFFFF9F43), "Blunder" to loss, "Missed Win" to Color(0xFFE879F9))
                        .forEach { (name, tint) ->
                            val n = labels.count { it == name }
                            if (n > 0) Meter(name, "$n (${n * 100 / labels.size}%)", n.toFloat() / labels.size, tint)
                        }
                }
                Panel("Tina's report") { if (loaded == null) Text("Reading your games\u2026") else report(reviewed).forEach { Text(it) } }
                val openings = reviewed.filter { it.opening != "Not recognised" }.groupBy { it.opening }.filterValues { it.size >= 2 }
                if (openings.isNotEmpty()) Panel("Openings") {
                    openings.entries.sortedByDescending { it.value.size }.forEach { (name, list) ->
                        val won = list.count { it.score == 1.0 }
                        Meter(name, "$won of ${list.size} won", won.toFloat() / list.size, win)
                    }
                }
                val puzzles = remember { puzzleSummary(loadPuzzles(context).map { difficulty(it) to it }) }
                if (puzzles.isNotEmpty()) Panel("Puzzle progress") { puzzles.forEach { Text(it) } }
                if (loaded != null && reviewed.isEmpty()) Panel("No analysed games") { Text("Review a game to fill in accuracy and move quality.") }
            }
            Panel("Fresh start") { ResetPanel(context, onMenu) }
            Spacer(Modifier.height(12.dp))
        }
    }
}
