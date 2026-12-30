package com.itsdanyiraa.chesslab

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.CircleShape
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.dp

private val portraits = HashMap<String, ImageBitmap?>()

private fun load(context: android.content.Context, name: String): ImageBitmap? {
    // Missing files are cached too, so they are only looked for once.
    if (name !in portraits) portraits[name] = runCatching {
        context.assets.open(name).use { BitmapFactory.decodeStream(it).asImageBitmap() }
    }.getOrNull()
    return portraits[name]
}

/** Uses assets/chery_tina_<mood>.png when you add one, otherwise chery_tina.png. */
@Composable
fun Portrait(size: Int, mood: String = "") {
    val context = LocalContext.current
    val image = load(context, "chery_tina_${mood.lowercase()}.png") ?: load(context, "chery_tina.png")
    androidx.compose.animation.Crossfade(image, label = "face") {
        if (it != null) Image(it, "Chery Tina $mood", Modifier.size(size.dp), contentScale = ContentScale.Fit)
        else Box(Modifier.size(size.dp).background(Color(0xFF3B1470), CircleShape), contentAlignment = Alignment.Center) {
            Text("CT", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun App() {
    val prefs = LocalContext.current.getSharedPreferences("game", 0)
    var screen by remember { mutableStateOf("menu") }
    var choice by remember { mutableStateOf(2) }
    var manual by remember { mutableStateOf(prefs.getInt("manual", prefs.getInt("level", 2))) }
    var adaptive by remember { mutableStateOf(prefs.getBoolean("adaptive", true)) }
    val level = manual
    val rating = prefs.getInt("rating", 1000)

    fun start(ai: Boolean, fresh: Boolean) {
        val edit = prefs.edit().putBoolean("ai", ai)
        if (fresh) edit.remove("history").remove("redo").remove("resigned").remove("marks")
            .putBoolean("white", if (choice == 2) kotlin.random.Random.nextBoolean() else choice == 0).putInt("level", level)
            .putBoolean("adaptiveGame", ai && adaptive)
            .putInt("gameElo", if (ai && adaptive) rating else 0).putInt("manual", manual)
        edit.apply()
        screen = if (ai) "ai" else "local"
    }
    val wide = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 52.dp)
    val round = RoundedCornerShape(16.dp)
    BackHandler(screen != "menu") { screen = "menu" }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF151A3A), Color(0xFF2A1650), Color(0xFF0B0D1A))))) {
        if (screen == "backup") BackupScreen { screen = "menu" }
        else if (screen == "puzzles") PuzzleScreen { screen = "menu" }
        else if (screen == "profile") ProfileScreen { screen = "menu" }
        else if (screen == "review") ReviewScreen { screen = "menu" }
        else if (screen != "menu") GameScreen(screen == "ai") { screen = "menu" }
        else Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ITS DANYIRAA CHESS LAB", style = MaterialTheme.typography.headlineSmall)
            Text("One Mind. Many Worlds.", color = MaterialTheme.colorScheme.primary)
            Box(Modifier.clip(RoundedCornerShape(20.dp))) { Portrait(120) }
            Text(if (adaptive) "Your rating: $rating" +
                (if (prefs.getInt("ratedGames", 0) < PROVISIONAL_GAMES) " (Provisional)" else "") +
                "\nTina's matched strength: $rating"
                else "CHERY TINA \u00B7 ${Level.entries[level].label}")
            OutlinedButton(modifier = wide, shape = round, onClick = { adaptive = !adaptive; prefs.edit().putBoolean("adaptive", adaptive).apply() }) {
                Text(if (adaptive) "Mode: Adaptive (default)" else "Mode: Manual Elo")
            }
            if (!adaptive) OutlinedButton(modifier = wide, shape = round, onClick = {
                manual = (manual + 1) % Level.entries.size
                prefs.edit().putInt("manual", manual).apply()
            }) { Text("Difficulty: ${Level.entries[manual].label}") }
            OutlinedButton(modifier = wide, shape = round, onClick = { choice = (choice + 1) % 3 }) {
                Text("You play: ${listOf("White", "Black", "Random")[choice]}")
            }
            Button(modifier = wide, shape = round, onClick = { start(true, true) }) { Text("\u265E Play vs Chery Tina") }
            Button(modifier = wide, shape = round, onClick = { start(false, true) }) { Text("\u265F\uFE0E Local 2 Players / Free Practice") }
            OutlinedButton(modifier = wide, shape = round, onClick = { screen = "review" }) { Text("Saved games & review") }
            OutlinedButton(modifier = wide, shape = round, onClick = { screen = "puzzles" }) { Text("Puzzles from my mistakes") }
            OutlinedButton(modifier = wide, shape = round, onClick = { screen = "backup" }) { Text("Backup & restore") }
            OutlinedButton(modifier = wide, shape = round, onClick = { screen = "profile" }) { Text("Profile & rival history") }
            if (!prefs.getString("history", "").isNullOrEmpty())
                TextButton(onClick = { start(prefs.getBoolean("ai", false), false) }) { Text("Continue saved game") }
        }
    }
}
