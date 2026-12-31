package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

/** The pieces that travel for the last move: one, or two when castling. */
fun movers(moves: List<String>): List<Pair<Square, Square>> {
    val uci = moves.lastOrNull()?.takeUnless { it.startsWith("fen:") } ?: return emptyList()
    val from = Square.valueOf(uci.substring(0, 2).uppercase())
    val to = Square.valueOf(uci.substring(2, 4).uppercase())
    val files = to.ordinal % 8 - from.ordinal % 8
    if (!boardOf(moves).getPiece(to).name.endsWith("KING") || kotlin.math.abs(files) != 2) return listOf(from to to)
    val start = from.ordinal / 8 * 8
    return listOf(from to to, Square.squareAt(start + if (files > 0) 7 else 0) to
        Square.squareAt(start + if (files > 0) 5 else 3))
}
