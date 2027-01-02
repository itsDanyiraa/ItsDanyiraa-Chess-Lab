package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

/** What Tina sees in the engine's own move. It explains a move already chosen and never picks one. */
data class Tactic(val kind: String, val text: String, val marks: List<Mark>)

private val board64 = Square.entries.filter { it.name != "NONE" }
private fun at(s: Square) = s.name.lowercase()
private fun kind(b: Board, s: Square) = b.getPiece(s).pieceType.name.lowercase()
private fun points(p: Piece) = if (p == Piece.NONE) 0 else
    mapOf(PieceType.PAWN to 1, PieceType.KNIGHT to 3, PieceType.BISHOP to 3, PieceType.ROOK to 5, PieceType.QUEEN to 9)[p.pieceType] ?: 0
private fun material(b: Board, side: Side) = board64.sumOf {
    val p = b.getPiece(it)
    if (p == Piece.NONE) 0 else if (p.pieceSide == side) points(p) else -points(p)
}
private fun legal(b: Board, uci: String): Move? = b.legalMoves().firstOrNull { it.toString() == uci }
private fun reaches(b: Board, from: Square, to: Square) = b.getPiece(from) != Piece.NONE &&
    b.squareAttackedBy(to, b.getPiece(from).pieceSide) and from.bitboard != 0L

/** The same position with the other side to move, or null if that would be illegal. */
private fun passed(b: Board): Board? = if (b.isKingAttacked) null else {
    val parts = b.fen.split(" ").toMutableList()
    parts[1] = if (parts[1] == "w") "b" else "w"; parts[3] = "-"
    Board().apply { loadFromFen(parts.joinToString(" ")) }
}

private fun freeSquares(b: Board, king: Square, attacker: Side) = board64.count {
    it != king && kotlin.math.abs(it.ordinal % 8 - king.ordinal % 8) <= 1 && kotlin.math.abs(it.ordinal / 8 - king.ordinal / 8) <= 1 &&
        (b.getPiece(it) == Piece.NONE || b.getPiece(it).pieceSide == attacker) && b.squareAttackedBy(it, attacker) == 0L
}

private fun between(a: Square, b: Square): List<Square> {
    val df = b.ordinal % 8 - a.ordinal % 8
    val dr = b.ordinal / 8 - a.ordinal / 8
    if (df != 0 && dr != 0 && kotlin.math.abs(df) != kotlin.math.abs(dr)) return emptyList()
    return (1 until maxOf(kotlin.math.abs(df), kotlin.math.abs(dr))).map {
        Square.squareAt((a.ordinal / 8 + Integer.signum(dr) * it) * 8 + a.ordinal % 8 + Integer.signum(df) * it)
    }
}

/** The most material the line is up at a point where the opponent cannot simply take back. */
private fun lineGain(past: List<String>, pv: List<String>, side: Side): Int {
    val b = boardOf(past)
    val start = material(b, side)
    var gain = 0
    for ((i, uci) in pv.take(7).withIndex()) {
        val move = legal(b, uci) ?: break
        b.doMove(move)
        // Count after their answer, or after a later move of ours that they cannot profitably answer.
        if (i % 2 == 1 || i > 0 && see(b, move.to) == 0) gain = material(b, side) - start
    }
    return gain
}

private fun say(turn: Int, vararg lines: String) = lines[(turn % lines.size + lines.size) % lines.size]

/**
 * `line` is the full-strength search result for this position: the move, its score for the mover and the
 * expected continuation. Returns null unless something on the board, backed by that line, is worth telling.
 */
fun tactic(past: List<String>, line: Line, turn: Int): Tactic? {
    val before = boardOf(past)
    val move = legal(before, line.move) ?: return null
    val after = boardOf(past + line.move)
    val me = before.sideToMove
    val them = me.flip()
    val to = move.to
    val pv = line.pv.takeIf { it.firstOrNull() == line.move } ?: listOf(line.move)
    val score = line.score
    // A custom starting position is an entry in the list but not a move.
    val played = past.count { !it.startsWith("fen:") }
    val names = runCatching { sanOf(past + pv.take(7)).drop(played) }.getOrDefault(sanOf(past + line.move).takeLast(1))
    val san = names.first()
    val king = after.getKingSquare(them)
    val piece = kind(after, to)
    val arrows = mutableListOf(Mark(line.move.take(4), Kind.MOVE))
    fun draw(a: Square, b: Square, drawn: Kind = Kind.THREAT) {
        val uci = at(a) + at(b)
        if (a != b && arrows.none { it.uci == uci }) arrows.add(Mark(uci, drawn))
    }
    fun result(kind: String, words: String): Tactic {
        var text = words
        // The continuation is what the engine expects, not a promise.
        if (pv.size >= 3 && names.size >= 3) {
            text += say(turn, " If you answer ${names[1]}, I have ${names[2]} ready.", " I expect ${names[1]}, and then ${names[2]}.",
                " Your likeliest reply is ${names[1]}; my idea after it is ${names[2]}.")
            if (arrows.none { it.uci == pv[1].take(4) }) arrows.add(Mark(pv[1].take(4), Kind.EXPECTED))
            if (arrows.none { it.uci == pv[2].take(4) }) arrows.add(Mark(pv[2].take(4), Kind.PLAN))
        }
        return Tactic(kind, text, arrows.take(7))
    }
    val room = freeSquares(after, king, me).let { if (it == 0) "no free square" else if (it == 1) "only one free square" else null }
    val exposed = room?.let { " Your king on ${at(king)} has $it." }.orEmpty()
    val offered = see(after, to) - points(before.getPiece(to))

    if (score > 9000 && !after.isMated) {
        val n = 10000 - score
        // Spell the moves out only when the line really ends in mate on the board.
        val mates = pv.size == 2 * n - 1 && runCatching { boardOf(past + pv).isMated }.getOrDefault(false)
        draw(to, king)
        val shown = if (mates && n <= 4) " The line runs ${sanOf(past + pv).drop(played).joinToString(" ")}." else ""
        return Tactic("mate", say(turn, "$san, and I see mate in $n.", "This is the moment: $san forces mate in $n.",
            "No more speculation. $san, mate in $n.") + exposed + shown, arrows)
    }
    if (after.isMated) return null

    // Deflection: their reply draws a piece away from what it was guarding, and the line takes that.
    if (score >= 150 && pv.size >= 3 && lineGain(past, pv, me) >= 0) {
        val next = boardOf(past + pv.take(2))
        val follow = legal(next, pv[2])
        val reply = legal(after, pv[1])
        if (follow != null && reply != null) {
            val target = follow.to
            val held = after.getPiece(target)
            if (target != to && held != Piece.NONE && held.pieceSide == them && reply.from != target &&
                reaches(after, reply.from, target) && !reaches(next, reply.to, target) && isCapture(next, follow)) {
                draw(reply.from, target, Kind.GUARD); draw(follow.from, target)
                return result("deflection", say(turn, "$san is a deflection.", "I want your defender somewhere else: $san.",
                    "$san asks your ${kind(after, reply.from)} to leave its post.") +
                    " Your ${kind(after, reply.from)} on ${at(reply.from)} guards the ${kind(after, target)} on ${at(target)}; " +
                    "if it moves to ${at(reply.to)}, that guard is gone.")
            }
        }
    }

    // What would be mate next turn if they did nothing.
    val threatened = passed(after)?.let { again ->
        again.legalMoves().firstOrNull { m -> again.doMove(m); val mate = again.isMated; again.undoMove(); mate }
    }

    if (offered >= 2 && score >= 0) {
        val regained = lineGain(past, pv, me) >= 0 && pv.size >= 3
        val why = when {
            threatened != null -> " If it is ignored, ${at(threatened.to)} is where I mate you."
            regained -> " In the engine's line I get the material back."
            score >= 150 -> " I don't get it back at once, but the engine still rates my position clearly better."
            else -> " It is about activity: the engine calls the position at least level."
        }
        threatened?.let { draw(it.from, it.to) }
        return result("sacrifice", say(turn, "$san! I'm offering my $piece on ${at(to)}.", "A gift, with strings: $san leaves my $piece to be taken.",
            "Time to be brave. $san gives you the chance to take my $piece.") + why + exposed)
    }
    if (threatened != null && score >= 0) {
        draw(threatened.from, threatened.to)
        return result("mate threat", say(turn, "$san sets a trap in plain sight: next I threaten mate on ${at(threatened.to)}.",
            "Look at ${at(threatened.to)}. After $san I am threatening to mate you there.",
            "$san, and your king needs attention: mate on ${at(threatened.to)} is the threat.") + exposed)
    }

    // The next tactics are only claimed when the engine also says they pay.
    if (score >= 150 && pv.size >= 3) {
        val next = boardOf(past + pv.take(2))
        val follow = legal(next, pv[2])
        val reply = legal(after, pv[1])
        if (follow != null && reply != null) {
            val target = follow.to
            val held = after.getPiece(target)
        }
        // Interference: the moved piece stands on the line between their rook, bishop or queen and what it guards.
        for (guard in board64) {
            val g = before.getPiece(guard)
            if (g == Piece.NONE || g.pieceSide != them || g.pieceType !in listOf(PieceType.ROOK, PieceType.BISHOP, PieceType.QUEEN)) continue
            val cut = board64.firstOrNull {
                val p = after.getPiece(it)
                it != to && p != Piece.NONE && p.pieceSide == them && to in between(guard, it) &&
                    reaches(before, guard, it) && !reaches(after, guard, it) && after.squareAttackedBy(it, me) != 0L
            } ?: continue
            draw(guard, cut, Kind.GUARD)
            board64.firstOrNull { reaches(after, it, cut) && after.getPiece(it).pieceSide == me }?.let { draw(it, cut) }
            return result("interference", say(turn, "$san gets in the way, on purpose.", "Sometimes a piece is best used as a wall: $san.",
                "$san cuts a line you were relying on.") +
                " Your ${kind(after, guard)} on ${at(guard)} no longer sees the ${kind(after, cut)} on ${at(cut)}.")
        }
    }
    if (score >= 50) {
        overloaded(past, line.move)?.let { words ->
            val squares = Regex("(?<![a-z])[a-h][1-8]").findAll(words).map { Square.valueOf(it.value.uppercase()) }.toList()
            if (squares.size >= 3) squares.drop(1).take(2).forEach { draw(squares[0], it, Kind.GUARD) }
            return result("overload", "$san. $words")
        }
        motifs(past + line.move).firstOrNull { it.first == "discovered" || see(after, to) == 0 }?.let { (name, words) ->
            marks(past, line.move).filter { it.kind == Kind.THREAT }.forEach { if (arrows.none { a -> a.uci == it.uci }) arrows.add(it) }
            val opening = say(turn, "I've spotted something.", "Watch the geometry here.", "Tactics time.")
            val text = if (name == "discovered") "$opening $san ${words.replaceFirst("the ", "my ").replace(" on the ", " on your ")}."
                else "$opening With $san my $piece ${words.replace("the ", "your ")}."
            return result(name, text)
        }
    }
    // A longer combination: nothing to name, but the line wins material.
    val gain = lineGain(past, pv, me)
    if (score >= 150 && pv.size >= 5 && gain >= 2 && !isCapture(before, move)) {
        draw(to, king, Kind.PLAN)
        return result("combination", say(turn, "$san starts a sequence.", "This one takes a few moves: $san.",
            "$san is the first step of a combination.") + " In the engine's line I come out $gain points of material ahead.")
    }
    return null
}
