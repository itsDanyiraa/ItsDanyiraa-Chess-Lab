package com.itsdanyiraa.chesslab

/** Longest forced mate (in her moves) that a level always converts once full analysis finds it. */
fun mateReach(level: Level) = if (level.ordinal >= 5) 99 else 1 + level.ordinal / 2

private fun positionKey(moves: List<String>) = boardOf(moves).fen.split(" ").take(4).joinToString(" ")

/**
 * Move choice for the weakened levels. Mates are never picked at random, a clear advantage narrows
 * the margin for error, and while ahead she prefers candidates that do not revisit a position.
 */
fun pickWeak(moves: List<String>, lines: List<Line>, slack: Int, choose: (List<Line>) -> Line = { it.random() }): String {
    val top = lines.maxOf { it.score }
    if (top > 9000) return lines.first { it.score == top }.move
    val window = if (top > 300) minOf(slack, 60) else slack
    var pool = lines.filter { it.score >= top - window && (it.score > -9000 || top <= -9000) }
    if (top > 150) {
        val seen = (0..moves.size).map { positionKey(moves.take(it)) }.toSet()
        pool = pool.filter { positionKey(moves + it.move) !in seen }.ifEmpty { pool }
    }
    return choose(pool).move
}
