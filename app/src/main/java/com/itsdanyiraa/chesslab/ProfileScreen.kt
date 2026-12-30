package com.itsdanyiraa.chesslab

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

/** Reviewed games only, oldest first. */
fun studied(context: android.content.Context, key: String = "statsSince"): List<GameStat> =
    since(loadGames(context), context.getSharedPreferences("game", 0).getLong(key, 0)).mapNotNull { game ->
    val file = java.io.File(context.filesDir, "analysis/${game.time}.txt")
    if (!file.exists()) null
    else runCatching { decodeAnalysis(game.moves, file.readText())?.let { gameStat(game, it) } }.getOrNull()
}

@Composable
private fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) =
    Card(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }

@Composable
private fun RowScope.Stat(value: String, label: String) =
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }

@Composable
private fun Bars(values: List<Int>, low: Int, high: Int) =
    Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        values.forEach {
            Box(Modifier.weight(1f).height((8 + 64 * (it - low) / (high - low).coerceAtLeast(1)).dp)
                .background(MaterialTheme.colorScheme.primary))
        }
    }

@Composable
fun ProfileScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game", 0) }
    val games = remember { since(loadGames(context), prefs.getLong("statsSince", 0)) }
    val learned = remember { since(loadGames(context), prefs.getLong("memorySince", 0)) }
    val stats = remember { profile(games) }
    val reviewed = remember { studied(context) }
    var recent by remember { mutableStateOf(false) }
    val shown = if (recent) reviewed.takeLast(10) else reviewed
    val rated = prefs.getInt("ratedGames", 0)
    val history = prefs.getString("ratingHistory", "")!!.split(",").mapNotNull { it.toIntOrNull() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onMenu, Modifier.align(Alignment.Start)) { Text("\u2190 Menu") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Portrait(96)
            Column(Modifier.padding(start = 14.dp)) {
                Text("${prefs.getInt("rating", 1000)}", style = MaterialTheme.typography.displaySmall)
                Text("Your rating" + if (rated < PROVISIONAL_GAMES) " (Provisional)" else "")
                Text("$rated rated games, in-app estimate", style = MaterialTheme.typography.labelSmall)
            }
        }
        Panel("Against Chery Tina") {
            if (stats.games == 0) Text("Finish a game against me and your record starts here.")
            else {
                Row { Stat("${stats.wins}", "Wins"); Stat("${stats.draws}", "Draws"); Stat("${stats.losses}", "Losses") }
                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
                    listOf(stats.wins to Color(0xFF66BB6A), stats.draws to Color(0xFF90A4AE),
                        stats.losses to Color(0xFFEF5350)).filter { it.first > 0 }.forEach {
                        Box(Modifier.weight(it.first.toFloat()).fillMaxHeight().background(it.second))
                    }
                }
                Row {
                    if (stats.games >= NEEDED) Stat("${stats.winRate}%", "Win rate")
                    Stat("${stats.streak}", "Current streak")
                    Stat("${stats.bestStreak}", "Best streak")
                }
            }
        }
        if (history.size >= 2) Panel("Rating progress") {
            Bars(history, history.min(), history.max())
            Text("Last ${history.size} rated games: started at ${history.first()}, now ${history.last()}")
        }
        Panel("What I remember about you") {
            val known = remember { habits(learned) }
            if (known.isEmpty()) Text("I need to see a habit in at least three games before I trust it.")
            known.forEachIndexed { i, h ->
                Text(sentence(h, i))
                Text("${h.games} of ${h.total} games, confidence ${h.confidence}, ${h.trend}, last seen " +
                    java.text.DateFormat.getDateInstance().format(java.util.Date(h.last)),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        Panel("Tina's report") { report(shown).forEach { Text(it) } }
        if (reviewed.size > 10) OutlinedButton(onClick = { recent = !recent }) {
            Text(if (recent) "Showing last 10 reviewed games" else "Showing all reviewed games")
        }
        if (shown.size >= NEEDED) {
            Panel("Accuracy by game") {
                Bars(shown.takeLast(20).map { it.accuracy.toInt() }, 0, 100)
                Text("Average ${shown.map { it.accuracy }.average().toInt()}%")
            }
            Panel("Move quality") {
                val labels = shown.flatMap { it.labels }
                listOf("Brilliant", "Great", "Best", "Excellent", "Good", "Book", "Inaccuracy", "Mistake", "Blunder", "Miss")
                    .forEach { name ->
                        val n = labels.count { it == name }
                        if (n > 0) Text("$name: $n (${n * 100 / labels.size}%)")
                    }
            }
        }
        val puzzles = remember { puzzleSummary(loadPuzzles(context).map { difficulty(it) to it }) }
        if (puzzles.isNotEmpty()) Panel("Puzzle progress") { puzzles.forEach { Text(it) } }
        Panel("Fresh start") { ResetPanel(context, onMenu) }
        val openings = shown.filter { it.opening != "Not recognised" }.groupBy { it.opening }.filterValues { it.size >= 2 }
        if (openings.isNotEmpty()) Panel("Openings") {
            openings.entries.sortedByDescending { it.value.size }.forEach { (name, list) ->
                Text("$name: ${list.size} games, ${list.count { it.score == 1.0 }} won, " +
                    "${list.map { it.accuracy }.average().toInt()}% accuracy")
            }
        }
    }
}
