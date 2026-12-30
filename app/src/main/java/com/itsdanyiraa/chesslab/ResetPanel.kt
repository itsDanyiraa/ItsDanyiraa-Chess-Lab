package com.itsdanyiraa.chesslab

import android.content.Context
import androidx.compose.material3.*
import androidx.compose.runtime.*

private val options = listOf(
    "Reset statistics" to "Clears wins, losses, draws, streaks, accuracy history, rating (back to 1000) and rating history.",
    "Reset Tina's memory" to "Tina forgets learned habits and weaknesses. Games played from now on teach her again.",
    "Reset everything" to "Does both of the above and sets puzzle attempts back to zero.")

private fun reset(context: Context, choice: Int) {
    val now = System.currentTimeMillis()
    val edit = context.getSharedPreferences("game", 0).edit()
    if (choice != 1) edit.remove("rating").remove("ratedGames").remove("ratingHistory")
        .putBoolean("adaptiveGame", false).putLong("statsSince", now)
    if (choice != 0) edit.putLong("memorySince", now)
    edit.commit()
    if (choice == 2) {
        val file = java.io.File(context.filesDir, "puzzles.txt")
        if (file.exists()) {
            val next = java.io.File(context.filesDir, "puzzles.tmp")
            next.writeText(file.readLines().mapNotNull { decodePuzzle(it) }
                .joinToString("") { it.copy(tries = 0, solved = 0).encode() + "\n" })
            next.renameTo(file)
        }
    }
}

@Composable
fun ResetPanel(context: Context, onDone: () -> Unit) {
    var asking by remember { mutableStateOf<Int?>(null) }
    var sure by remember { mutableStateOf(false) }
    options.forEachIndexed { i, (name, _) -> TextButton(onClick = { asking = i; sure = false }) { Text(name) } }
    asking?.let { choice ->
        AlertDialog(onDismissRequest = { asking = null },
            title = { Text(options[choice].first + "?") },
            text = { Text(options[choice].second + "\n\nSaved games are kept. This cannot be undone here, so export a backup first: " +
                "the automatic backup may be overwritten with the reset state." +
                if (sure) "\n\nTap once more to confirm." else "") },
            confirmButton = { TextButton(onClick = {
                if (!sure) sure = true else { reset(context, choice); asking = null; onDone() }
            }) { Text(if (sure) "Yes, reset" else "Reset") } },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } })
    }
}
