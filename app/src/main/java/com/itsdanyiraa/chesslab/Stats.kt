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

/** Everything the player created. Files exported outside the app are not here. */
fun wipeFiles(dir: java.io.File) =
    listOf("games.txt", "puzzles.txt", "puzzles.tmp", "analysis", "auto", "before-restore.bak")
        .map { java.io.File(dir, it) }.all { !it.exists() || it.deleteRecursively() }

data class Period(val start: java.time.LocalDate, val wins: Int, val draws: Int, val losses: Int, val accuracy: Int?) {
    val games get() = wins + draws + losses
    val score get() = if (games == 0) 0 else (wins * 100 + draws * 50) / games
}

/** unit 0 = day, 1 = week from Monday, 2 = month. Only periods with games against Tina, newest first. */
fun periods(games: List<Record>, accuracy: Map<Long, Double>, unit: Int,
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<Period> =
    games.filter { it.white == "You" || it.black == "You" }.groupBy {
        val day = java.time.Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate()
        when (unit) { 0 -> day; 1 -> day.minusDays(day.dayOfWeek.value - 1L); else -> day.withDayOfMonth(1) }
    }.map { (start, list) ->
        val draws = list.count { it.result == "1/2-1/2" }
        val wins = list.count { it.result == if (it.white == "You") "1-0" else "0-1" }
        val known = list.mapNotNull { accuracy[it.time] }
        Period(start, wins, draws, list.size - wins - draws, if (known.isEmpty()) null else known.average().toInt())
    }.sortedByDescending { it.start }
