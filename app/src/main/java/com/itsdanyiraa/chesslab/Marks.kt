package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square

enum class Kind { MOVE, THREAT, PLAN }
data class Mark(val uci: String, val kind: Kind)

/** The chosen move, then only attacks that exist once it is played. */
fun marks(past: List<String>, move: String): List<Mark> {
    val after = boardOf(past + move)
    val to = Square.valueOf(move.substring(2, 4).uppercase())
    val me = after.getPiece(to).pieceSide
    val theirs = if (after.isKingAttacked) null else {
        val parts = after.fen.split(" ").toMutableList()
        parts[1] = if (parts[1] == "w") "b" else "w"; parts[3] = "-"
        Board().apply { loadFromFen(parts.joinToString(" ")) }
    }
    val attacked = Square.entries.filter {
        it.name != "NONE" && after.getPiece(it).name != "NONE" && after.getPiece(it).pieceSide != me &&
            after.squareAttackedBy(it, me) and to.bitboard != 0L &&
            (after.getPiece(it).pieceType.name == "KING" || (theirs != null && see(theirs, it) > 0))
    }.take(2).map { Mark(move.substring(2, 4) + it.name.lowercase(), Kind.THREAT) }
    val threats = (attacked + listOfNotNull(discoveredArrow(past + move)?.let { Mark(it, Kind.THREAT) })).distinct()
    val file = Square.entries.filter { it.name != "NONE" && it.name[0] == to.name[0] }
    val openRook = threats.isEmpty() && after.getPiece(to).pieceType.name == "ROOK" &&
        file.none { after.getPiece(it).name.endsWith("PAWN") }
    val end = "${move[2]}${if (me.name == "WHITE") 8 else 1}"
    val plan = if (openRook && end != move.substring(2, 4)) listOf(Mark(move.substring(2, 4) + end, Kind.PLAN)) else emptyList()
    return listOf(Mark(move.take(4), Kind.MOVE)) + threats + plan
}

private fun piece(board: Board, square: String) =
    board.getPiece(Square.valueOf(square.uppercase())).pieceType.name.lowercase()

/** Said before the move, built from the same marks that are drawn. */
fun preview(past: List<String>, move: String, drawn: List<Mark>): String {
    val before = boardOf(past)
    val after = boardOf(past + move)
    val n = past.size / 2
    val from = move.substring(0, 2)
    val to = move.substring(2, 4)
    val open = listOf("Watch this.", "Here's my idea.", "Follow me for a moment.", "Look at this square.", "I've got something in mind.")[n % 5]
    val words = StringBuilder("$open My ${piece(before, from)} goes from $from to $to.")
    drawn.filter { it.kind == Kind.THREAT }.forEach {
        val attacker = it.uci.substring(0, 2)
        val target = it.uci.substring(2, 4)
        words.append(" Then my ${piece(after, attacker)} on $attacker hits your ${piece(after, target)} on $target.")
    }
    if (drawn.any { it.kind == Kind.PLAN }) words.append(" The file is open. That dashed line is an idea for later, not a threat yet.")
    if (drawn.size == 1) why(past, move).firstOrNull { "out of danger" in it || "castles" in it || "new piece" in it }
        ?.let { words.append(" It " + it.replace("your ", "my ") + ".") }
    return words.toString()
}

/** Threats and plans are always worth showing; quiet ideas only now and then. */
fun worthShowing(past: List<String>, move: String, drawn: List<Mark>, sinceLast: Int): Boolean =
    drawn.size > 1 || (sinceLast >= 6 && why(past, move).any { "castles" in it || "out of danger" in it || "new piece" in it })
