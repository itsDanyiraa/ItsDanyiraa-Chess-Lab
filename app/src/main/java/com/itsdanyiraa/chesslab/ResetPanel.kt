package com.itsdanyiraa.chesslab

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*

private val options = listOf(
    "Reset statistics" to "Clears wins, losses, draws, streaks, accuracy history, rating (back to 1000) and rating history.",
    "Reset Tina's memory" to "Tina forgets learned habits and weaknesses. Games played from now on teach her again.",
    "Reset everything" to "PERMANENTLY deletes all saved and unfinished games, reviews, analysis, ratings, statistics, puzzles, Tina's memory, settings and automatic backups. Files you exported yourself are not touched.")

private fun reset(context: Context, choice: Int) {
    if (choice == 2) {
        val files = wipeFiles(context.filesDir)
        val prefs = listOf("game", "sound").all { context.getSharedPreferences(it, 0).edit().clear().commit() }
        android.widget.Toast.makeText(context, if (files && prefs) "Fresh start complete." else "Some data could not be deleted. Please try again.",
            android.widget.Toast.LENGTH_LONG).show()
        // A new task, so no screen keeps old values in memory.
        context.startActivity(context.packageManager.getLaunchIntentForPackage(context.packageName)!!
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        return
    }
    val now = System.currentTimeMillis()
    val edit = context.getSharedPreferences("game", 0).edit()
    if (choice != 1) edit.remove("rating").remove("ratedGames").remove("ratingHistory")
        .putBoolean("adaptiveGame", false).putLong("statsSince", now)
    if (choice != 0) edit.putLong("memorySince", now)
    edit.commit()
}

@Composable
fun ResetPanel(context: Context, onDone: () -> Unit) {
    var asking by remember { mutableStateOf<Int?>(null) }
    var sure by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    options.forEachIndexed { i, (name, _) -> TextButton(onClick = { asking = i; sure = false; typed = "" }) { Text(name) } }
    asking?.let { choice ->
        AlertDialog(onDismissRequest = { asking = null },
            title = { Text(options[choice].first + "?") },
            text = { androidx.compose.foundation.layout.Column {
                Text(options[choice].second + (if (choice < 2) "\n\nSaved games are kept. Export a backup first if you may want to go back."
                    else "\n\nThis cannot be undone. Type RESET to continue.") + if (sure) "\n\nTap once more to confirm." else "")
                if (choice == 2) OutlinedTextField(typed, { typed = it }, singleLine = true)
            } },
            confirmButton = { TextButton(enabled = choice < 2 || typed.trim() == "RESET", onClick = {
                if (!sure) sure = true else { reset(context, choice); asking = null; onDone() }
            }) { Text(if (sure) "Yes, reset" else "Reset") } },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } })
    }
}
