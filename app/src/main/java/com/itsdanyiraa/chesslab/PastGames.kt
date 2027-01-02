package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

private fun worth(name: String) = mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[name.substringAfter("_")] ?: 0

/** One habit of one player, seen at a particular ply. Read from the moves alone, so no analysis is needed. */
data class Slip(val kind: String, val ply: Int, val piece: String)

/** colour 0 is White. Each kind is reported the first time it happens in the game. */
fun slips(moves: List<String>, colour: Int): List<Slip> {
    val board = com.github.bhlangonijr.chesslib.Board()
    val found = LinkedHashMap<String, Slip>()
    // Where each of their knights stands, and how often it has moved.
    val knights = HashMap<String, Int>()
    // A piece of hers they could have won and did not, and the square of her last capture.
    var free: Square? = null
    var taken: Square? = null
    fun add(kind: String, ply: Int, piece: String) { if (kind !in found) found[kind] = Slip(kind, ply, piece) }
    for ((i, uci) in moves.withIndex()) {
        val move = board.legalMoves().firstOrNull { it.toString() == uci } ?: break
        val piece = board.getPiece(move.from).name.substringAfter("_").lowercase()
        val target = board.getPiece(move.to)
        val theirs = i % 2 == colour
        if (theirs) {
            val open = Square.entries.firstOrNull {
                it.name != "NONE" && worth(board.getPiece(it).name) >= 3 && board.getPiece(it).pieceSide != board.sideToMove &&
                    see(board, it) >= 3
            }
            free = open.takeIf { target.name == "NONE" }
            if (piece == "knight" && i < 24) {
                val count = (knights.remove(uci.substring(0, 2)) ?: 0) + 1
                knights[uci.substring(2, 4)] = count
                if (count >= 3) add("knight", i, piece)
                if (uci[2] == 'a' || uci[2] == 'h') add("rim", i, piece)
            }
        } else if (move.to != taken && worth(target.name) >= 3 && see(board, move.to) >= 3)
            add("loose", i, target.pieceType.name.lowercase())
        taken = move.to.takeIf { theirs && target.name != "NONE" }
        board.doMove(move)
        if (theirs && board.isKingAttacked) free = null
        val chance = free
        // The chance counts as missed only once her reply has actually taken it away.
        if (!theirs && chance != null) {
            if (!board.isKingAttacked && (board.getPiece(chance).name == "NONE" || see(board, chance) <= 0)) add("missed", i, "piece")
            free = null
        }
    }
    return found.values.toList()
}

/** How many of your recent games against her showed each habit, and how many games that is. */
fun pastSlips(games: List<Record>): Pair<Map<String, Int>, Int> {
    val mine = games.filter { it.white == "You" && it.black == "Chery Tina" || it.black == "You" && it.white == "Chery Tina" }.takeLast(20)
    return mine.flatMap { g -> slips(g.moves, if (g.white == "You") 0 else 1).map { it.kind } }.groupingBy { it }.eachCount() to mine.size
}

/**
 * Connects what has just happened to your saved games. It needs the habit in three of them, and it only
 * ever talks about something already on the board, never a move still to come.
 */
fun pastRemark(line: List<String>, youWhite: Boolean, past: Pair<Map<String, Int>, Int>, variant: Int = 0): Pair<String, String>? {
    if (line.isEmpty()) return null
    val (counts, total) = past
    val now = slips(line, if (youWhite) 0 else 1)
    val slip = now.firstOrNull { it.ply == line.size - 1 }
    fun seen(kind: String) = (counts[kind] ?: 0).takeIf { it >= 3 }
    if (slip != null) {
        val n = seen(slip.kind) ?: return null
        val times = if (n * 2 >= total) "many of our recent games" else "a few of our recent games"
        return slip.kind to when (slip.kind) {
            "loose" -> listOf("That ${slip.piece} was there to be won. I've seen this in $times. Before you move on, ask what is attacking each piece.",
                "I'll take that ${slip.piece}. A loose piece has turned up in $times, so count defenders before every move.")[variant % 2]
            "knight" -> listOf("That knight is on its third trip already. It happened in $times. Another piece is still waiting to come out.",
                "The same knight again. I recognise this from $times. Give a different piece a turn.")[variant % 2]
            "rim" -> listOf("A knight on the edge reaches fewer squares. You've put one there early in $times.",
                "Out to the rim again, as in $times. Knights usually do more nearer the centre.")[variant % 2]
            else -> listOf("There was something free for you a moment ago. That has slipped by in $times. Check every capture first.",
                "You had a piece for the taking just then. I remember it from $times, so look at captures before anything else.")[variant % 2]
        }
    }
    // The other side of the comparison: an old habit you have avoided so far.
    if (line.size in 40..41) {
        val n = seen("loose") ?: return null
        if (now.none { it.kind == "loose" })
            return "careful" to "Twenty moves in with no loose piece lost. That has caught you in earlier games, so this is progress. Keep checking."
    }
    return null
}
