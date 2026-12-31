package com.itsdanyiraa.chesslab

/** Both scores are from the player's point of view. */
fun classify(playedBest: Boolean, before: Int, after: Int): String {
    if (!playedBest && before >= 300 && after in -100..150) return "Missed Win"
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

/** Why a move was weak, from the opponent's best reply. `moves` ends with that move. */
fun explain(moves: List<String>, reply: String): String {
    val board = boardOf(moves)
    val move = board.legalMoves().firstOrNull { it.toString() == reply } ?: return ""
    val san = sanOf(moves + reply).last()
    val mine = if (board.sideToMove.name == "WHITE") com.github.bhlangonijr.chesslib.Side.BLACK
        else com.github.bhlangonijr.chesslib.Side.WHITE
    val taken = board.getPiece(move.to)
    val loose = board.squareAttackedBy(move.to, mine) == 0L
    board.doMove(move)
    if (board.isMated()) return "It allows checkmate with $san."
    val forked = com.github.bhlangonijr.chesslib.Square.entries.filter {
        it.name != "NONE" && board.getPiece(it).pieceSide == mine &&
            board.getPiece(it).pieceType?.name in listOf("KING", "QUEEN", "ROOK", "BISHOP", "KNIGHT") &&
            board.squareAttackedBy(it, board.getPiece(move.to).pieceSide) and move.to.bitboard != 0L
    }
    return when {
        forked.size >= 2 -> "It allows $san, a fork on " + forked.joinToString(" and ") { it.name.lowercase() } + "."
        taken.name != "NONE" -> "Your opponent can play $san, taking your ${taken.pieceType.name.lowercase()}" +
            if (loose) ", which has no defender." else "."
        board.isKingAttacked() -> "It lets your opponent check you with $san."
        else -> "The strongest reply is $san."
    }
}

/** Plain facts about a suggested move, read from the board. */
fun idea(moves: List<String>, uci: String): String {
    val board = boardOf(moves)
    val move = board.legalMoves().first { it.toString() == uci }
    val piece = board.getPiece(move.from)
    val taken = board.getPiece(move.to)
    val type = piece.pieceType.name
    val home = if (piece.pieceSide.name == "WHITE") '1' else '8'
    val facts = mutableListOf<String>()
    if (taken.name != "NONE") facts.add("captures the ${taken.pieceType.name.lowercase()}")
    if (type == "KING" && kotlin.math.abs(move.from.name[0] - move.to.name[0]) == 2) facts.add("castles the king to safety")
    if ((type == "KNIGHT" || type == "BISHOP") && move.from.name[1] == home) facts.add("develops the ${type.lowercase()}")
    if (move.to.name in listOf("D4", "E4", "D5", "E5")) facts.add("takes a central square")
    board.doMove(move)
    if (board.isMated()) return "It's checkmate!"
    if (board.isKingAttacked()) facts.add("gives check")
    val attacked = com.github.bhlangonijr.chesslib.Square.entries.filter {
        it.name != "NONE" && board.getPiece(it).name != "NONE" && board.getPiece(it).pieceSide != piece.pieceSide &&
            board.getPiece(it).pieceType.name in listOf("QUEEN", "ROOK", "BISHOP", "KNIGHT") &&
            board.squareAttackedBy(it, piece.pieceSide) and move.to.bitboard != 0L
    }
    if (attacked.isNotEmpty()) facts.add("attacks the " + attacked.joinToString(" and the ") { board.getPiece(it).pieceType.name.lowercase() })
    val line = moves + uci
    facts.addAll(motifs(line).map { it.second })
    val notes = positional(line).joinToString("") { " $it" }
    return (if (facts.isEmpty()) "It's a quiet move with no immediate tactic."
        else "This move " + facts.distinct().joinToString(", ") + ".") + notes
}
