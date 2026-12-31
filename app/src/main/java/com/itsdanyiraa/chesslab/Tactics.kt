package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

private fun value(p: Piece) = if (p.name == "NONE") 0 else
    mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[p.pieceType.name] ?: 100
private fun name(p: Piece) = p.pieceType.name.lowercase()

/** The first two pieces along every line a queen, rook or bishop on `from` looks down. */
fun rays(board: Board, from: Square): List<List<Square>> {
    val type = board.getPiece(from).pieceType?.name
    val straight = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    val diagonal = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
    val directions = when (type) { "ROOK" -> straight; "BISHOP" -> diagonal; "QUEEN" -> straight + diagonal; else -> emptyList() }
    return directions.map { (df, dr) ->
        var file = from.ordinal % 8 + df
        var rank = from.ordinal / 8 + dr
        val found = mutableListOf<Square>()
        while (file in 0..7 && rank in 0..7 && found.size < 2) {
            val square = Square.squareAt(rank * 8 + file)
            if (board.getPiece(square).name != "NONE") found.add(square)
            file += df; rank += dr
        }
        found
    }
}

private fun sliderHits(board: Board, side: Side) = Square.entries
    .filter { it.name != "NONE" && board.getPiece(it).name != "NONE" && board.getPiece(it).pieceSide == side }
    .flatMap { from -> rays(board, from).mapNotNull { ray -> ray.firstOrNull()?.let { from to it } } }.toSet()

/** Forks, pins, skewers and discovered attacks created by the last move. */
fun motifs(moves: List<String>): List<Pair<String, String>> {
    val before = boardOf(moves.dropLast(1))
    val board = boardOf(moves)
    val to = Square.valueOf(moves.last().substring(2, 4).uppercase())
    val piece = board.getPiece(to)
    val mine = piece.pieceSide
    val found = mutableListOf<Pair<String, String>>()
    fun enemy(s: Square) = board.getPiece(s).name != "NONE" && board.getPiece(s).pieceSide != mine
    val targets = Square.entries.filter {
        it.name != "NONE" && enemy(it) && board.squareAttackedBy(it, mine) and to.bitboard != 0L &&
            (value(board.getPiece(it)) > value(piece) || board.squareAttackedBy(it, board.getPiece(it).pieceSide) == 0L)
    }
    if (targets.size >= 2 && see(board, to) == 0)
        found.add("fork" to "forks the " + targets.joinToString(" and the ") { name(board.getPiece(it)) })
    rays(board, to).filter { it.size == 2 && enemy(it[0]) && enemy(it[1]) }.forEach { (near, far) ->
        val a = board.getPiece(near)
        val b = board.getPiece(far)
        if (value(b) > value(a) && value(b) > value(piece)) found.add("pin" to "pins the ${name(a)} to the ${name(b)}")
        else if (value(a) > value(b) && value(a) > value(piece) && value(b) >= 3)
            found.add("skewer" to "skewers the ${name(a)}, with the ${name(b)} behind it")
    }
    val old = sliderHits(before, mine)
    sliderHits(board, mine).filter { (from, target) ->
        from != to && (from to target) !in old && enemy(target) && value(board.getPiece(target)) > value(board.getPiece(from))
    }.forEach { (from, target) ->
        found.add("discovered" to "uncovers an attack by the ${name(board.getPiece(from))} on the ${name(board.getPiece(target))} (${from.name.lowercase()} to ${target.name.lowercase()})")
    }
    return found
}

/** Positional notes that can be read directly from the board. */
fun positional(moves: List<String>): List<String> {
    val before = boardOf(moves.dropLast(1))
    val from = Square.valueOf(moves.last().substring(0, 2).uppercase())
    val to = Square.valueOf(moves.last().substring(2, 4).uppercase())
    val piece = before.getPiece(from)
    val type = piece.pieceType.name
    val pieces = Square.entries.filter { it.name != "NONE" }.map { before.getPiece(it) }.filter { it.name != "NONE" }
    val endgame = pieces.none { it.pieceType.name == "QUEEN" } && pieces.count { it.pieceType.name != "PAWN" } <= 6
    val notes = mutableListOf<String>()
    if (type == "QUEEN" && moves.size <= 10) notes.add("The queen is out early, so it may be chased while the opponent develops.")
    if (type == "KING" && !endgame && kotlin.math.abs(from.ordinal - to.ordinal) != 2 && from.name in listOf("E1", "E8"))
        notes.add("Moving the king gives up castling.")
    if (type == "KING" && endgame) notes.add("In the endgame an active king is a strong piece.")
    val pawnsOnFile = Square.entries.filter { it.name != "NONE" && it.name[0] == to.name[0] }
        .count { before.getPiece(it).name.endsWith("PAWN") }
    if (type == "ROOK" && pawnsOnFile == 0) notes.add("Rooks are powerful on open files like this one.")
    return notes
}

private val book = listOf(
    "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7", "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3",
    "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4", "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6", "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6",
    "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4", "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6", "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4",
    "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7", "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6", "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6",
    "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4", "c2c4 e7e5 b1c3 g8f6", "g1f3 d7d5 g2g3 g8f6 f1g2")

fun inBook(moves: List<String>) = book.any { (it + " ").startsWith(moves.joinToString(" ") + " ") }

/** `lines` are the engine's top lines before the move; `after` is from the mover's side. */
fun rate(moves: List<String>, lines: List<Line>, after: Int): String {
    val best = lines.first()
    val base = classify(best.move == moves.last(), best.score, after)
    if (inBook(moves) && base !in listOf("Mistake", "Blunder")) return "Book"
    if (base != "Best" && base != "Excellent") return base
    val before = boardOf(moves.dropLast(1))
    val board = boardOf(moves)
    val to = Square.valueOf(moves.last().substring(2, 4).uppercase())
    val given = see(board, to) - value(before.getPiece(to))
    val other = lines.getOrNull(1)?.score
    if (given >= 2 && after >= 0 && best.score < 500 && (other == null || other < 300)) return "Brilliant"
    val recapture = moves.size > 1 && moves[moves.size - 2].substring(2, 4) == moves.last().substring(2, 4)
    if (base == "Best" && other != null && best.score - other >= 150 && after > -150 && !recapture) return "Great"
    return base
}

/** The revealed attack made by the last move, as an arrow such as "b2h8". */
fun discoveredArrow(moves: List<String>): String? = if (moves.isEmpty()) null else
    motifs(moves).firstOrNull { it.first == "discovered" }?.second
        ?.let { Regex("\\(([a-h][1-8]) to ([a-h][1-8])\\)").find(it) }?.let { it.groupValues[1] + it.groupValues[2] }
