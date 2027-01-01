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

/**
 * A weaker player that still plays chess: it favours good moves, normally takes a free piece and keeps
 * its own, and only now and then overlooks one. Lower ratings have a wider margin.
 */
fun humanPick(moves: List<String>, lines: List<Line>, slack: Int,
    random: kotlin.random.Random = kotlin.random.Random.Default, choose: (List<Line>) -> Line = { it.first() }): String {
    val best = lines.maxOf { it.score }
    if (best > 9000) return lines.first { it.score == best }.move
    var pool = lines.filter { it.score >= best - slack && (it.score > -9000 || best <= -9000) }
    // The occasional oversight is the only time the basic checks are skipped.
    if (random.nextInt(2000) < slack) {
        // A real slip: any move within twice the usual margin, without looking twice.
        val loose = lines.filter { it.score >= best - slack * 2 && it.score > -9000 }.sortedByDescending { it.score }
        return loose.drop(loose.size / 2).ifEmpty { pool }.random(random).move
    } else {
        val board = boardOf(moves)
        val free = pool.filter { line ->
            val move = board.legalMoves().firstOrNull { it.toString() == line.move }
            move != null && isCapture(board, move) && see(board, move.to) >= 3 && line.score >= best - 100
        }
        if (free.isNotEmpty()) return free.maxBy { it.score }.move
        pool = pool.filter { line -> hanging(boardOf(moves + line.move))?.first.let { it == null || it == "pawn" } }.ifEmpty { pool }
    }
    val temperature = (slack / 3.0).coerceAtLeast(8.0)
    val weights = pool.map { kotlin.math.exp((it.score - best) / temperature) }
    var at = random.nextDouble() * weights.sum()
    val index = weights.indexOfFirst { at -= it; at <= 0 }.coerceAtLeast(0)
    return choose(listOf(pool[index]) + pool.filter { kotlin.math.abs(it.score - pool[index].score) <= 30 }).move
}
