package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/* King safety, conversion and endgame points, each checked on the board before it is said. */

private val every = Square.entries.filter { it.name != "NONE" }
private fun at(s: Square) = s.name.lowercase()

/** True when the side to move has been mated along its own first rank with its way out blocked. */
fun backRankMated(board: Board): Boolean {
    if (!board.isMated) return false
    val side = board.sideToMove
    val king = board.getKingSquare(side)
    val home = if (side == Side.WHITE) 0 else 7
    if (king.ordinal / 8 != home) return false
    val front = if (side == Side.WHITE) 1 else 6
    val blocked = (-1..1).map { king.ordinal % 8 + it }.filter { it in 0..7 }
        .map { board.getPiece(Square.squareAt(front * 8 + it)) }
        .all { it.name != "NONE" && it.pieceSide == side }
    val alongRank = every.any {
        val p = board.getPiece(it)
        p.name != "NONE" && p.pieceSide != side && p.pieceType.name in listOf("ROOK", "QUEEN") &&
            it.ordinal / 8 == home && board.squareAttackedBy(king, p.pieceSide) and it.bitboard != 0L
    }
    return blocked && alongRank
}

/** Squares in front of the king it could step to if it had to, for the side that made the last move. */
private fun airholes(board: Board, side: Side): Int {
    val king = board.getKingSquare(side)
    val front = king.ordinal / 8 + if (side == Side.WHITE) 1 else -1
    if (front !in 0..7) return 0
    return (-1..1).map { king.ordinal % 8 + it }.filter { it in 0..7 }.map { Square.squareAt(front * 8 + it) }
        .count { board.getPiece(it).name == "NONE" && board.squareAttackedBy(it, side.flip()) == 0L }
}

/** Does `uci` give the mover's boxed-in king a square to run to? */
fun makesLuft(past: List<String>, uci: String): Boolean = runCatching {
    val before = boardOf(past)
    val side = before.sideToMove
    val home = if (side == Side.WHITE) 0 else 7
    before.getKingSquare(side).ordinal / 8 == home && airholes(before, side) == 0 && airholes(boardOf(past + uci), side) > 0
}.getOrDefault(false)

/** The forced mate that follows `line`, as its moves in notation; null unless the engine line really ends in mate. */
fun mateLine(line: List<String>, pv: List<String>): Pair<List<String>, Board>? = runCatching {
    val board = boardOf(line)
    val used = mutableListOf<String>()
    for (uci in pv) {
        val move = board.legalMoves().firstOrNull { it.toString() == uci } ?: break
        board.doMove(move)
        used.add(uci)
        if (board.isMated) break
    }
    if (!board.isMated || used.isEmpty()) null
    else sanOf(line + used).takeLast(used.size) to board
}.getOrNull()

fun isEndgame(board: Board): Boolean {
    val pieces = every.map { board.getPiece(it) }.filter { it.name != "NONE" && it.pieceType.name !in listOf("PAWN", "KING") }
    return pieces.none { it.pieceType.name == "QUEEN" } && pieces.size <= 4 || pieces.size <= 2
}

/** The most advanced passed pawn of `side` and the moves it needs to promote, if it is three or fewer. */
fun runner(board: Board, side: Side): Pair<Square, Int>? = every.filter { board.getPiece(it).name == "${side.name}_PAWN" }
    .filter { pawn ->
        every.none {
            board.getPiece(it).name == "${side.flip().name}_PAWN" && kotlin.math.abs(it.ordinal % 8 - pawn.ordinal % 8) <= 1 &&
                (if (side == Side.WHITE) it.ordinal / 8 > pawn.ordinal / 8 else it.ordinal / 8 < pawn.ordinal / 8)
        }
    }
    .map { it to if (side == Side.WHITE) 7 - it.ordinal / 8 else it.ordinal / 8 }
    .filter { it.second <= 3 }.minByOrNull { it.second }

private fun centred(s: Square) = maxOf(kotlin.math.abs(2 * (s.ordinal % 8) - 7), kotlin.math.abs(2 * (s.ordinal / 8) - 7))

/** An even swap of pieces: the move captures something worth at least as much as the capturer. */
private fun trades(past: List<String>, uci: String): Boolean {
    val board = boardOf(past)
    val move = board.legalMoves().first { it.toString() == uci }
    val a = board.getPiece(move.from).pieceType.name
    val b = board.getPiece(move.to)
    return b.name != "NONE" && b.pieceType.name != "PAWN" && pieceValue(b.pieceType.name) == pieceValue(a)
}

/** Advice about turning a winning position into a win. Scores are from the mover's side. */
fun conversionNote(past: List<String>, uci: String, ply: Ply, bad: Boolean): String? = runCatching {
    val before = boardOf(past)
    val side = before.sideToMove
    if (ply.before < 300 || ply.before > 9000) return null
    if (!bad) return if (ply.after >= 300 && trades(past, uci) && lead(before, side) >= 2)
        "Trading pieces while ahead makes the win easier to convert." else null
    val best = ply.best.takeIf { it.isNotEmpty() && it != uci } ?: return null
    val bestSan = sanOf(past + best).last()
    val opening = if (ply.after >= 250) "The position is still winning, but it did not need to get harder."
        else "This position was winning, and most of that is now gone."
    val check = boardOf(past + uci).isKingAttacked
    val bestCheck = boardOf(past + best).isKingAttacked
    val path = when {
        offersMaterial(past, uci) -> " With this much in hand there is no need to give anything back."
        check && !bestCheck -> " The checks had stopped gaining; $bestSan was the moment to consolidate."
        trades(past, best) -> " Simplifying with $bestSan was the safe way."
        else -> ""
    }
    opening + path
}.getOrNull()

/** A passed pawn or an endgame king that the move should have taken into account. */
fun endgameNote(past: List<String>, uci: String, ply: Ply, bad: Boolean): String? = runCatching {
    val after = boardOf(past + uci)
    val mover = after.sideToMove.flip()
    fun squares(n: Int) = if (n == 1) "one square" else "$n squares"
    if (bad) {
        runner(after, mover.flip())?.takeIf { it.second <= 2 }?.let {
            return "The passed pawn on ${at(it.first)} is only ${squares(it.second)} from promoting."
        }
        val best = ply.best.takeIf { it.isNotEmpty() && it != uci } ?: return null
        val board = boardOf(past)
        val move = board.legalMoves().first { it.toString() == best }
        if (isEndgame(board) && board.getPiece(move.from).pieceType.name == "KING" && centred(move.to) < centred(move.from))
            return "In this endgame the king is a fighting piece: ${sanOf(past + best).last()} brings it towards the centre."
        return null
    }
    val to = Square.valueOf(uci.substring(2, 4).uppercase())
    val passed = runner(after, mover)
    if (after.getPiece(to).name.endsWith("PAWN") && passed?.first == to && see(after, to) == 0)
        "The pawn on ${at(to)} is passed and ${squares(passed.second)} from promoting."
    else null
}.getOrNull()

/** A mate threat the move creates, or one it was needed to stop. `score` is from the mover's side. */
fun threatNote(past: List<String>, uci: String, score: Int): String? = runCatching {
    val after = boardOf(past + uci)
    if (after.isMated || after.isKingAttacked) return null
    val wasThreatened = handOver(boardOf(past))?.let { mateInOne(it) }
    if (wasThreatened != null && mateInOne(after) == null)
        return "This is the defensive resource: it stops the mate threat on ${at(wasThreatened)}."
    if (score < 0) return null
    handOver(after)?.let { mateInOne(it) }?.let { "It also threatens mate on ${at(it)}." }
}.getOrNull()
