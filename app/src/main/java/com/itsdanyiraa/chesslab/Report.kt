package com.itsdanyiraa.chesslab

const val NEEDED = 3

data class GameStat(val score: Double, val accuracy: Double, val labels: List<String>, val themes: Set<String>,
    val opening: String, val earlyQueen: Boolean, val endgame: Double?, val threw: Boolean)

/** Facts about your side of one reviewed game against her; null if it is not one. */
fun gameStat(record: Record, plies: List<Ply>): GameStat? {
    val colour = if (record.white == "You") 0 else if (record.black == "You") 1 else return null
    val own = plies.indices.filter { it % 2 == colour && it < record.moves.size }
    if (own.isEmpty()) return null
    val themes = own.filter { plies[it].label in badLabels }
        .mapNotNull { advise(record.moves.take(it + 1), plies[it]).theme }.toSet()
    val endgame = own.filter { i ->
        val pieces = boardOf(record.moves.take(i)).fen.substringBefore(" ")
        pieces.count { it.lowercaseChar() in "qrbn" } <= 4
    }.map { accuracy(plies[it].before, plies[it].after) }
    val queen = if (colour == 0) "d1" else "d8"
    val score = if (record.result == "1/2-1/2") 0.5 else if ((record.result == "1-0") == (colour == 0)) 1.0 else 0.0
    return GameStat(score, own.map { accuracy(plies[it].before, plies[it].after) }.average(),
        own.map { plies[it].label }, themes, opening(record.moves),
        own.any { it < 10 && record.moves[it].startsWith(queen) },
        if (endgame.isEmpty()) null else endgame.average(), score < 1.0 && own.any { plies[it].after >= 300 })
}

private val advice = mapOf("hanging" to "leaving pieces that can be captured", "defender" to "moving away defenders",
    "fork" to "allowing forks", "pin" to "allowing pins", "skewer" to "allowing skewers", "mate" to "allowing mating attacks",
    "material" to "losing material in exchanges", "missed mate" to "missing checkmates", "missed fork" to "missing forks",
    "missed pin" to "missing pins", "back rank" to "leaving the back rank weak", "discovered" to "allowing discovered attacks", "early queen" to "bringing the queen out early",
    "conversion" to "letting winning positions slip")

/** Habits seen in at least NEEDED different games, most frequent first. */
fun weaknesses(games: List<GameStat>): List<Pair<String, Int>> = (games.flatMap { it.themes } +
    games.filter { it.earlyQueen }.map { "early queen" } + games.filter { it.threw }.map { "conversion" })
    .groupingBy { it }.eachCount().filterValues { it >= NEEDED }.toList().sortedByDescending { it.second }
    .map { (advice[it.first] ?: it.first) to it.second }

/** Her spoken report. `games` are oldest first. */
fun report(games: List<GameStat>): List<String> {
    if (games.size < NEEDED) return listOf("I've studied ${games.size} of your games. Review ${NEEDED - games.size} more " +
        "and I can tell you something true about your play.")
    val lines = mutableListOf<String>()
    val good = games.flatMap { it.labels }.let { all ->
        all.count { it in listOf("Brilliant", "Great", "Best", "Excellent", "Book") } * 100 / all.size }
    lines.add("Across ${games.size} games, $good% of your moves were excellent, best or book.")
    val weak = weaknesses(games)
    lines.add(if (weak.isEmpty()) "No habit has shown up in $NEEDED games yet. That's a good sign."
        else "I keep seeing you ${weak[0].first}: ${weak[0].second} games. Practise that first.")
    if (games.size >= 6) {
        val change = games.takeLast(3).map { it.accuracy }.average() - games.dropLast(3).takeLast(3).map { it.accuracy }.average()
        lines.add(if (change >= 3) "Your last three games were more accurate than the three before."
            else if (change <= -3) "Your last three games were less accurate than the three before. Slow down a little."
            else "Your accuracy has been steady lately.")
    }
    val ends = games.mapNotNull { it.endgame }
    if (ends.size >= NEEDED) lines.add("In endgames your accuracy averages ${ends.average().toInt()}%.")
    return lines
}
