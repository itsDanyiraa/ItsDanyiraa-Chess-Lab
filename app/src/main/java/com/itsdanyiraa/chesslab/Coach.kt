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

fun comment(label: String, turn: Int, nudge: String) = when (label) {
    "Best" -> listOf("Lovely! That's the top move.", "Spot on!", "Sharp eyes!")[turn % 3]
    "Excellent", "Good" -> listOf("Nice idea. Let's see what happens.", "Solid move!", "I like that. My turn!")[turn % 3]
    else -> listOf("Hmm. ", "Not quite, but no worries. ", "Take your time. ")[turn % 3] + nudge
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

/** A nudge after a weak move. It never names the better move or the opponent's reply. */
fun hint(moves: List<String>, reply: String): String {
    val board = boardOf(moves)
    val move = board.legalMoves().firstOrNull { it.toString() == reply } ?: return "Take another look at the position."
    val mine = if (board.sideToMove.name == "WHITE") com.github.bhlangonijr.chesslib.Side.BLACK
        else com.github.bhlangonijr.chesslib.Side.WHITE
    val target = board.getPiece(move.to)
    val name = if (target.name == "NONE") "" else target.pieceType.name.lowercase()
    val loose = name.isNotEmpty() && board.squareAttackedBy(move.to, mine) == 0L
    board.doMove(move)
    return when {
        board.isMated() -> "Careful! Look very closely at your king's safety."
        loose -> "Take another look at your $name. Is it still protected?"
        name.isNotEmpty() -> "Your $name can be captured. Is that trade good for you?"
        board.isKingAttacked() -> "Your king can be checked now. Which squares did you leave open?"
        else -> "There was something stronger. Look for checks, captures and threats."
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
    if (type == "KING" && kotlin.math.abs(move.from.name[0] - move.to.name[0]) == 2) facts.add("castles your king to safety")
    if ((type == "KNIGHT" || type == "BISHOP") && move.from.name[1] == home) facts.add("develops your ${type.lowercase()}")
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
    return if (facts.isEmpty()) "It's a quiet move, and I can't point to one clear tactic."
    else "This move " + facts.joinToString(", ") + "."
}
