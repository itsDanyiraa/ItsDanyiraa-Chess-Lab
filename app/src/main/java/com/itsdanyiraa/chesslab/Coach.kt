package com.itsdanyiraa.chesslab

/** Both scores are from the player's point of view. */
fun classify(playedBest: Boolean, before: Int, after: Int): String {
    val loss = before.coerceIn(-1000, 1000) - after.coerceIn(-1000, 1000)
    return when {
        playedBest -> "Best"
        loss <= 20 -> "Excellent"
        loss <= 50 -> "Good"
        loss <= 100 -> "Inaccuracy"
        loss <= 250 -> "Mistake"
        else -> "Blunder"
    }
}

fun comment(label: String, better: String) = when (label) {
    "Best" -> "Excellent! You found the engine's top move."
    "Excellent", "Good" -> "$label move. Keep it up!"
    else -> "That was ${if (label == "Inaccuracy") "an inaccuracy" else "a ${label.lowercase()}"}. $better was stronger."
}
