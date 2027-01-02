package com.itsdanyiraa.chesslab

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

fun cachedPlies(context: Context, g: Record): List<Ply>? = java.io.File(context.filesDir, "analysis/${g.time}.txt")
    .let { if (it.exists()) decodeAnalysis(g.moves, it.readText()) else null }

@Composable
fun TrackerPanel(context: Context, games: List<Record>) {
    var colour by remember { mutableStateOf<Int?>(null) }
    var loaded by remember { mutableStateOf<Pair<List<Decision>, Set<Long>>?>(null) }
    LaunchedEffect(games) {
        loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val plies = games.associate { it.time to cachedPlies(context, it) }
            tactics(games) { plies[it.time] } to plies.filterValues { it != null }.keys
        }
    }
    val events = loaded?.first.orEmpty()
    val analysed = loaded?.second.orEmpty()
    val shown = events.filter { colour == null || it.colour == colour }
    val weak = remember(colour, loaded) { weaknesses(games, events, analysed, colour) }
    val habitsHere by produceState(emptyList<Habit>(), colour, games) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { habits(if (colour == null) games else games.filter { (if (colour == 0) it.white else it.black) == "You" }) }
                .getOrDefault(emptyList())
        }
    }
    Column(Modifier.fillMaxWidth().background(BrandPanel, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tactical tracker", style = MaterialTheme.typography.titleMedium, color = BrandLilac)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(null to "Both", 0 to "White", 1 to "Black").forEach { (c, n) -> FilterChip(colour == c, { colour = c }, { Text(n) }) }
        }
        if (loaded == null) Text("Working through your games\u2026")
        else if (shown.isEmpty()) Text("Nothing verified yet. Analysed games fill this in.")
        shown.map { it.theme }.distinct().forEach { theme ->
            val found = shown.count { it.theme == theme && it.success }
            val missed = shown.count { it.theme == theme && !it.success }
            val w = weak.firstOrNull { it.theme == theme }
            Text("${themeName(theme)}: $found found, $missed missed")
            ThinBar(found.toFloat() / (found + missed), BrandWin, Modifier.fillMaxWidth())
            if (w != null) Text(if (w.confidence == "low") "Too few games to call this a habit"
                else "Recurring, ${w.confidence} confidence, ${if (w.status == "ongoing") "stable" else w.status}",
                style = MaterialTheme.typography.labelSmall)
        }
        val good = strengths(events, colour)
        if (good.isNotEmpty()) {
            Text("Strengths", color = BrandLilac)
            good.forEach { Text(themeName(it), style = MaterialTheme.typography.bodySmall) }
        }
        if (habitsHere.isNotEmpty()) {
            Text("Playing habits", color = BrandLilac)
            habitsHere.forEach { Text("${habitName(it.key)} · ${it.games} of ${it.total} games, ${it.trend}", style = MaterialTheme.typography.bodySmall) }
        }
    }
}
