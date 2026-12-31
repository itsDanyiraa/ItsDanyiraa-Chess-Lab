package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList

/** Replays UCI moves from the start so repetition history is preserved. */
/** A list may open with "fen:..." to start from a set position. */
fun boardOf(moves: List<String>): Board = Board().also { b ->
    val custom = moves.firstOrNull()?.startsWith("fen:") == true
    if (custom) b.loadFromFen(moves.first().removePrefix("fen:"))
    moves.drop(if (custom) 1 else 0).forEach { uci -> b.doMove(b.legalMoves().first { it.toString() == uci }) }
}

fun sanOf(moves: List<String>): List<String> {
    val custom = moves.firstOrNull()?.startsWith("fen:") == true
    val board = boardOf(if (custom) moves.take(1) else emptyList())
    val list = if (custom) MoveList(moves.first().removePrefix("fen:")) else MoveList()
    moves.drop(if (custom) 1 else 0).forEach { uci ->
        val move: Move = board.legalMoves().first { it.toString() == uci }
        list.add(move)
        board.doMove(move)
    }
    return list.toSanArray().toList()
}

fun statusOf(b: Board): String = when {
    b.isMated() -> "Checkmate: " + (if (b.sideToMove.name == "WHITE") "Black" else "White") + " wins"
    b.isStaleMate() -> "Draw by stalemate"
    b.isInsufficientMaterial() -> "Draw: insufficient material"
    b.isRepetition() -> "Draw by repetition"
    b.halfMoveCounter >= 100 -> "Draw by fifty-move rule"
    else -> (if (b.sideToMove.name == "WHITE") "White" else "Black") +
        " to move" + if (b.isKingAttacked()) " (check)" else ""
}

fun isOver(b: Board) = b.isMated() || b.isDraw()

fun checkedKing(b: Board) = if (b.isKingAttacked()) b.getKingSquare(b.sideToMove) else null

/** Call before the move is made. A pawn changing file onto an empty square is en passant. */
fun isCapture(b: Board, m: Move) = b.getPiece(m.to).name != "NONE" ||
    (b.getPiece(m.from).name.endsWith("PAWN") && m.from.name[0] != m.to.name[0])

/** The UCI position command for a move list. */
fun position(moves: List<String>): String {
    val custom = moves.firstOrNull()?.startsWith("fen:") == true
    val rest = moves.drop(if (custom) 1 else 0)
    return "position " + (if (custom) "fen " + moves.first().removePrefix("fen:") else "startpos") +
        if (rest.isEmpty()) "" else " moves " + rest.joinToString(" ")
}
