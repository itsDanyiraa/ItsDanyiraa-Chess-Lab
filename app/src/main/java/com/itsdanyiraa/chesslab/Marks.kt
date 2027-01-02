package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square

enum class Kind { MOVE, THREAT, GUARD, PLAN, EXPECTED }
data class Mark(val uci: String, val kind: Kind, val note: String = "")

private val all = Square.entries.filter { it.name != "NONE" }
private fun Square.at() = name.lowercase()
private fun value(type: String) = mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[type] ?: 100

/** The chosen move, then only ideas the resulting position supports. Four marks at most. */
fun marks(past: List<String>, move: String): List<Mark> {
    val before = boardOf(past)
    val after = boardOf(past + move)
    val from = Square.valueOf(move.substring(0, 2).uppercase())
    val to = Square.valueOf(move.substring(2, 4).uppercase())
    val mine = after.getPiece(to)
    val me = mine.pieceSide
    val them = me.flip()
    val name = mine.pieceType.name.lowercase()
    fun type(s: Square) = after.getPiece(s).pieceType.name.lowercase()
    fun has(s: Square) = after.getPiece(s).name != "NONE"
    fun hits(s: Square) = after.squareAttackedBy(s, me) and to.bitboard != 0L
    val theirs = if (after.isKingAttacked) null else {
        val parts = after.fen.split(" ").toMutableList()
        parts[1] = if (parts[1] == "w") "b" else "w"; parts[3] = "-"
        Board().apply { loadFromFen(parts.joinToString(" ")) }
    }
    // A piece that can simply be taken has no lasting idea.
    val safe = see(after, to) == 0
    val found = mutableListOf<Mark>()
    fun add(a: Square, b: Square, kind: Kind, note: String) {
        if (found.none { it.uci == a.at() + b.at() }) found.add(Mark(a.at() + b.at(), kind, note))
    }

    all.filter { has(it) && after.getPiece(it).pieceSide == them && hits(it) &&
        (type(it) == "king" || (theirs != null && see(theirs, it) > 0)) }.take(2)
        .forEach { add(to, it, Kind.THREAT, "My $name on ${to.at()} hits Stockfish's ${type(it)} on ${it.at()}.") }
    discoveredArrow(past + move)?.let {
        val a = Square.valueOf(it.take(2).uppercase())
        val b = Square.valueOf(it.takeLast(2).uppercase())
        add(a, b, Kind.THREAT, "That uncovers my ${type(a)} on ${a.at()} against Stockfish's ${type(b)} on ${b.at()}.")
    }

    // Pins and skewers: two enemy pieces on one line from a sliding piece.
    val straight = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    val diagonal = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
    val rays = when (name) { "rook" -> straight; "bishop" -> diagonal; "queen" -> straight + diagonal; else -> emptyList() }
    if (safe) rays.forEach { (df, dr) ->
        val line = generateSequence(1) { it + 1 }.map { to.ordinal % 8 + df * it to to.ordinal / 8 + dr * it }
            .takeWhile { it.first in 0..7 && it.second in 0..7 }.map { Square.squareAt(it.second * 8 + it.first) }
            .filter { has(it) }.take(2).toList()
        if (line.size == 2 && line.all { after.getPiece(it).pieceSide == them }) {
            val (front, back) = line
            val f = value(type(front).uppercase())
            val b = value(type(back).uppercase())
            if (b > f && b > value(name.uppercase()))
                add(to, back, Kind.THREAT, "Stockfish's ${type(front)} on ${front.at()} is pinned in front of its ${type(back)}.")
            else if (f > b && f > value(name.uppercase()) && b >= 3)
                add(to, back, Kind.THREAT, "That skewers Stockfish's ${type(front)} with its ${type(back)} behind.")
        }
    }

    // Newly defending a piece that Stockfish is attacking.
    all.filter { it != to && has(it) && after.getPiece(it).pieceSide == me && type(it) != "king" && hits(it) &&
        after.squareAttackedBy(it, them) != 0L && before.squareAttackedBy(it, me) and from.bitboard == 0L }.take(1)
        .forEach { add(to, it, Kind.GUARD, "It also guards my ${type(it)} on ${it.at()}.") }

    // Who protects the piece that just moved, and what an exchange there would look like.
    val attacker = all.firstOrNull { has(it) && after.getPiece(it).pieceSide == them && after.squareAttackedBy(to, them) and it.bitboard != 0L }
    val defender = all.firstOrNull { has(it) && after.getPiece(it).pieceSide == me && after.squareAttackedBy(to, me) and it.bitboard != 0L }
    if (attacker != null && defender != null && safe && found.size < 3) {
        add(defender, to, Kind.GUARD, "My ${type(defender)} on ${defender.at()} protects ${to.at()}.")
        if (found.size < 3) add(attacker, to, Kind.PLAN,
            "Stockfish's ${type(attacker)} on ${attacker.at()} can take there, but I can take back, so it gains nothing.")
    }

    if (safe) {
        val king = after.getKingSquare(them)
        val zone = all.filter { kotlin.math.abs(it.ordinal % 8 - king.ordinal % 8) <= 1 && kotlin.math.abs(it.ordinal / 8 - king.ordinal / 8) <= 1 && it != king }
        val eyed = if (name == "pawn" || name == "king") null
            else zone.firstOrNull { hits(it) && before.squareAttackedBy(it, me) and from.bitboard == 0L }
        if (eyed != null) {
            val side = if (king.ordinal % 8 >= 4) "kingside" else "queenside"
            add(to, eyed, Kind.PLAN, "I'm building on the $side: ${eyed.at()} sits next to Stockfish's king. That's a plan, not a threat yet.")
            all.firstOrNull { it != to && has(it) && after.getPiece(it).pieceSide == me && type(it) !in listOf("pawn", "king") &&
                after.squareAttackedBy(eyed, me) and it.bitboard != 0L }
                ?.let { add(it, eyed, Kind.PLAN, "My ${type(it)} on ${it.at()} looks there too, so the two can work together.") }
        }
        if (name == "pawn") all.firstOrNull { has(it) && after.getPiece(it).name == "${them.name}_PAWN" && hits(it) }
            ?.let { add(to, it, Kind.PLAN, "This pawn break challenges the pawn on ${it.at()} and may open lines.") }
        val rank = if (me.name == "WHITE") to.ordinal / 8 else 7 - to.ordinal / 8
        val chased = all.any { s ->
            after.getPiece(s).name == "${them.name}_PAWN" && kotlin.math.abs(s.ordinal % 8 - to.ordinal % 8) == 1 &&
                (if (me.name == "WHITE") s.ordinal / 8 > to.ordinal / 8 else s.ordinal / 8 < to.ordinal / 8)
        }
        val held = all.any { after.getPiece(it).name == "${me.name}_PAWN" && after.squareAttackedBy(to, me) and it.bitboard != 0L }
        if (name == "knight" && rank in 3..5 && !chased && held)
            add(from, to, Kind.PLAN, "${to.at()} is a weak square for Stockfish: no pawn can chase my knight away.")
        if (name == "rook" && found.isEmpty() && all.filter { it.name[0] == to.name[0] }.none { after.getPiece(it).name.endsWith("PAWN") }) {
            val end = Square.valueOf("${to.name[0]}${if (me.name == "WHITE") 8 else 1}")
            if (end != to) add(to, end, Kind.PLAN, "The file is open, so my rook can use it later.")
        }
    }
    // The outpost shares the move's squares, so it is spoken but not drawn twice.
    return listOf(Mark(move.take(4), Kind.MOVE)) + found.take(3)
}

/** Said before the move, built from the same marks that are drawn. */
fun preview(past: List<String>, move: String, drawn: List<Mark>): String {
    val before = boardOf(past)
    val n = past.size / 2
    val from = move.substring(0, 2)
    val piece = before.getPiece(Square.valueOf(from.uppercase())).pieceType.name.lowercase()
    val open = listOf("Watch this.", "Here's my idea.", "Follow me for a moment.", "Look at this square.",
        "I've got something in mind.", "Time to improve things.", "This one I like.", "Let me show my thinking.",
        "Now for a little pressure.", "Patience, then this.", "A moment before I move.", "I've been weighing this.", "See if you can guess why.",
        "There's a point to this one.", "This is where I want to be.", "Small step, real purpose.", "I like the look of this.",
        "Keep an eye on the next square.", "A quiet word before I play.", "Here's what caught my attention.")[n % 20]
    val words = StringBuilder("$open My $piece goes from $from to ${move.substring(2, 4)}.")
    drawn.filter { it.note.isNotEmpty() }.take(3).forEach { words.append(" ").append(it.note) }
    if (drawn.size == 1) why(past, move).firstOrNull { "out of danger" in it || "castles" in it || "new piece" in it }
        ?.let { words.append(" It " + it.replace("your ", "my ") + ".") }
    return words.toString()
}

/** Attacks and defences are always worth showing; plans and quiet ideas only now and then. */
fun worthShowing(past: List<String>, move: String, drawn: List<Mark>, sinceLast: Int): Boolean =
    drawn.any { it.kind == Kind.THREAT || it.kind == Kind.GUARD } ||
        (sinceLast >= 6 && (drawn.size > 1 || why(past, move).any { "castles" in it || "out of danger" in it || "new piece" in it }))

/** 0 White, 1 Black, 2 a fresh random seat. True when Tina has White. */
fun tinaGetsWhite(choice: Int, random: kotlin.random.Random = kotlin.random.Random.Default) =
    if (choice == 2) random.nextBoolean() else choice == 0
