package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

/** A habit across your games against her. Recomputed from every saved game, so it never goes stale. */
data class Habit(val key: String, val games: Int, val total: Int, val recent: Double, val older: Double?, val last: Long) {
    val confidence get() = if (recent >= 0.6) "high" else if (recent >= 0.35) "medium" else "fading"
    val trend get() = when {
        older == null -> "steady"
        recent - older >= 0.2 -> "growing"
        older - recent >= 0.2 -> "fading"
        else -> "steady"
    }
}

private val cache = java.util.concurrent.ConcurrentHashMap<Record, Set<String>>()

/** Each game is replayed once per app run. */
private fun traits(game: Record): Set<String>? {
    cache[game]?.let { return it }
    val colour = if (game.white == "You") 0 else if (game.black == "You") 1 else return null
    val found = mutableSetOf<String>()
    var king = 0
    var queen = 0
    var checks = 0
    var offers = 0
    // A weakness is a habit only when it lasts and was not the price of extra material.
    val weak = HashMap<String, Int>()
    val board = com.github.bhlangonijr.chesslib.Board()
    for ((i, move) in game.moves.withIndex()) {
        // A damaged record stops here rather than crashing.
        val legal = board.legalMoves().firstOrNull { it.toString() == move } ?: break
        val piece = board.getPiece(legal.from).name
        board.doMove(legal)
        if (i % 2 != colour) continue
        if (i >= 20 && lead(board, board.sideToMove.flip()) <= 0)
            features(board).filter { it.side != board.sideToMove && (it.key == "isolated" || it.key == "backward") }
                .map { it.key }.distinct().forEach { weak[it] = (weak[it] ?: 0) + 1 }
        val rank = move[3] - '1'
        val forward = if (colour == 0) rank else 7 - rank
        if (i >= 8 && forward >= 3) { if (move[2] >= 'f') king++; if (move[2] <= 'c') queen++ }
        if (i < 10 && piece.endsWith("QUEEN")) found.add("early queen")
        if (i < 16 && forward >= 4) found.add("early attack")
        if (piece.endsWith("KING") && move[0] == 'e' && move[2] == 'g') found.add("castles short")
        if (piece.endsWith("KING") && move[0] == 'e' && move[2] == 'c') found.add("castles long")
        if (board.isKingAttacked()) checks++
        val line = game.moves.take(i + 1)
        val to = legal.to
        // Offered material: the opponent can win the moved piece for a net gain.
        if (i >= 10 && see(board, to) >= 2) offers++
        runCatching { motifs(line) }.getOrNull()?.forEach { found.add("tactic:" + it.first) }
        val heavy = Square.entries.count { it.name != "NONE" && board.getPiece(it).pieceType?.name in listOf("QUEEN", "ROOK", "BISHOP", "KNIGHT") }
        if (heavy <= 4 && piece.endsWith("KING") && forward in 2..5) found.add("active king")
    }
    weak.filterValues { it >= 6 }.keys.forEach { found.add("pawns:$it") }
    if (king >= 3 && king >= 2 * queen) found.add("kingside")
    if (queen >= 3 && queen >= 2 * king) found.add("queenside")
    if (checks >= 4) found.add("many checks")
    if (offers >= 2) found.add("offers material")
    val name = opening(game.moves)
    if (name != "Not recognised") found.add("opening:$name")
    cache[game] = found
    return found
}

/** Habits need three games and must show in a third of all games. The last ten decide confidence. */
fun habits(records: List<Record>): List<Habit> {
    val games = records.mapNotNull { r -> traits(r)?.let { r.time to it } }
    val recent = games.takeLast(10)
    val older = games.dropLast(10)
    return games.flatMap { it.second }.distinct().mapNotNull { key ->
        val seen = games.filter { key in it.second }
        if (seen.size < 3 || seen.size * 3 < games.size) null
        else Habit(key, seen.size, games.size, recent.count { key in it.second }.toDouble() / recent.size,
            if (older.size < 3) null else older.count { key in it.second }.toDouble() / older.size, seen.last().first)
    }.sortedByDescending { it.recent }
}

fun sentence(habit: Habit, turn: Int): String {
    val options = when {
        habit.key.startsWith("pawns:") -> habit.key.removePrefix("pawns:").let { listOf(
            "I've noticed you're often left with $it pawns without material to show for it. Check what will support a pawn before moving it.",
            "Lasting $it pawns keep appearing in your games. That's worth practising.") }
        habit.key == "kingside" -> listOf("You like pushing on the kingside. I'm watching that side.",
            "Your attacks often head for my kingside. Not for free today.", "Kingside pressure is your style. I've noticed.")
        habit.key == "queenside" -> listOf("You tend to press on the queenside. I'll keep guards there.",
            "Queenside pressure again today? I'm ready for it.", "I remember your play on the queenside.")
        habit.key == "early queen" -> listOf("Your queen likes to get out early.", "I expect your queen to appear soon.")
        habit.key == "early attack" -> listOf("You often attack early. I'll develop carefully.", "You don't wait long to come forward.")
        habit.key == "castles short" -> listOf("You usually castle short.", "I expect your king on the short side.")
        habit.key == "castles long" -> listOf("You like castling long. Bold.", "Long castling is becoming your thing.")
        habit.key == "many checks" -> listOf("You enjoy giving checks. My king remembers.", "You check often. I'll keep my king covered.")
        habit.key == "offers material" -> listOf("You're willing to leave material on offer. I'll check before taking it.")
        habit.key == "active king" -> listOf("Your king steps up in endgames. I'm ready for that.")
        habit.key.startsWith("tactic:") -> habit.key.removePrefix("tactic:").let {
            val name = if (it == "discovered") "discovered attack" else it
            listOf("You often find a $name. I'm watching for it.", "The $name is one of your weapons. Noted.") }
        else -> habit.key.removePrefix("opening:").let { listOf("You've played the $it several times. I know its shape now.",
            "The $it is familiar ground between us.") }
    }
    return options[turn % options.size] + if (habit.trend == "growing") " You're doing it more lately." else ""
}

fun attackedWing(habits: List<Habit>): String? =
    habits.firstOrNull { it.confidence != "fading" && (it.key == "kingside" || it.key == "queenside") }?.key

/** How well the side that just moved guards one wing of its own half. */
fun guard(moves: List<String>, wing: String): Int {
    val board = boardOf(moves)
    val them = board.sideToMove
    val her = them.flip()
    val files = if (wing == "kingside") 5..7 else 0..2
    val ranks = if (her.name == "WHITE") 0..2 else 5..7
    return files.sumOf { f -> ranks.sumOf { r ->
        val square = Square.squareAt(r * 8 + f)
        java.lang.Long.bitCount(board.squareAttackedBy(square, her)) - java.lang.Long.bitCount(board.squareAttackedBy(square, them))
    } }
}

/** Picks as before, then swaps to a candidate within 30 centipawns of it that guards your favourite wing better. */
fun wary(pool: List<Line>, moves: List<String>, wing: String?, pick: (List<Line>) -> Line = { it.random() }): Line {
    val first = pick(pool)
    if (wing == null || kotlin.math.abs(first.score) > 9000) return first
    return (listOf(first) + pool.filter { kotlin.math.abs(it.score - first.score) <= 30 }).maxBy { guard(moves + it.move, wing) }
}
