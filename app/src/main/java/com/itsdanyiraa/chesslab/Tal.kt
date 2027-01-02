package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/** How sharp a legal move is, from what the board shows. `habits` are the opponent's remembered ones. */
fun sharpness(past: List<String>, move: String, habits: Set<String> = emptySet()): Int {
    val before = boardOf(past)
    val after = boardOf(past + move)
    val me: Side = before.sideToMove
    val them = me.flip()
    val squares = Square.entries.filter { it.name != "NONE" }
    fun pressure(b: Board): Int {
        val king = squares.first { b.getPiece(it).name == "${them.name}_KING" }
        return squares.filter { kotlin.math.abs(it.ordinal % 8 - king.ordinal % 8) <= 1 && kotlin.math.abs(it.ordinal / 8 - king.ordinal / 8) <= 1 }
            .sumOf { java.lang.Long.bitCount(b.squareAttackedBy(it, me)) }
    }
    val to = Square.valueOf(move.substring(2, 4).uppercase())
    val threats = marks(past, move).count { it.kind == Kind.THREAT }
    var score = (pressure(after) - pressure(before)).coerceIn(-3, 4) * 2 + threats * 3
    if (after.isKingAttacked) score += 2
    // Material left on offer. Only moves the engine already rates as sound get this far.
    if (see(after, to) > 0) score += 4
    // Keep queens on: fewer trades, harder decisions.
    if (before.getPiece(to).name.endsWith("QUEEN")) score -= 4
    if ("early queen" in habits && squares.any { after.getPiece(it).name == "${them.name}_QUEEN" && after.squareAttackedBy(it, me) != 0L }) score += 2
    // Against someone who often leaves things loose, extra threats pay off.
    if (habits.any { "hanging" in it || "loose" in it }) score += threats
    return score
}

/**
 * Tina's style: the sharpest of the moves the engine rates about equal to `base`. When she is worse she
 * defends, and when clearly winning she keeps it simple, so in both cases the engine's choice stands.
 */
fun talPick(lines: List<Line>, past: List<String>, base: String, habits: Set<String> = emptySet(), margin: Int = 25): String {
    val anchor = lines.firstOrNull { it.move == base } ?: return base
    if (anchor.score < -60 || anchor.score > 250) return base
    fun key(m: List<String>) = boardOf(m).fen.split(" ").take(4)
    val seen = past.indices.map { key(past.take(it)) }.toSet()
    val options = lines.filter { anchor.score - it.score <= margin && (it.move == base || key(past + it.move) !in seen) }
    return options.maxByOrNull { sharpness(past, it.move, habits) * 2 + if (it.move == base) 1 else 0 }?.move ?: base
}
