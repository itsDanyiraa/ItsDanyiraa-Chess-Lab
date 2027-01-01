package com.itsdanyiraa.chesslab

import kotlin.math.pow
import kotlin.math.roundToInt

/** One finished Arena match. score is Tina's: 1, 0.5 or 0. rating is hers after it. */
data class Bout(val id: Long, val score: Double, val rating: Int, val change: Int, val habits: List<String>, val config: String = "") {
    fun encode() = "$id:$score:$rating:$change:${habits.joinToString("+")}" + if (config.isEmpty()) "" else ":$config"
}

const val ARENA_START = 1800

fun bouts(text: String?): List<Bout> = text.orEmpty().split(";").mapNotNull {
    val p = it.split(":")
    runCatching { Bout(p[0].toLong(), p[1].toDouble(), p[2].toInt(), p[3].toInt(), p[4].split("+").filter { h -> h.isNotEmpty() }, p.getOrElse(5) { "" }) }.getOrNull()
}

fun arenaRating(history: List<Bout>) = history.lastOrNull()?.rating ?: ARENA_START

/** Stockfish holds the mirror of Tina's rating, so the pool always adds up to 3600. */
fun rivalRating(tina: Int) = 2 * ARENA_START - tina

fun eloChange(mine: Int, theirs: Int, score: Double, k: Int = 32) =
    (k * (score - 1.0 / (1.0 + 10.0.pow((theirs - mine) / 400.0)))).roundToInt()

/** A match counts once. Only call this for a game that reached a real ending. */
fun recordBout(history: List<Bout>, id: Long, score: Double, habits: List<String>, config: String = ""): List<Bout> {
    if (history.any { it.id == id }) return history
    val rating = arenaRating(history)
    val change = eloChange(rating, rivalRating(rating), score)
    return (history + Bout(id, score, rating + change, change, habits, config)).takeLast(200)
}

/** What one colour did in one game, found by replaying the moves. */
fun opponentHabits(moves: List<String>, white: Boolean): List<String> {
    val sans = sanOf(moves)
    var king = 0; var queen = 0; var checks = 0; var storm = 0; var trades = 0
    val found = mutableSetOf<String>()
    moves.indices.filter { (it % 2 == 0) == white }.forEach { i ->
        val file = moves[i][2]
        val rank = moves[i][3].digitToInt().let { if (white) it else 9 - it }
        if (rank >= 5 && file in "fgh") king++
        if (rank >= 5 && file in "abc") queen++
        if (sans[i].endsWith("+")) checks++
        if (rank >= 4 && sans[i].first() in "abcfgh" && 'x' !in sans[i]) storm++
        if (i < 30 && 'x' in sans[i]) trades++
        if (i < 16 && sans[i].startsWith("Q")) found.add("early queen")
        runCatching { motifs(moves.take(i + 1)) }.getOrNull()?.forEach { found.add(it.first) }
    }
    if (king >= 3) found.add("kingside attack")
    if (queen >= 3) found.add("queenside attack")
    if (checks >= 4) found.add("many checks")
    if (storm >= 4) found.add("pawn storm")
    if (trades >= 5) found.add("early exchanges")
    return found.toList()
}

data class Tendency(val name: String, val games: Int, val total: Int, val confidence: String, val trend: String, val last: Long)

/** Needs three games and at least four in ten. */
fun comparable(history: List<Bout>) = history.filter { it.config == FULL }.let { if (it.size >= 3) it else history }

const val FULL = "sf18-full"

fun tendencies(all: List<Bout>): List<Tendency> = comparable(all).let { history -> history.flatMap { it.habits }.filterNot { it.startsWith("tina:") }.distinct().mapNotNull { name ->
    val seen = history.filter { name in it.habits }
    if (seen.size < 3 || seen.size * 10 < history.size * 4) return@mapNotNull null
    val fresh = history.takeLast(5).any { name in it.habits }
    val half = history.size / 2
    fun share(list: List<Bout>) = if (list.isEmpty()) 0.0 else list.count { name in it.habits }.toDouble() / list.size
    val shift = share(history.drop(half)) - share(history.take(half))
    Tendency(name, seen.size, history.size, if (!fresh) "low" else if (seen.size >= 8) "high" else if (seen.size >= 5) "medium" else "low",
        if (shift > 0.2) "more often" else if (shift < -0.2) "less often" else "steady", seen.last().id)
}.sortedByDescending { it.games } }

/** The side Tina should guard. */
fun guardWing(known: List<Tendency>): String? = known.firstNotNullOfOrNull {
    when (it.name) { "kingside attack" -> "kingside"; "queenside attack" -> "queenside"; else -> null }
}

/** A slip of Tina's seen in three of her last eight matches. */
fun ownLesson(history: List<Bout>): String? = history.takeLast(8).flatMap { it.habits }.filter { it.startsWith("tina:") }
    .groupingBy { it }.eachCount().filter { it.value >= 3 }.maxByOrNull { it.value }?.key?.removePrefix("tina:")

fun openingWords(known: List<Tendency>, n: Int): String {
    val top = known.firstOrNull()?.name ?: return "Set us up and press Start. I'm ready."
    val plan = when (top) {
        "kingside attack", "pawn storm" -> "Coming at my king is becoming a habit over there. I'll keep it covered."
        "queenside attack" -> "That queenside pressure again, I expect. I'll have pieces waiting."
        "early exchanges" -> "Stockfish likes swapping early. I'd rather keep some pieces on."
        "early queen" -> "That queen tends to come out early. I'll make her regret it if I can."
        "many checks" -> "A lot of checks come my way. I'm finding my king a quiet corner."
        else -> "I've been caught by that $top before. I'm looking out for it."
    }
    return listOf(plan, "New game. $plan", "Right. $plan")[n % 3]
}

/** A quiet positional point, only when the board shows it. */
fun strategy(past: List<String>, uci: String): String? = runCatching {
    val after = boardOf(past + uci)
    val square = com.github.bhlangonijr.chesslib.Square.valueOf(uci.substring(2, 4).uppercase())
    val piece = after.getPiece(square)
    val pawnsOnFile = com.github.bhlangonijr.chesslib.Square.entries.filter {
        it.name != "NONE" && it.name[0] == square.name[0] && after.getPiece(it).name.endsWith("PAWN")
    }.map { after.getPiece(it).pieceSide }
    val file = uci[2]
    when {
        piece.name.endsWith("ROOK") && pawnsOnFile.isEmpty() -> "My rook takes the open $file-file. That's a long-term asset, not a threat yet."
        piece.name.endsWith("ROOK") && piece.pieceSide !in pawnsOnFile -> "I'm putting my rook on the half-open $file-file, to lean on that pawn later."
        piece.name.endsWith("PAWN") && uci.substring(2) in listOf("d4", "e4", "d5", "e5") -> "I want a say in the centre. My pieces will have more room behind that pawn."
        else -> null
    }
}.getOrNull()
