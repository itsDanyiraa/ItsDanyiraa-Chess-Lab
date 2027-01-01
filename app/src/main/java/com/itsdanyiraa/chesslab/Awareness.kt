package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

data class Reaction(val kind: String, val text: String, val mood: Mood, val arrows: List<Mark>)

private val bad = listOf("Inaccuracy", "Mistake", "Blunder", "Missed Win")

/**
 * Tina's reaction to the opponent's last move. `lines` are the engine's choices before it and `after`
 * is the score once played, both from the mover's side. `herSlip` means her own last move was judged bad.
 */
fun react(line: List<String>, lines: List<Line>, after: Int, label: String, herSlip: Boolean,
    arena: Boolean, voice: Voice): Reaction? {
    val board = boardOf(line)
    val best = lines.firstOrNull() ?: return null
    if (isOver(board)) return null
    val past = line.dropLast(1)
    val before = boardOf(past)
    val move = line.last()
    val from = Square.valueOf(move.substring(0, 2).uppercase())
    val to = Square.valueOf(move.substring(2, 4).uppercase())
    val piece = before.getPiece(from).pieceType.name.lowercase()
    val drawn = marks(past, move).filter { it.kind == Kind.MOVE || it.kind == Kind.THREAT }
    val whose = if (arena) "Stockfish's" else "your"
    val who = if (arena) "Stockfish" else "you"
    val played = before.legalMoves().firstOrNull { it.toString() == move } ?: return null
    val captured = if (!isCapture(before, played)) null else
        before.getPiece(to).let { if (it.name == "NONE") "pawn" else it.pieceType.name.lowercase() }
    // The most concrete thing the move did, naming squares from the same data as the arrows.
    val target = drawn.firstOrNull { it.kind == Kind.THREAT }?.uci?.substring(2, 4)
    val fact = when {
        captured != null -> "$whose $piece took my $captured on ${to.name.lowercase()}"
        target != null -> "$whose $piece move to ${to.name.lowercase()} leaves my " +
            "${board.getPiece(Square.valueOf(target.uppercase())).pieceType.name.lowercase()} on $target under attack"
        else -> null
    }
    fun say(kind: String, mood: Mood, vararg options: String) = Reaction(kind, voice.pick(kind, *options), mood, drawn)

    if (label in bad) {
        // Only worth a word when a real chance for Tina appeared.
        return if (best.score - after >= 200) say("relief", Mood.HAPPY, "Oh. I'll happily take that chance.",
            "That lets me breathe again.", "I was worried for a moment. Not any more.",
            if (arena) "Stockfish let something slip there." else "I think you let me off there.") else null
    }
    val sacrifice = see(board, to) > 0 && (captured == null || label == "Brilliant")
    val unexpected = lines.none { it.move == move } && after - best.score >= -40
    if (herSlip && fact != null) {
        val lesson = if (captured != null) "I should have checked what could reach ${to.name.lowercase()}."
            else "I should have checked $target before committing."
        return say("missed", Mood.FRUSTRATED, "Oh no, I overlooked that. ${fact.cap()}. $lesson",
            "That's on me. ${fact.cap()}, and my last move allowed it. $lesson",
            "I walked into it. ${fact.cap()}. $lesson",
            "I should have seen that coming: ${fact}. $lesson")
    }
    if (sacrifice && label != "Good") return say("sacrifice", Mood.SURPRISED,
        "Wait, $who offered the $piece on ${to.name.lowercase()}? I need to look before I touch it.",
        "A $piece left on ${to.name.lowercase()} on purpose. That deserves respect.",
        "That $piece on ${to.name.lowercase()} is bait, and I want to know what's behind it.")
    // Ordinary moves get no applause.
    if (!unexpected || fact == null) return null
    return if (arena) say("surprise", Mood.SURPRISED,
        "Stockfish found a move I wasn't prepared for. ${fact.cap()}.",
        "I didn't have that one on my list. ${fact.cap()}.",
        "That's clever of Stockfish. ${fact.cap()}, so I need a new plan.",
        "Hm, not the reply I expected. ${fact.cap()}.",
        "Stockfish just changed the question. ${fact.cap()}.")
    else say("surprise", Mood.SURPRISED,
        "Wait, that wasn't what I expected! ${fact.cap()}.",
        "You caught me off guard. ${fact.cap()}.",
        "Nicely spotted. ${fact.cap()}.",
        "I underestimated your position. ${fact.cap()}.",
        "Well played, that creates a problem for me. ${fact.cap()}.",
        "I almost missed the idea. ${fact.cap()}.")
}

private fun String.cap() = replaceFirstChar { it.uppercase() }

/** A likely reply in the Arena, worded as a possibility. `next` ends with Tina's move. */
fun predict(next: List<String>, reply: String, turn: Int): String {
    val board = boardOf(next)
    val move = board.legalMoves().firstOrNull { it.toString() == reply } ?: return ""
    val san = sanOf(next + reply).last()
    val taken = if (!isCapture(board, reply.let { move })) "" else board.getPiece(move.to)
        .let { if (it.name == "NONE") ", taking a pawn" else ", taking my ${it.pieceType.name.lowercase()}" }
    return listOf(" Stockfish may answer $san$taken.", " I expect $san$taken might come back, though nothing is certain.",
        " One likely reply is $san$taken.")[turn % 3]
}
