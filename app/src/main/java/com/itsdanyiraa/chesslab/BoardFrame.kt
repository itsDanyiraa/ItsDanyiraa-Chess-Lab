package com.itsdanyiraa.chesslab

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Evaluation bar and coordinates around a square board. score is White's view; null = unknown. */
@Composable
fun BoardFrame(turned: Boolean, score: Int?, stale: Boolean, modifier: Modifier, board: @Composable () -> Unit) {
    val share by animateFloatAsState(score?.let { (winChance(it) / 100).toFloat() } ?: 0.5f, tween(300), label = "eval")
    BoxWithConstraints(modifier) {
        val side = maxWidth - 28.dp
        val label = MaterialTheme.typography.labelSmall
        val tint = MaterialTheme.colorScheme.primary
        Column {
            Row(Modifier.height(side)) {
                Box(Modifier.width(10.dp).fillMaxHeight().alpha(if (stale) 0.5f else 1f)
                    .background(if (score == null) Color.Gray else if (turned) Color.White else Color.Black)
                    .semantics { contentDescription = score?.let { "White ${(share * 100).toInt()} percent" } ?: "No evaluation" },
                    contentAlignment = Alignment.BottomCenter) {
                    if (score != null) Box(Modifier.fillMaxWidth()
                        .fillMaxHeight(if (turned) 1f - share else share)
                        .background(if (turned) Color.Black else Color.White))
                }
                Spacer(Modifier.width(4.dp))
                Column(Modifier.width(14.dp).fillMaxHeight()) {
                    for (row in 0..7) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("${if (turned) row + 1 else 8 - row}", color = tint, style = label)
                    }
                }
                Box(Modifier.size(side)) { board() }
            }
            Row(Modifier.padding(start = 28.dp).width(side)) {
                for (col in 0..7) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text("${'A' + if (turned) 7 - col else col}", color = tint, style = label)
                }
            }
        }
    }
}
