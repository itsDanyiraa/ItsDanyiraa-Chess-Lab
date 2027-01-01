package com.itsdanyiraa.chesslab

/** An unfinished Arena match. Both engines run at full strength, so colour and pacing are the only settings. */
data class Suspended(val match: Long, val tinaWhite: Boolean, val seat: Int, val auto: Boolean, val pace: Int,
    val score: Int, val moves: List<String>, val labels: List<String>) {
    // Whose turn it is follows from the number of moves.
    fun encode() = listOf(match, tinaWhite, seat, auto, pace, score, moves.joinToString(" "), labels.joinToString(",")).joinToString("|")
}

/** Null unless every saved move replays legally into a game that is still going. */
fun resume(text: String?): Suspended? = runCatching {
    val p = text!!.split("|")
    val moves = p[6].split(" ").filter { it.isNotEmpty() }
    require(moves.isNotEmpty() && moves.size < 300)
    moves.indices.forEach { i -> require(boardOf(moves.take(i)).legalMoves().any { it.toString() == moves[i] }) }
    require(!isOver(boardOf(moves)))
    Suspended(p[0].toLong(), p[1].toBooleanStrict(), p[2].toInt().coerceIn(0, 2), p[3].toBooleanStrict(),
        p[4].toInt().coerceIn(0, 2), p[5].toInt(), moves, p[7].split(",").filter { it.isNotEmpty() })
}.getOrNull()
