package com.itsdanyiraa.chesslab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
fun ProfileScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("game", 0) }
    val games = remember { loadGames(context) }
    val stats = remember { profile(games) }
    val rating = prefs.getInt("rating", 1000)
    val rated = prefs.getInt("ratedGames", 0)
    val history = prefs.getString("ratingHistory", "")!!.split(",").mapNotNull { it.toIntOrNull() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState())) {
        TextButton(onClick = onMenu) { Text("\u2190 Menu") }
        Portrait(140)
        Text("Your rating: $rating" + if (rated < PROVISIONAL_GAMES) " (Provisional)" else "",
            style = MaterialTheme.typography.headlineSmall)
        Text("In-app estimate from $rated rated games. Not a FIDE or online rating.")
        if (history.size > 1) {
            val low = history.min()
            val range = (history.max() - low).coerceAtLeast(1)
            Text("Last ${history.size} rated games: $low to ${history.max()}", Modifier.padding(top = 12.dp))
            Row(Modifier.height(80.dp).fillMaxWidth(), verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                history.forEach {
                    Box(Modifier.weight(1f).height((10 + 70 * (it - low) / range).dp)
                        .background(MaterialTheme.colorScheme.primary))
                }
            }
        }
        Text("Rival history", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
        if (stats.games == 0) Text("No finished games against Tina yet.")
        else {
            Text("Games ${stats.games}: you ${stats.wins}, Tina ${stats.losses}, draws ${stats.draws}")
            Text("Your win rate ${stats.winRate}%")
            Text("Winning streak: ${stats.streak} now, ${stats.bestStreak} longest")
            if (stats.openings.isNotEmpty())
                Text("Common openings: " + stats.openings.joinToString { "${it.first} (${it.second})" })
            Text("Recent", Modifier.padding(top = 8.dp))
            games.filter { it.white == "Chery Tina" || it.black == "Chery Tina" }.takeLast(10).reversed().forEach {
                val date = java.text.DateFormat.getDateInstance().format(java.util.Date(it.time))
                Text("$date  ${it.white} ${it.result} ${it.black}")
            }
        }
    }
}
