package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

private val kinds = listOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)

/** The move number of each capture with the captured piece, read by replaying the game. */
fun captures(moves: List<String>): List<Pair<Int, String>> = moves.indices.mapNotNull { i ->
    val before = boardOf(moves.take(i))
    val move = before.legalMoves().firstOrNull { it.toString() == moves[i] } ?: return@mapNotNull null
    if (!isCapture(before, move)) null else {
        val target = before.getPiece(move.to)
        i to if (target.name == "NONE") (if (i % 2 == 0) "BLACK_PAWN" else "WHITE_PAWN") else target.name
    }
}

/** Piece counts, White minus Black, plus the points total. */
fun balance(moves: List<String>): Pair<Map<String, Int>, Int> {
    val board = boardOf(moves)
    val diff = kinds.associate { (kind, _) ->
        val on = Square.entries.filter { it.name != "NONE" }.map { board.getPiece(it).name }
        kind to on.count { it == "WHITE_$kind" } - on.count { it == "BLACK_$kind" }
    }
    return diff to kinds.sumOf { diff.getValue(it.first) * it.second }
}

/** Concrete things a legal move does, each checked on the board. */
fun why(past: List<String>, uci: String): List<String> = runCatching {
    val before = boardOf(past)
    val move = before.legalMoves().first { it.toString() == uci }
    val line = past + uci
    val after = boardOf(line)
    if (after.isMated) return listOf("gives checkmate")
    val found = mutableListOf<String>()
    val moved = before.getPiece(move.from)
    if (isCapture(before, move)) {
        val target = before.getPiece(move.to)
        val name = if (target.name == "NONE") "pawn" else target.pieceType.name.lowercase()
        found.add(if (see(after, move.to) == 0) "wins a $name that cannot be profitably taken back" else "captures the $name")
    }
    motifs(line).firstOrNull()?.let { found.add(it.second) }
    if (after.isKingAttacked) found.add("gives check")
    // Was the moving piece in danger, and is it safe now?
    if (!before.isKingAttacked) {
        val parts = before.fen.split(" ").toMutableList()
        parts[1] = if (parts[1] == "w") "b" else "w"; parts[3] = "-"
        val theirs = com.github.bhlangonijr.chesslib.Board().apply { loadFromFen(parts.joinToString(" ")) }
        if (see(theirs, move.from) > 0 && see(after, move.to) == 0)
            found.add("moves your ${moved.pieceType.name.lowercase()} out of danger")
    }
    if (moved.pieceType.name == "KING" && kotlin.math.abs(move.from.ordinal % 8 - move.to.ordinal % 8) == 2)
        found.add("castles the king to safety")
    else if (past.size < 20 && moved.pieceType.name in listOf("KNIGHT", "BISHOP") && move.from.name.last() in "18" &&
        past.none { it.substring(2, 4) == uci.substring(0, 2) })
        found.add("brings a new piece into play")
    found.take(2)
}.getOrDefault(emptyList())

/** Said during a game, only when the move just played matches a habit Tina already knows. */
fun remark(habits: Set<String>, moves: List<String>, turn: Int): Pair<String, String>? {
    if (moves.isEmpty()) return null
    val last = moves.last()
    val san = sanOf(moves).last()
    val name = if (moves.size in 5..10) opening(moves) else "Not recognised"
    if ("opening:$name" in habits) {
        val lines = listOf("Going for the $name again? I remember how you like to develop.", "Ah, the $name. We've been here before.",
            "Your old friend, the $name. All right, show me.")
        return "opening:$name" to lines[turn % lines.size]
    }
    val key = when {
        san == "O-O" -> "castles short"
        san == "O-O-O" -> "castles long"
        moves.size <= 16 && san.startsWith("Q") -> "early queen"
        san.endsWith("+") -> "many checks"
        moves.size <= 20 && last[3] in (if (moves.size % 2 == 1) "5678" else "1234") -> "early attack"
        else -> return null
    }
    if (key !in habits) return null
    val lines = when (key) {
        "castles short" -> listOf("Short castling again? I was expecting that.", "Tucking the king on that side, like old times.", "I had a feeling your king would go there.")
        "castles long" -> listOf("The long way round again. You do like a sharp game.", "Long castling. That's so you.")
        "early queen" -> listOf("There's your queen. I wondered when she'd show up.", "Queen out early again? Let's see if I can chase her.")
        "many checks" -> listOf("Another check. You never could resist one.", "Still poking at my king, I see.")
        else -> listOf("Going for an early attack again? I remember how you like to play.", "Straight forward, as usual. Come on then.")
    }
    return key to lines[turn % lines.size]
}
