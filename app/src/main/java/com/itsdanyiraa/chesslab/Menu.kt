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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun Portrait(size: Int) =
    Image(painterResource(R.drawable.chery_tina), "Chery Tina", Modifier.size(size.dp))

@Composable
fun App() {
    val prefs = LocalContext.current.getSharedPreferences("game", 0)
    var screen by remember { mutableStateOf("menu") }
    var white by remember { mutableStateOf(prefs.getBoolean("white", true)) }
    var level by remember { mutableStateOf(prefs.getInt("level", 2)) }

    fun start(ai: Boolean, fresh: Boolean) {
        val edit = prefs.edit().putBoolean("ai", ai)
        if (fresh) edit.remove("history").remove("redo").remove("resigned").remove("marks")
            .putBoolean("white", white).putInt("level", level)
        edit.apply()
        screen = if (ai) "ai" else "local"
    }
    BackHandler(screen != "menu") { screen = "menu" }
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF151A3A), Color(0xFF2A1650), Color(0xFF0B0D1A))))) {
        if (screen == "review") ReviewScreen { screen = "menu" }
        else if (screen != "menu") GameScreen(screen == "ai") { screen = "menu" }
        else Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ITS DANYIRAA CHESS LAB", style = MaterialTheme.typography.headlineSmall)
            Text("One Mind. Many Worlds.", color = MaterialTheme.colorScheme.primary)
            Portrait(160)
            Text("CHERY TINA \u00B7 ${Level.entries[level].label}")
            OutlinedButton(onClick = { level = (level + 1) % Level.entries.size }) {
                Text("Difficulty: ${Level.entries[level].label}")
            }
            OutlinedButton(onClick = { white = !white }) {
                Text("You play: ${if (white) "White" else "Black"}")
            }
            Button(onClick = { start(true, true) }) { Text("\u265E Play vs Chery Tina") }
            Button(onClick = { start(false, true) }) { Text("\u265F\uFE0E Local 2 Players / Free Practice") }
            OutlinedButton(onClick = { screen = "review" }) { Text("Saved games & review") }
            if (!prefs.getString("history", "").isNullOrEmpty())
                TextButton(onClick = { start(prefs.getBoolean("ai", false), false) }) { Text("Continue saved game") }
        }
    }
}
