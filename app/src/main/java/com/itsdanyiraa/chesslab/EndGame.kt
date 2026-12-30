package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** `outcome` is "win", "lose", "draw" or, for two players, "mate". */
@Composable
fun EndGameDialog(ai: Boolean, outcome: String, status: String, moves: Int, rating: String,
    onReview: () -> Unit, onMenu: () -> Unit, onBoard: () -> Unit) {
    val line = remember { say("end_" + outcome) }
    Dialog(onDismissRequest = onBoard) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(when (outcome) { "win" -> "Victory"; "lose" -> "Defeat"; "draw" -> "Draw"; else -> "Game over" },
                    style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                if (ai) Portrait(112, when (outcome) { "win" -> "Disappointed"; "lose" -> "Celebrating"; else -> "Calm" })
                if (ai) Text(line, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                Text("$status \u00B7 ${(moves + 1) / 2} moves", textAlign = TextAlign.Center)
                if (rating.isNotEmpty()) Text(rating, textAlign = TextAlign.Center)
                Button(onClick = onReview, Modifier.fillMaxWidth()) { Text("Review this game") }
                OutlinedButton(onClick = onBoard, Modifier.fillMaxWidth()) { Text("Look at the board") }
                TextButton(onClick = onMenu) { Text("Main menu") }
            }
        }
    }
}
