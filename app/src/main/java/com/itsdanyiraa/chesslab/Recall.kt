package com.itsdanyiraa.chesslab

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private fun icons(pieces: List<String>) = pieces.joinToString("") {
    mapOf("PAWN" to "♟\uFE0E", "KNIGHT" to "♞", "BISHOP" to "♝", "ROOK" to "♜", "QUEEN" to "♛")[it.substringAfter("_")] ?: ""
}

/** Captured pieces, the material difference, and a read-only look at earlier positions. */
@Composable
fun MaterialPanel(moves: List<String>, turned: Boolean) {
    val taken = remember(moves) { captures(moves) }
    val (diff, points) = remember(moves) { balance(moves) }
    var at by remember { mutableStateOf<Int?>(null) }
    listOf("WHITE" to "Black", "BLACK" to "White").forEach { (lost, taker) ->
        val lead = if (taker == "White") points else -points
        Text("$taker took ${icons(taken.map { it.second }.filter { it.startsWith(lost) })}" + if (lead > 0) "  +$lead" else "",
            style = MaterialTheme.typography.bodyMedium)
    }
    val extra = diff.filterValues { it != 0 }.entries.joinToString(", ") {
        "${if (it.value > 0) "White" else "Black"} +${kotlin.math.abs(it.value)} ${it.key.lowercase()}"
    }
    if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.labelSmall)
    TextButton(enabled = moves.isNotEmpty(), onClick = { at = moves.size - 1 }) { Text("Look back (game and rating unchanged)") }
    at?.let { n ->
        val line = moves.take(n)
        val last = taken.firstOrNull { it.first == n - 1 }
        AlertDialog(onDismissRequest = { at = null },
            title = { Text(if (n == 0) "Start position" else "After ${(n + 1) / 2}${if (n % 2 == 1) "." else "..."} ${sanOf(line).last()}") },
            text = {
                Column {
                    BoardFrame(turned, null, false, Modifier.widthIn(max = 260.dp).fillMaxWidth()) {
                        ChessBoard(line, turned, null, emptyList(), checkedKing(boardOf(line)), onTap = {},
                            onDragStart = { false }, onDrop = { _, _ -> false }) { _, _, _ -> }
                    }
                    Text(if (last == null) "Nothing was captured on this move." else
                        "Captured on ${line.last().substring(2, 4)}: ${last.second.replace('_', ' ').lowercase()}")
                    Row {
                        TextButton(enabled = n > 0, onClick = { at = n - 1 }) { Text("◀ Earlier") }
                        TextButton(enabled = n < moves.size, onClick = { at = n + 1 }) { Text("Later ▶") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { at = null }) { Text("Back to game") } })
    }
}
