package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

private val every = Square.entries.filter { it.name != "NONE" }
private fun at(s: Square) = s.name.lowercase()
private fun kind(b: Board, s: Square) = b.getPiece(s).pieceType.name.lowercase()
private fun weight(b: Board, s: Square) = mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[b.getPiece(s).pieceType.name] ?: 100

/** Every piece of `side` that could legally capture on `target`, so a pinned piece is not counted. */
fun capturers(board: Board, target: Square, side: Side): List<Square> {
    val parts = board.fen.split(" ").toMutableList()
    parts[1] = if (side == Side.WHITE) "w" else "b"
    parts[3] = "-"
    val copy = Board().apply { loadFromFen(parts.joinToString(" ")) }
    val there = copy.getPiece(target)
    // To ask who would recapture, stand an enemy piece on the square.
    if (there == Piece.NONE || there.pieceSide == side) {
        if (there != Piece.NONE) copy.unsetPiece(there, target)
        copy.setPiece(Piece.make(side.flip(), PieceType.PAWN), target)
    }
    return copy.legalMoves().filter { it.to == target }.map { it.from }.distinct().sortedBy { weight(board, it) }
}

/** Rooks, bishops and queens lined up behind a supporter, ready to join once it has captured. */
fun behind(board: Board, target: Square, front: List<Square>): List<Square> = front.mapNotNull { first ->
    val df = first.ordinal % 8 - target.ordinal % 8
    val dr = first.ordinal / 8 - target.ordinal / 8
    if (df != 0 && dr != 0 && kotlin.math.abs(df) != kotlin.math.abs(dr)) return@mapNotNull null
    val next = generateSequence(1) { it + 1 }
        .map { first.ordinal % 8 + Integer.signum(df) * it to first.ordinal / 8 + Integer.signum(dr) * it }
        .takeWhile { it.first in 0..7 && it.second in 0..7 }
        .map { Square.squareAt(it.second * 8 + it.first) }
        .firstOrNull { board.getPiece(it) != Piece.NONE } ?: return@mapNotNull null
    val type = board.getPiece(next).pieceType
    val fits = type == PieceType.QUEEN || type == (if (df == 0 || dr == 0) PieceType.ROOK else PieceType.BISHOP)
    next.takeIf { fits && board.getPiece(next).pieceSide == board.getPiece(first).pieceSide && next !in front }
}.distinct()

private fun listed(board: Board, squares: List<Square>) = squares.map { "${kind(board, it)} on ${at(it)}" }.let {
    if (it.size < 2) it.joinToString() else it.dropLast(1).joinToString(", ") + " and " + it.last()
}

data class Team(val text: String, val marks: List<Mark>)

/**
 * How several pieces work together after `move`: who protects the piece that moved, who can attack it,
 * and which enemy piece more than one of hers now bears on. Null when there is nothing worth showing.
 * She speaks as "my". For game review, pass `owner` and `other` to name both sides instead.
 */
fun teamwork(past: List<String>, move: String, turn: Int, other: String = "Stockfish", owner: String? = null): Team? {
    val board = boardOf(past + move)
    if (isOver(board)) return null
    val to = Square.valueOf(move.substring(2, 4).uppercase())
    val piece = board.getPiece(to)
    val me = piece.pieceSide
    val them = me.flip()
    val name = kind(board, to)
    val my = if (owner == null) "my" else "$owner's"
    val cap = if (owner == null) "My" else "$owner's"
    val words = mutableListOf<String>()
    val marks = mutableListOf<Mark>()
    fun draw(from: Square, target: Square, drawn: Kind) {
        val uci = at(from) + at(target)
        if (marks.none { it.uci == uci }) marks.add(Mark(uci, drawn))
    }

    val king = piece.pieceType == PieceType.KING
    val friends = if (king) emptyList() else capturers(board, to, me)
    val foes = if (king) emptyList() else capturers(board, to, them)
    val rank = if (me == Side.WHITE) to.ordinal / 8 else 7 - to.ordinal / 8
    if (friends.size >= 2 && (foes.isNotEmpty() || rank >= 3)) {
        val shown = friends.take(3)
        val team = listed(board, shown)
        words.add(if (owner != null) "$cap $name on ${at(to)} is supported by the $team." else listOf("My $name on ${at(to)} is supported by my $team.",
            "I have real backing for ${at(to)}: my $team.",
            "This $name is not alone. My $team all cover it.".takeIf { shown.size > 2 } ?: "This $name is not alone: my $team cover it.")[turn % 3])
        shown.forEach { draw(it, to, Kind.GUARD) }
        val rear = behind(board, to, friends).take(1)
        if (rear.isNotEmpty()) {
            words.add("Behind them, $my ${listed(board, rear)} is lined up too.")
            rear.forEach { draw(it, to, Kind.GUARD) }
        }
        if (foes.isNotEmpty()) {
            val safe = see(board, to) == 0
            foes.take(2).forEach { draw(it, to, if (safe) Kind.PLAN else Kind.THREAT) }
            val them2 = listed(board, foes.take(2))
            words.add(if (safe) listOf("$other can hit it with the $them2, but starting an exchange there wins nothing.",
                "$other has the $them2 aimed at it. Taking would gain nothing.",
                "The $them2 can reach it, yet capturing there does not pay for $other.")[(turn / 2) % 3]
                else listOf("$other can hit it with the $them2, and it can still be won.",
                    "Careful though: the $them2 can still win material there.")[turn % 2])
        }
        val pawnGuard = friends.any { board.getPiece(it).pieceType == PieceType.PAWN }
        val chaser = every.any {
            board.getPiece(it) == Piece.make(them, PieceType.PAWN) && kotlin.math.abs(it.ordinal % 8 - to.ordinal % 8) == 1 &&
                (if (me == Side.WHITE) it.ordinal / 8 > to.ordinal / 8 else it.ordinal / 8 < to.ordinal / 8)
        }
        if (piece.pieceType in listOf(PieceType.KNIGHT, PieceType.BISHOP) && rank in 3..5 && pawnGuard && !chaser)
            words.add("No pawn can drive it away, so ${at(to)} is a strong square for ${owner ?: "me"}.")
    }

    // One enemy piece that the moved piece and at least one other of hers both attack.
    val shared = every.filter {
        val p = board.getPiece(it)
        p != Piece.NONE && p.pieceSide == them && p.pieceType != PieceType.KING &&
            board.squareAttackedBy(it, me) and to.bitboard != 0L
    }.map { it to capturers(board, it, me) }.filter { it.second.size >= 2 && to in it.second }
        .maxByOrNull { weight(board, it.first) }
    if (shared != null) {
        val (target, team) = shared
        val shown = (listOf(to) + team.filter { it != to }).take(3)
        val defenders = capturers(board, target, them).size
        words.add("$cap ${listed(board, shown)} all bear on the ${kind(board, target)} on ${at(target)}".let {
            if (shown.size == 2) it.replace(" all bear on", " both bear on") else it
        } + ", which has ${if (defenders == 0) "no defender" else if (defenders == 1) "one defender" else "$defenders defenders"}.")
        shown.forEach { draw(it, target, Kind.THREAT) }
    }
    return if (words.isEmpty()) null else Team(words.joinToString(" "), marks.take(6))
}

/** What may follow, taken from the engine's line and worded as a possibility. */
fun nextIdea(next: List<String>, pv: List<String>, turn: Int): Team? {
    if (pv.size < 2) return null
    val answer = runCatching { sanOf(next + pv.take(2)) }.getOrNull() ?: return null
    val (reply, mine) = answer.takeLast(2)
    val text = listOf("If Stockfish answers $reply, I'm thinking of $mine.",
        "I expect something like $reply, and then $mine is my idea.",
        "Watch for $reply. I have $mine ready, though nothing is forced.")[turn % 3]
    return Team(text, listOf(Mark(pv[0].take(4), Kind.EXPECTED), Mark(pv[1].take(4), Kind.PLAN)))
}

/** The move first, then the extra arrows, without repeats and few enough to read. */
fun joined(first: List<Mark>, more: List<Mark>, limit: Int = 7): List<Mark> = (first + more).distinctBy { it.uci }.take(limit)
