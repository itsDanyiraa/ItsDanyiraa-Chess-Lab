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
    val endgame = Square.entries.none { it.name != "NONE" && board.getPiece(it).name.endsWith("QUEEN") }
    fun dark(s: Square) = (file(s) + s.ordinal / 8) % 2 == 0
    for (side in listOf(Side.WHITE, Side.BLACK)) {
        val own = pawns(board, side)
        val theirs = pawns(board, side.flip())
        // Passed: no enemy pawn ahead on this file or the ones beside it.
        own.filter { p -> rank(p, side) >= 3 && theirs.none { kotlin.math.abs(file(it) - file(p)) <= 1 && rank(it, side) > rank(p, side) } }
            .forEach { found.add(Feature("passed", it, side)) }
        val mine = Square.entries.filter { it.name != "NONE" && board.getPiece(it).name != "NONE" && board.getPiece(it).pieceSide == side }
        val bishops = mine.filter { board.getPiece(it).name.endsWith("BISHOP") }
        bishops.filter { b -> own.count { dark(it) == dark(b) } >= 5 }.forEach { found.add(Feature("shut bishop", it, side)) }
        val king = mine.firstOrNull { board.getPiece(it).name.endsWith("KING") } ?: continue
        if (endgame && rank(king, side) >= 2) found.add(Feature("active king", king, side))
        // One bishop gone, the other side keeping that colour: those squares are harder to hold.
        val enemy = Square.entries.filter { it.name != "NONE" && board.getPiece(it).name == "${side.flip().name}_BISHOP" }
        if (bishops.size == 1 && enemy.size >= 1 && enemy.any { dark(it) != dark(bishops[0]) })
            found.add(Feature("weak colour", enemy.first { dark(it) != dark(bishops[0]) }, side))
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
        "passed" -> if (hers) listOf("My pawn on $at is passed. No pawn can stop it now, so I'll support its march.",
            "A passed pawn on $at. The plan is to escort it forward.", "$at holds my passed pawn, and every step ties down a defender.")
            else listOf("The pawn on $at is passed. I need to block it early.", "A passed pawn on $at. I can't let that one run.",
            "I'll have to keep an eye on the passed pawn at $at.")
        "shut bishop" -> if (hers) listOf("My bishop on $at is hemmed in by my own pawns. I want a pawn break or a better diagonal.",
            "That bishop on $at needs air. Its colour is full of my pawns.", "I should trade or free the bishop on $at.")
            else listOf("The bishop on $at is shut in behind its own pawns.", "That bishop on $at has little to do. I'd like to keep it that way.",
            "Too many pawns share a colour with the bishop on $at.")
        "weak colour" -> if (hers) listOf("I'm short of a bishop for the squares the one on $at uses, so I'll cover them with pawns and knights.",
            "The bishop on $at has no rival of its colour. I have to be careful there.", "Those squares of the bishop on $at are my soft spot now.")
            else listOf("No bishop can answer mine on $at. Those squares are where I'll work.", "My bishop on $at has its colour to itself. That is a long-term edge.",
            "I'll build on the squares my bishop on $at controls.")
        "active king" -> if (hers) listOf("Queens are off, so my king on $at joins in.", "In an endgame my king works too. $at is a good start.",
            "My king steps up to $at, where it can help.")
            else listOf("The enemy king on $at is getting active. Mine must match it.", "That king on $at is joining the endgame.",
            "I need to keep that king on $at away from my pawns.")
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
    // A pawn or king that keeps moving is still the same feature, so it is announced once.
    fun id(f: Feature) = f.key to if (f.key in listOf("passed", "active king", "shut bishop")) f.side.name else f.square.name
    val old = features(boardOf(moves.dropLast(1))).map { id(it) }.toSet()
    val order = listOf("outpost", "passed", "weak colour", "backward", "isolated", "shut bishop", "active king", "open file")
    return features(boardOf(moves)).filter { it.key in order && id(it) !in old }
        .minByOrNull { order.indexOf(it.key) }
}
