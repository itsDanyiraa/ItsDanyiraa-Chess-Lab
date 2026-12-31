package com.itsdanyiraa.chesslab

/** Tina's taste, used only between moves within 20 centipawns of the engine-backed choice. */
fun tinaPick(lines: List<Line>, past: List<String>, base: String, keepPieces: Boolean = false): String {
    val anchor = lines.firstOrNull { it.move == base } ?: return base
    fun taste(move: String): Int {
        val reasons = why(past, move).joinToString()
        val line = lines.first { it.move == move }
        return (if ("check" in reasons && line.score >= anchor.score) 3 else 0) + (if ("castles" in reasons) 3 else 0) +
            (if ("new piece" in reasons) 2 else 0) - (if (keepPieces && "captures the" in reasons) 2 else 0) +
            0 + (if ("out of danger" in reasons) 2 else 0)
    }
    fun key(m: List<String>) = boardOf(m).fen.split(" ").take(4)
    val seen = if (anchor.score >= 0) past.indices.map { key(past.take(it)) }.toSet() else emptySet()
    return lines.filter { kotlin.math.abs(it.score - anchor.score) <= 20 && kotlin.math.abs(it.score) < 9000 }
        .filter { it.move == base || key(past + it.move) !in seen }
        .maxByOrNull { taste(it.move) * 2 + if (it.move == base) 1 else 0 }?.move ?: base
}

/** Speaks only about something that just happened. tinaScore is from her side. */
fun arenaComment(line: List<String>, tinaMoved: Boolean, before: Int, after: Int): String? {
    if (line.isEmpty()) return null
    val past = line.dropLast(1)
    val board = boardOf(line)
    val n = line.size
    fun pick(vararg options: String) = options[n % options.size]
    return when {
        board.isMated -> if (tinaMoved) pick("That's mate. I enjoyed that one.", "Checkmate. Good fight.") else pick("Mated. All right, that was well done.", "That's mate. I want a rematch.")
        isOver(board) -> pick("A draw. Neither of us would give an inch.", "Level to the end.")
        tinaMoved && after - before >= 150 -> pick("Oh, I like where this is going.", "Now that's the chance I was after.")
        !tinaMoved && before - after >= 150 -> pick("Hm. That gives me a real problem.", "I need to think harder after that one.")
        board.isKingAttacked -> if (tinaMoved) pick("Check. Stockfish's king has to answer.", "Let's see that king move.") else pick("I need to be careful with my king here.", "Checking me already?")
        isCapture(boardOf(past), boardOf(past).legalMoves().first { it.toString() == line.last() }) && n % 3 == 0 ->
            if (tinaMoved) pick("I'll take that.", "That one's mine now.") else pick("There goes one of mine.", "Fair enough, a capture.")
        else -> null
    }
}

/** An unfinished exercise resumes where you left it; anything unreadable starts again. */
fun savedLine(start: String, saved: String?): List<String> {
    val line = listOf(start) + saved.orEmpty().split(" ").filter { it.isNotEmpty() }
    return if (runCatching { boardOf(line) }.isSuccess) line else listOf(start)
}
