package com.itsdanyiraa.chesslab

import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun file(context: Context) = java.io.File(context.filesDir, "games.txt")

fun loadGames(context: Context): List<Record> =
    file(context).takeIf { it.exists() }?.readLines()?.mapNotNull { decode(it) } ?: emptyList()

/** Saves a finished game. Returns the rating change for a rated game. */
fun saveGame(context: Context, record: Record): String? {
    if (loadGames(context).lastOrNull()?.moves == record.moves) return null
    file(context).appendText(record.encode() + "\n")
    val prefs = context.getSharedPreferences("game", 0)
    val opponent = prefs.getInt("gameElo", 0)
    if (!prefs.getBoolean("adaptiveGame", false) || opponent == 0 || record.moves.size < 4) return null
    val score = if (record.result == "1/2-1/2") 0.5
        else if ((record.result == "1-0") == (record.black == "Chery Tina")) 1.0 else 0.0
    val old = prefs.getInt("rating", 1000)
    val count = prefs.getInt("ratedGames", 0)
    val next = newRating(old, opponent, score, count)
    val history = prefs.getString("ratingHistory", "")!!.split(",").filter { it.isNotEmpty() } + "$next"
    prefs.edit().putInt("rating", next).putInt("ratedGames", count + 1).putBoolean("adaptiveGame", false)
        .putString("ratingHistory", history.takeLast(30).joinToString(",")).apply()
    return "Your rating: $old \u2192 $next" + if (count + 1 < PROVISIONAL_GAMES) " (Provisional)" else ""
}

@Composable
fun ReviewScreen(onMenu: () -> Unit) {
    val context = LocalContext.current
    val games = remember { loadGames(context).reversed() }
    var game by remember { mutableStateOf<Record?>(null) }
    BackHandler(game != null) { game = null }
    val open = game
    if (open != null) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp)) { Studio(open) { game = null } }
        return
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = onMenu) { Text("\u2190 Back") }
        if (games.isEmpty()) Text("No finished games yet. Completed games appear here.")
        games.forEach { g ->
            val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(g.time))
            val side = if (g.white == "You") "1-0" else if (g.black == "You") "0-1" else null
            val outcome = if (side == null) "Local" else if (g.result == "1/2-1/2") "Draw" else if (g.result == side) "Won" else "Lost"
            Card(onClick = { game = g }, Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(vertical = 5.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${g.white} vs ${g.black}", style = MaterialTheme.typography.titleSmall)
                        Text("$date · ${(g.moves.size + 1) / 2} moves", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("$outcome  ${g.result}", color = when (outcome) {
                        "Won" -> androidx.compose.ui.graphics.Color(0xFF66D19E)
                        "Lost" -> androidx.compose.ui.graphics.Color(0xFFFF6B81)
                        else -> MaterialTheme.colorScheme.primary })
                }
            }
        }
    }
}
