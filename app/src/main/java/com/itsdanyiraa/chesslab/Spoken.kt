package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

/**
 * Arrows for what a sentence actually names. `move` was just played from `past`; only squares written
 * in `words` get an arrow, and each arrow is a real attack or defence on the resulting board.
 */
fun spokenArrows(past: List<String>, move: String, words: String, plan: String? = null): List<Mark> {
    val board = boardOf(past + move)
    val moved = Square.valueOf(move.substring(2, 4).uppercase())
    val mover = board.getPiece(moved).pieceSide
    val named = Regex("(?<![A-Za-z0-9])[a-h][1-8](?![0-9])").findAll(words).map { Square.valueOf(it.value.uppercase()) }.distinct().toList()
    fun hits(from: Square, to: Square) = board.squareAttackedBy(to, board.getPiece(from).pieceSide) and from.bitboard != 0L
    val found = mutableListOf(Mark(move.take(4), Kind.MOVE))
    fun add(from: Square, to: Square, kind: Kind) {
        val uci = (from.name + to.name).lowercase()
        if (found.none { it.uci == uci }) found.add(Mark(uci, kind))
    }
    for (square in named) {
        val piece = board.getPiece(square)
        if (piece.name == "NONE") continue
        // A second named piece that reaches this one, as when a line has just been opened.
        val other = named.firstOrNull {
            it != square && board.getPiece(it).name != "NONE" && board.getPiece(it).pieceSide == mover && hits(it, square)
        }
        val foe = piece.pieceSide != mover
        when {
            other != null -> add(other, square, if (board.getPiece(other).pieceSide == piece.pieceSide) Kind.GUARD else Kind.THREAT)
            square != moved && hits(moved, square) -> add(moved, square, if (foe) Kind.THREAT else Kind.GUARD)
            // "can be won": show the piece that would do it.
            "can be won" in words || "You can win" in words -> Square.entries.firstOrNull {
                it.name != "NONE" && board.getPiece(it).name != "NONE" && board.getPiece(it).pieceSide != piece.pieceSide && hits(it, square)
            }?.let { add(it, square, Kind.THREAT) }
        }
    }
    if (plan != null) found.add(Mark(plan.take(4), Kind.PLAN))
    return found.take(4)
}
