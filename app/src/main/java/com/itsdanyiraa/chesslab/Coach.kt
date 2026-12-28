package com.itsdanyiraa.chesslab

/** Both scores are from the player's point of view. */
fun classify(playedBest: Boolean, before: Int, after: Int): String {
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

fun comment(label: String, better: String) = when (label) {
    "Best" -> "Excellent! You found the engine's top move."
    "Excellent", "Good" -> "$label move. Keep it up!"
    else -> "That was ${if (label == "Inaccuracy") "an inaccuracy" else "a ${label.lowercase()}"}. $better was stronger."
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
