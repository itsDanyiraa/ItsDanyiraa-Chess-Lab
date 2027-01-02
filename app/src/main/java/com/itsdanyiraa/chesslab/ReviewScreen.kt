package com.itsdanyiraa.chesslab

import androidx.compose.ui.text.font.FontWeight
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
    val prefs = context.getSharedPreferences("game", 0)
    if (alreadySaved(prefs.getString("savedMoves", null), loadGames(context).lastOrNull()?.moves, record.moves)) return null
    writeSafely(file(context), file(context).let { if (it.exists()) it.readText() else "" } + record.encode() + "\n")
    prefs.edit().putString("savedMoves", record.moves.joinToString(" ")).apply()
    val opponent = prefs.getInt("gameElo", 0)
    if (!prefs.getBoolean("adaptiveGame", false) || opponent == 0 || record.moves.size < 4) return null
    val score = if (record.result == "1/2-1/2") 0.5
        else if ((record.result == "1-0") == (record.black == "Chery Tina")) 1.0 else 0.0
    val old = prefs.getInt("rating", 300)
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
    // Only the rows on screen are built, so a large library scrolls smoothly.
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp), list,
        horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TextButton(onClick = onMenu) { Text("\u2190 Back") }
                Text("Saved games", style = MaterialTheme.typography.headlineSmall)
                Text("Tap a game to open its analysis", color = BrandLilac, style = MaterialTheme.typography.bodySmall)
                if (games.isEmpty()) Text("No finished games yet. Completed games appear here.")
            }
        }
        items(games.size) { at -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val g = games[at]
            val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(g.time))
            val side = if (g.white == "You") "1-0" else if (g.black == "You") "0-1" else null
            val outcome = if (side == null) "Local" else if (g.result == "1/2-1/2") "Draw" else if (g.result == side) "Won" else "Lost"
            val day = java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG)
            if (at == 0 || day.format(java.util.Date(games[at - 1].time)) != day.format(java.util.Date(g.time)))
                Text(day.format(java.util.Date(g.time)), Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleSmall)
            val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(g.time))
            Surface(onClick = { game = g }, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(vertical = 4.dp),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), color = BrandPanel) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val black = g.black == "You"
                    Box(Modifier.size(46.dp).background(if (black) Color(0xFF3B2A63) else Color(0xFFDDD3F5),
                        androidx.compose.foundation.shape.RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        PieceImage(if (black) "BLACK_KING" else "WHITE_KING", 36.dp)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text("${g.white} vs ${g.black}", style = MaterialTheme.typography.titleSmall)
                        Text("$time · ${(g.moves.size + 1) / 2} moves", style = MaterialTheme.typography.bodySmall, color = BrandLilac)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(outcome, fontWeight = FontWeight.Bold,
                            color = if (outcome == "Won") BrandWin else if (outcome == "Lost") BrandLoss else BrandLilac)
                        Text(g.result, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("  ›", style = MaterialTheme.typography.titleLarge, color = BrandLilac)
                }
            }
        }
        } }
    }
}
