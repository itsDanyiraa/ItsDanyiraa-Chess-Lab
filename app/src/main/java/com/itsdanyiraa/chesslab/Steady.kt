package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

private fun placement(moves: List<String>) = boardOf(moves).fen.split(" ").take(4).joinToString(" ")

/** A quiet move that puts a piece back where it came from, or brings back a position already played. */
fun retreads(moves: List<String>, uci: String): Boolean {
    val board = boardOf(moves)
    val move = board.legalMoves().firstOrNull { it.toString() == uci } ?: return false
    if (isCapture(board, move) || board.getPiece(move.from).name.endsWith("PAWN")) return false
    val undo = uci.substring(2, 4) + uci.substring(0, 2)
    // The same side's last three moves are two, four and six plies back.
    if (listOf(2, 4, 6).any { moves.getOrNull(moves.size - it)?.startsWith(undo) == true }) return true
    return repeats(moves, uci)
}

private fun repeats(moves: List<String>, uci: String): Boolean {
    val after = placement(moves + uci)
    return moves.indices.reversed().take(12).any { placement(moves.take(it)) == after }
}

/**
 * Replaces a move that only goes back and forth, and only when the engine rates another one at least as
 * well. Perpetual checks, repetitions that save a worse position and forced returns are all kept.
 * `lines` are the full-strength candidates; `score` rates a move that is not among them.
 */
fun steadied(moves: List<String>, chosen: String, lines: List<Line>, score: (String) -> Int): String {
    if (!retreads(moves, chosen) || isOver(boardOf(moves + chosen))) return chosen
    val value = lines.firstOrNull { it.move == chosen }?.score ?: score(chosen)
    // A mate, or a repetition that may save a worse game.
    if (value > 9000 || value <= -50 && repeats(moves, chosen)) return chosen
    if (boardOf(moves + chosen).isKingAttacked && value < 50) return chosen
    // The nearest in value among those no worse, so this does not turn a weaker setting into a stronger one.
    return lines.filter { it.move != chosen && it.score >= value - 10 && !retreads(moves, it.move) }
        .minByOrNull { it.score }?.move ?: chosen
}
