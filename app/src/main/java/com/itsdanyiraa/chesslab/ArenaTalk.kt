package com.itsdanyiraa.chesslab

/** Tina is always at the bottom: the board turns when she has Black. */
fun arenaTurned(tinaWhite: Boolean) = !tinaWhite

/** Her reason in her own words, built only from facts read off the board and the engine's lines. */
fun tinaExplains(past: List<String>, uci: String, lines: List<Line>): String? {
    val reason = why(past, uci).firstOrNull()
    val before = boardOf(past)
    val move = before.legalMoves().first { it.toString() == uci }
    val piece = before.getPiece(move.from).pieceType.name.lowercase()
    val danger = threat(before)
    val text = when {
        reason == null -> when {
            danger != null && hanging(boardOf(past + uci)) == null -> "That takes care of the threat to my ${danger.first}."
            move.to.name in listOf("D4", "E4", "D5", "E5") && piece in listOf("pawn", "knight") -> "I want more say in the centre."
            else -> positional(past + uci).firstOrNull { it.startsWith("Rooks") }
        }
        reason == "gives checkmate" -> "That's checkmate."
        reason.startsWith("wins a ") -> "I'm winning a ${reason.removePrefix("wins a ").substringBefore(" ")} here, and taking back doesn't pay."
        reason.startsWith("captures the ") -> "I'm happy to take that ${reason.removePrefix("captures the ")}."
        reason == "gives check" -> "Check. Let's see how the king answers."
        reason.startsWith("moves your ") -> "My $piece was in danger, so I'm getting it somewhere safe."
        reason.startsWith("castles") -> "Time to castle and tuck my king away."
        reason.startsWith("brings") -> "I'm bringing my $piece into the game."
        else -> "I like this: it $reason."
    } ?: return null
    val clear = lines.size > 1 && lines[0].move == uci && lines[0].score - lines[1].score >= 100
    return if (clear) "$text Everything else looked clearly worse." else text
}

/** Her face and an optional exclamation. Scores are from her side. */
fun tinaFeels(current: Mood, label: String, tinaMoved: Boolean, before: Int, after: Int, inCheck: Boolean): Pair<Mood, String?> {
    val bad = label == "Blunder" || label == "Mistake" || label == "Miss"
    return when {
        tinaMoved && bad -> (if (label == "Blunder") Mood.DISAPPOINTED else Mood.FRUSTRATED) to say("arena_mistake")
        tinaMoved && (label == "Brilliant" || label == "Great") -> (if (after < -150) Mood.FOCUSED else Mood.HAPPY) to say("arena_great")
        !tinaMoved && after - before <= -200 -> Mood.SURPRISED to say("arena_lost")
        !tinaMoved && bad && after - before >= 200 -> (if (after >= 0) Mood.HAPPY else Mood.FOCUSED) to say("arena_chance")
        else -> {
            val next = nextMood(current, before, after, inCheck, false)
            next to if (next != current && next == Mood.CAUTIOUS) say("arena_pressure") else null
        }
    }
}

fun badge(label: String): Pair<String, Long> = when (label) {
    "Brilliant" -> "!!" to 0xFF00A6A6; "Great" -> "!" to 0xFF2F6FED; "Best" -> "\u2605" to 0xFF2E9E5B
    "Excellent" -> "\u2713" to 0xFF43A047; "Good" -> "\u25CB" to 0xFF5C7CBA; "Book" -> "B" to 0xFF8D6E63
    "Inaccuracy" -> "?!" to 0xFFB8860B; "Mistake" -> "?" to 0xFFE06C1F; "Miss" -> "\u00D7" to 0xFF8E24AA
    else -> "??" to 0xFFD32F2F
}

fun labelName(label: String) = if (label == "Miss") "Missed Win" else label
