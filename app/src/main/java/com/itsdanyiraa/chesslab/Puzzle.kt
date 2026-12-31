package com.itsdanyiraa.chesslab

/** A position from your own game where the engine found something much better. */
data class Puzzle(val moves: List<String>, val best: String, val played: String, val tries: Int = 0, val solved: Int = 0) {
    fun encode() = listOf(moves.joinToString(" "), best, played, tries, solved).joinToString("|")
}

fun decodePuzzle(line: String): Puzzle? {
    val p = line.split("|")
    if (p.size != 5) return null
    return Puzzle(p[0].split(" ").filter { it.isNotEmpty() }, p[1], p[2],
        p[3].toIntOrNull() ?: return null, p[4].toIntOrNull() ?: return null)
}

/** Scores are from the mover's side. Only clear, recoverable lessons become puzzles. */
fun worthLearning(label: String, best: String, played: String, before: Int, after: Int) =
    best.isNotEmpty() && best != played && label in listOf("Mistake", "Blunder", "Missed Win") &&
        before - after >= 150 && before > -300

/** Forcing moves are easier to spot than quiet ones. */
fun difficulty(puzzle: Puzzle): String {
    val board = boardOf(puzzle.moves)
    val move = board.legalMoves().firstOrNull { it.toString() == puzzle.best } ?: return "Medium"
    val capture = isCapture(board, move)
    board.doMove(move)
    return if (board.isMated() || capture) "Easier" else if (board.isKingAttacked()) "Medium" else "Harder"
}

/** What the missed move would have done, read from the board. */
fun theme(puzzle: Puzzle): String = runCatching {
    val line = puzzle.moves + puzzle.best
    val before = boardOf(puzzle.moves)
    val move = before.legalMoves().first { it.toString() == puzzle.best }
    when {
        boardOf(line).isMated -> "checkmate"
        else -> motifs(line).firstOrNull()?.first?.let { if (it == "discovered") "discovered attack" else it }
            ?: if (isCapture(before, move)) "winning capture" else "quiet or defensive move"
    }
}.getOrDefault("quiet or defensive move")

/** Unsolved first, then the themes you have missed most, then the least practised. */
fun recommend(puzzles: List<Puzzle>): List<Int> {
    val themes = puzzles.map { theme(it) }
    val weak = puzzles.indices.filter { puzzles[it].solved == 0 }.groupingBy { themes[it] }.eachCount()
    return puzzles.indices.sortedWith(compareBy<Int> { puzzles[it].solved > 0 }
        .thenByDescending { weak[themes[it]] ?: 0 }.thenBy { puzzles[it].tries })
}
