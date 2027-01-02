package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/*
 * The tactical picture that has to be read before any positional criticism. Everything here is either
 * counted on the board or taken from an engine score and line already computed; nothing is guessed.
 */

private val every = Square.entries.filter { it.name != "NONE" }

fun pieceValue(type: String) = mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[type] ?: 0

/** Material of `side` minus the other side's, in pawns. */
fun lead(board: Board, side: Side) = every.sumOf {
    val p = board.getPiece(it)
    if (p.name == "NONE") 0 else pieceValue(p.pieceType.name) * if (p.pieceSide == side) 1 else -1
}

/** The same position with the other side to move; null when in check, where passing would be illegal. */
fun handOver(board: Board): Board? = if (board.isKingAttacked) null else {
    val parts = board.fen.split(" ").toMutableList()
    parts[1] = if (parts[1] == "w") "b" else "w"; parts[3] = "-"
    Board().apply { loadFromFen(parts.joinToString(" ")) }
}

/** The square on which the side to move could give mate at once, if there is one. */
fun mateInOne(board: Board): Square? = board.legalMoves().firstOrNull { move ->
    board.doMove(move)
    val mate = board.isMated
    board.undoMove()
    mate
}?.to

/** Check, a piece or more to be won, or mate on the move: pawn structure is not the story then. */
fun sharp(board: Board): Boolean = board.isKingAttacked || mateInOne(board) != null ||
    every.any {
        val p = board.getPiece(it)
        p.name != "NONE" && p.pieceSide != board.sideToMove && p.pieceType.name !in listOf("KING", "PAWN") && see(board, it) >= 2
    }

/**
 * Material balance gained or lost by the side that played the first move of `line`, measured at the last
 * point of the line where the piece that just arrived cannot be profitably taken. Null when the line never
 * settles, so that the middle of an exchange is never reported as a result.
 */
fun settledSwing(past: List<String>, line: List<String>, limit: Int = 8): Int? = runCatching {
    val board = boardOf(past)
    val mover = board.sideToMove
    val start = lead(board, mover)
    var settled: Int? = null
    for ((i, uci) in line.take(limit).withIndex()) {
        val move = board.legalMoves().firstOrNull { it.toString() == uci } ?: break
        board.doMove(move)
        // After an even number of moves both sides have had their say.
        if ((i % 2 == 1 || board.isMated) && (board.isMated || see(board, move.to) == 0)) settled = lead(board, mover) - start
    }
    settled
}.getOrNull()

private fun freedom(board: Board, side: Side): Int {
    val mine = if (board.sideToMove == side) board else handOver(board) ?: return 0
    return mine.legalMoves().size
}

private fun exposed(board: Board, side: Side): Boolean {
    val king = board.getKingSquare(side)
    val enemy = side.flip()
    val around = every.filter { it != king && kotlin.math.abs(it.ordinal % 8 - king.ordinal % 8) <= 1 &&
        kotlin.math.abs(it.ordinal / 8 - king.ordinal / 8) <= 1 }
    val shield = around.count { board.getPiece(it).name == "${side.name}_PAWN" }
    val pressed = around.count { board.squareAttackedBy(it, enemy) != 0L }
    val queen = every.any { board.getPiece(it).name == "${enemy.name}_QUEEN" }
    return queen && shield <= 1 && pressed >= 2
}

/** What `side` has on the board to set against a weakness, strongest first, at most two. */
fun compensation(board: Board, side: Side): List<String> = runCatching {
    val them = side.flip()
    val found = mutableListOf<String>()
    val ahead = lead(board, side)
    if (ahead >= 1) found.add("extra material")
    if (exposed(board, them)) found.add("an exposed enemy king to aim at")
    val threatened = if (board.sideToMove == them) handOver(board)?.let { hanging(it) } else null
    if (threatened != null && threatened.first != "pawn") found.add("the initiative, with the ${threatened.first} on ${threatened.second.name.lowercase()} to hit")
    val pawnFiles = every.filter { board.getPiece(it).name == "${side.name}_PAWN" }.map { it.ordinal % 8 }.toSet()
    every.firstOrNull { board.getPiece(it).name in listOf("${side.name}_ROOK", "${side.name}_QUEEN") && it.ordinal % 8 !in pawnFiles }
        ?.let { found.add("a file for the ${board.getPiece(it).pieceType.name.lowercase()} on ${it.name.lowercase()}") }
    fun bishops(s: Side) = every.count { board.getPiece(it).name == "${s.name}_BISHOP" }
    if (bishops(side) >= 2 && bishops(them) < 2) found.add("the pair of bishops")
    if (freedom(board, side) >= freedom(board, them) + 8) found.add("much more active pieces")
    found.take(2)
}.getOrDefault(emptyList())

private fun List<String>.spoken() = joinToString(" and ")

/**
 * A new pawn weakness, said only in its tactical setting. `score` is the engine's view after the move,
 * from the mover's side. Returns null while tactics decide the position, or when the weakness is beside
 * the point because one side is simply winning or losing.
 */
fun pawnNote(past: List<String>, uci: String, score: Int): String? {
    val fact = structure(past, uci) ?: return null
    val board = boardOf(past + uci)
    if (kotlin.math.abs(score) > 9000 || sharp(board)) return null
    val mover = board.sideToMove.flip()
    val side = if (fact.startsWith("White")) Side.WHITE else Side.BLACK
    val theirs = if (side == mover) score else -score
    val name = if (side == Side.WHITE) "White" else "Black"
    val gets = compensation(board, side)
    return when {
        // Winning or lost for other reasons: the pawns are not what matters.
        kotlin.math.abs(theirs) >= 300 -> null
        theirs >= 100 -> if (gets.isEmpty()) null
            else "$fact Here it is a fair price: $name has ${gets.spoken()}, and the engine prefers $name."
        theirs >= -60 -> fact + if (gets.isEmpty()) " The engine still calls the position about level, so it is something to watch rather than a fault."
            else " Against that, $name has ${gets.spoken()}, and the engine calls the position about level."
        else -> fact + if (gets.isEmpty()) "" else " $name has ${gets.spoken()} in return, but the engine does not think that is enough."
    }
}

/** True when the moved piece can be won for clearly more than it just took. */
fun offersMaterial(past: List<String>, uci: String): Boolean {
    val before = boardOf(past)
    val after = boardOf(past + uci)
    val move = before.legalMoves().first { it.toString() == uci }
    val taken = before.getPiece(move.to).let { if (it.name == "NONE") 0 else pieceValue(it.pieceType.name) }
    return !after.isMated && see(after, move.to) - taken >= 2
}

/**
 * Whether a sacrifice holds up. `after` is the engine score from the mover's side and `pv` the line that
 * follows the move. Null when the move gives nothing up, or the engine's verdict is not clear either way.
 */
fun sacrificeVerdict(past: List<String>, uci: String, after: Int, pv: List<String>): String? {
    if (!offersMaterial(past, uci)) return null
    val swing = settledSwing(past, listOf(uci) + pv)
    return when {
        after > 9000 -> "The sacrifice is sound: the engine sees a forced mate."
        after >= -30 && swing != null && swing >= 0 -> "The sacrifice is sound: in the engine's line the material comes back."
        after >= -30 -> {
            val board = boardOf(past + uci)
            val gets = compensation(board, board.sideToMove.flip())
            "The material is a real investment" + (if (gets.isEmpty()) "" else ", paid for with ${gets.spoken()}") +
                ", and the engine rates it as holding."
        }
        after <= -150 && swing != null && swing <= -2 -> "As a sacrifice it does not work: in the engine's line the material never comes back."
        else -> null
    }
}
