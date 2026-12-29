package com.itsdanyiraa.chesslab

/** All What If values are centipawns from White's point of view. */
fun whiteView(sideToMoveScore: Int, movesPlayed: Int) = if (movesPlayed % 2 == 0) sideToMoveScore else -sideToMoveScore

fun sideName(movesPlayed: Int) = if (movesPlayed % 2 == 0) "White" else "Black"

fun evalText(cp: Int) = when {
    cp > 9000 -> "White mates"
    cp < -9000 -> "Black mates"
    else -> "%+.2f".format(java.util.Locale.US, cp / 100.0)
}

fun assess(cp: Int): String {
    val side = if (cp > 0) "White" else "Black"
    return when (kotlin.math.abs(cp)) {
        in 0..30 -> "about equal"
        in 31..120 -> "$side slightly better"
        in 121..300 -> "$side clearly better"
        else -> "$side winning"
    }
}

/** "3. White: Nf3" or "3... Black: Nc6" for every move from index `from`. */
fun numbered(moves: List<String>, from: Int): List<String> = sanOf(moves).mapIndexed { i, san ->
    "${i / 2 + 1}${if (i % 2 == 0) "." else "..."} ${sideName(i)}: $san"
}.drop(from)

data class Option(val title: String, val move: String, val score: Int, val reply: String)
data class Snapshot(val key: Pair<Int, List<String>>, val here: List<Line>, val options: List<Option>)

/** `top` is the engine's line search. Every option is scored by analysing the position after it. */
fun snapshot(top: (List<String>) -> List<Line>, game: List<String>, base: Int, tried: List<String>): Snapshot {
    fun look(moves: List<String>): List<Line> {
        val board = boardOf(moves)
        return if (isOver(board)) listOf(Line("", if (board.isMated()) -10000 else 0)) else top(moves)
    }
    val past = game.take(base)
    fun option(title: String, move: String): Option {
        val after = past + move
        val first = look(after).first()
        return Option(title, move, whiteView(first.score, after.size), first.move)
    }
    val best = look(past).first().move
    return Snapshot(base to tried, look(past + tried), listOfNotNull(
        game.getOrNull(base)?.let { option("Original game move", it) },
        tried.firstOrNull()?.let { option("Your alternative", it) },
        if (best.isNotEmpty()) option("Engine best move", best) else null))
}
