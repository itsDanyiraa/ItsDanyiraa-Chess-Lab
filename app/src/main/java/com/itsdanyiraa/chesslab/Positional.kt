package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/** One long-term feature read from the board, with the square that shows it. */
data class Feature(val key: String, val square: Square, val side: Side)

private fun pawns(board: Board, side: Side) = Square.entries.filter {
    it.name != "NONE" && board.getPiece(it).name.endsWith("PAWN") && board.getPiece(it).pieceSide == side
}
private fun file(s: Square) = s.ordinal % 8
private fun rank(s: Square, side: Side) = if (side == Side.WHITE) s.ordinal / 8 else 7 - s.ordinal / 8

fun features(board: Board): List<Feature> {
    val found = mutableListOf<Feature>()
    for (side in listOf(Side.WHITE, Side.BLACK)) {
        val own = pawns(board, side)
        val theirs = pawns(board, side.flip())
        own.forEach { pawn ->
            val neighbours = own.filter { kotlin.math.abs(file(it) - file(pawn)) == 1 }
            if (neighbours.isEmpty()) found.add(Feature("isolated", pawn, side))
            else if (neighbours.all { rank(it, side) > rank(pawn, side) }) {
                val ahead = pawn.ordinal + if (side == Side.WHITE) 8 else -8
                // Backward: no neighbour can support it and an enemy pawn covers the square ahead.
                if (ahead in 0..63 && theirs.any {
                        kotlin.math.abs(file(it) - file(pawn)) == 1 && rank(it, side) == rank(pawn, side) + 2 })
                    found.add(Feature("backward", pawn, side))
            }
        }
        Square.entries.filter { it.name != "NONE" && board.getPiece(it).pieceSide == side }.forEach { s ->
            val piece = board.getPiece(s).name
            // Outpost: an advanced knight a pawn defends and no enemy pawn can ever chase.
            if (piece.endsWith("KNIGHT") && rank(s, side) in 3..5 &&
                own.any { kotlin.math.abs(file(it) - file(s)) == 1 && rank(it, side) == rank(s, side) - 1 } &&
                theirs.none { kotlin.math.abs(file(it) - file(s)) == 1 && rank(it, side) > rank(s, side) })
                found.add(Feature("outpost", s, side))
            if (piece.endsWith("ROOK") && (own + theirs).none { file(it) == file(s) })
                found.add(Feature("open file", s, side))
            if ((piece.endsWith("KNIGHT") || piece.endsWith("BISHOP")) && rank(s, side) == 0 && board.moveCounter > 10)
                found.add(Feature("idle piece", s, side))
        }
    }
    return found
}

/** Her words for a feature, from her side of the board. */
fun describe(feature: Feature, mine: Side, turn: Int): String {
    val at = feature.square.name.lowercase()
    val hers = feature.side == mine
    val options = when (feature.key) {
        "isolated" -> if (hers) listOf("My pawn on $at has no neighbours, so pieces have to look after it.",
            "The $at pawn is isolated. I want activity to make up for it.") else listOf(
            "The pawn on $at is isolated. Block it first, then pile up on it.", "$at has no pawn support. That's a long-term target.")
        "backward" -> if (hers) listOf("My $at pawn is backward. I'd like to push it when it's safe.",
            "The $at pawn is lagging, and I must not let it be fixed there.") else listOf(
            "The $at pawn is backward. The square in front of it is useful to me.", "Pressure on $at could last a long time.")
        "outpost" -> if (hers) listOf("My knight on $at can't be chased by a pawn. It stays.",
            "$at is a real outpost, and my knight likes it there.") else listOf(
            "That knight on $at is well placed. I should trade it off.", "No pawn can move the knight from $at, so I need a piece for it.")
        "open file" -> if (hers) listOf("My rook on $at owns an open file.", "An open file for the rook on $at. I want to use its entry squares.")
            else listOf("The rook on $at has an open file. I should contest it.", "That file belongs to the rook on $at for now.")
        else -> if (hers) listOf("My piece on $at is doing the least. It needs a better square.",
            "I haven't used the piece on $at yet. Time to bring it in.") else listOf(
            "The piece on $at is still asleep. I want to act before it wakes.", "Their piece on $at isn't helping yet.")
    }
    return options[turn % options.size]
}

/** The most useful thing the last move changed, or null. */
fun planAfter(moves: List<String>): Feature? {
    if (moves.isEmpty()) return null
    val old = features(boardOf(moves.dropLast(1))).map { it.key to it.square }.toSet()
    val order = listOf("outpost", "backward", "isolated", "open file")
    return features(boardOf(moves)).filter { it.key in order && (it.key to it.square) !in old }
        .minByOrNull { order.indexOf(it.key) }
}
