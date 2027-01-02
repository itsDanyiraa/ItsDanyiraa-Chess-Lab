package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

/** One thing to show: the position it belongs to and the arrows ("e2e4") or circles ("e4") on it. */
data class Step(val title: String, val san: String, val moves: List<String>, val marks: List<String>, val colour: Long,
    val follow: List<String> = emptyList(), val note: String = "")

private fun at(s: Square) = s.name.lowercase()

/** Lines from the last moved piece to what it now attacks, including the far piece of a pin or skewer. */
private fun targets(moves: List<String>): List<String> {
    val tactic = motifs(moves).map { it.first }
    if (tactic.isEmpty()) return emptyList()
    val board = boardOf(moves)
    val from = Square.valueOf(moves.last().substring(2, 4).uppercase())
    val mine = board.getPiece(from).pieceSide
    val hit = Square.entries.filter { it.name != "NONE" && board.getPiece(it).name != "NONE" &&
        board.getPiece(it).pieceSide != mine && board.squareAttackedBy(it, mine) and from.bitboard != 0L &&
        !board.getPiece(it).name.endsWith("PAWN") || it.name != "NONE" && board.getPiece(it).name.endsWith("PAWN") &&
        board.getPiece(it).pieceSide != mine && board.squareAttackedBy(it, mine) and from.bitboard != 0L &&
        board.squareAttackedBy(it, board.getPiece(it).pieceSide) == 0L }
    val behind = if ("pin" in tactic || "skewer" in tactic) rays(board, from).filter { it.size == 2 &&
        board.getPiece(it[0]).pieceSide != mine && board.getPiece(it[1]).pieceSide != mine }.map { it[1] } else emptyList()
    return (hit + behind).distinct().map { at(from) + at(it) }
}

fun steps(line: List<String>, label: String, best: String, reply: String): List<Step> {
    if (line.isEmpty()) return emptyList()
    val board = boardOf(line)
    val found = mutableListOf<Step>()
    fun legal(moves: List<String>, uci: String) = boardOf(moves).legalMoves().any { it.toString() == uci }
    if (label !in badLabels) {
        val marks = targets(line)
        if (marks.isNotEmpty()) found.add(Step("Show the idea", sanOf(line).last(), line, marks, 0xD026A69A))
        // Every piece backing the move or joining its attack, not just the first one found.
        val white = boardOf(line).sideToMove.name == "BLACK"
        teamwork(line.dropLast(1), line.last(), line.size / 2, if (white) "Black" else "White", if (white) "White" else "Black")?.let { team ->
            found.add(Step("Team play", sanOf(line).last(), line, team.marks.map { it.uci }, 0xD05B8CE8, note = team.text))
        }
        planAfter(line)?.takeUnless { it.key in listOf("isolated", "backward") && sharp(board) }?.let {
            val mover = boardOf(line).sideToMove.flip()
            found.add(Step("Plan: ${it.key}", it.square.name.lowercase(), line, listOf(it.square.name.lowercase()),
                0xD0FFD54F, note = describe(it, mover, line.size / 2)))
        }
        return found
    }
    hanging(board)?.let { (name, square) ->
        val attacker = board.legalMoves().firstOrNull { it.to == square }
        if (attacker != null) found.add(Step("Loose $name", at(square), line,
            listOf(at(square), at(attacker.from) + at(square)), 0xD0FF8A3D))
    }
    if (reply.isNotEmpty() && legal(line, reply)) {
        val san = sanOf(line + reply).last()
        val then = (targets(line + reply) + listOfNotNull(discoveredArrow(line + reply))).distinct()
        found.add(Step("Threat: $san", san, line, listOf(reply.take(4)) + then, 0xD0E53935, then))
    }
    val past = line.dropLast(1)
    if (best.isNotEmpty() && best != line.last() && legal(past, best)) {
        val san = sanOf(past + best).last()
        val then = (targets(past + best) + listOfNotNull(discoveredArrow(past + best))).distinct()
        found.add(Step("Better: $san", san, past, listOf(best.take(4)) + then, 0xD09B4DFF, then))
    }
    return found
}
