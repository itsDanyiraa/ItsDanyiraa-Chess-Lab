package com.itsdanyiraa.chesslab

import kotlin.math.exp

data class Record(val time: Long, val white: String, val black: String, val result: String, val moves: List<String>) {
    fun encode() = listOf(time, white, black, result, moves.joinToString(" ")).joinToString("|")

    fun pgn(): String {
        val date = java.text.SimpleDateFormat("yyyy.MM.dd", java.util.Locale.US).format(java.util.Date(time))
        val text = sanOf(moves).chunked(2).mapIndexed { i, p -> "${i + 1}. ${p.joinToString(" ")}" }.joinToString(" ")
        return "[Event \"CT Chess Lab\"]\n[Site \"?\"]\n[Date \"$date\"]\n[Round \"-\"]\n" +
            "[White \"$white\"]\n[Black \"$black\"]\n[Result \"$result\"]\n\n$text $result\n"
    }
}

fun decode(line: String): Record? {
    val p = line.split("|")
    val time = p.getOrNull(0)?.toLongOrNull() ?: return null
    return if (p.size == 5) Record(time, p[1], p[2], p[3], p[4].split(" ")) else null
}

/** Winning chances 0..100 from centipawns, using the curve Lichess publishes. */
fun winChance(cp: Int) = 50 + 50 * (2 / (1 + exp(-0.00368208 * cp)) - 1)

/** Per-move accuracy from the drop in winning chances (Lichess formula, averaged by the caller). */
fun accuracy(before: Int, after: Int): Double {
    val drop = (winChance(before) - winChance(after)).coerceAtLeast(0.0)
    return (103.1668 * exp(-0.04354 * drop) - 3.1669).coerceIn(0.0, 100.0)
}

/** White's view of a finished position, or null if the engine is needed. */
fun terminalScore(board: com.github.bhlangonijr.chesslib.Board): Int? = when {
    board.isMated() -> if (board.sideToMove.name == "WHITE") -10000 else 10000
    isOver(board) -> 0
    else -> null
}

/** `marker` is the game already saved from this sitting: empty once a new game starts, null before this version. */
fun alreadySaved(marker: String?, lastSaved: List<String>?, moves: List<String>) =
    if (marker == null) lastSaved == moves else marker == moves.joinToString(" ")
