package com.itsdanyiraa.chesslab

/** Resetting never deletes games: it only ignores those finished before the reset. */
fun since(games: List<Record>, cutoff: Long) = games.filter { it.time > cutoff }

/** One line for the whole set, then one per difficulty. No percentage below five puzzles. */
fun puzzleSummary(puzzles: List<Pair<String, Puzzle>>): List<String> {
    fun line(name: String, list: List<Puzzle>): String {
        val tries = list.sumOf { it.tries }
        val solved = list.sumOf { it.solved }
        val done = list.count { it.solved > 0 }
        val retries = list.sumOf { (it.tries - 1).coerceAtLeast(0) }
        return "$name: $done of ${list.size} completed" + (if (list.size >= 5) " (${done * 100 / list.size}%)" else "") +
            ". $tries attempts, $solved clean solves, ${tries - solved} other, $retries retries."
    }
    return if (puzzles.isEmpty()) emptyList() else listOf(line("All puzzles", puzzles.map { it.second })) +
        puzzles.groupBy({ it.first }, { it.second }).map { line(it.key, it.value) }
}
