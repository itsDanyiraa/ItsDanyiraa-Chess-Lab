package com.itsdanyiraa.chesslab

/*
 * How remembered things are named and said. Keys such as "pawns:isolated" or "missed fork" are for the
 * app's own use; nothing here lets them, or a raw count, reach Tina's voice.
 */

/** "often" and the like, for a habit seen in `seen` of `total` games. */
fun howOften(seen: Int, total: Int): String = when {
    total > 0 && seen * 10 >= total * 8 -> "nearly every time"
    total > 0 && seen * 2 >= total -> "more often than not"
    else -> "a few times now"
}

private val themeNames = mapOf("hanging" to "Loose pieces", "defender" to "Moving a defender away", "fork" to "Forks",
    "pin" to "Pins", "skewer" to "Skewers", "discovered" to "Discovered attacks", "mate" to "Checkmate and king safety",
    "missed mate" to "Spotting checkmates", "material" to "Counting exchanges", "back rank" to "Back-rank safety",
    "sacrifice" to "Sacrifices", "defence" to "Defending under pressure", "deflection" to "Deflections",
    "interference" to "Interference", "overload" to "Overloaded defenders", "mate threat" to "Mate threats",
    "combination" to "Longer combinations", "missed fork" to "Finding forks", "missed pin" to "Finding pins",
    "missed skewer" to "Finding skewers", "missed discovered" to "Finding discovered attacks")

fun themeName(theme: String) = themeNames[theme] ?: theme.replaceFirstChar { it.uppercase() }

fun habitName(key: String): String = when {
    key.startsWith("pawns:") -> key.removePrefix("pawns:").replaceFirstChar { it.uppercase() } + " pawns"
    key.startsWith("opening:") -> key.removePrefix("opening:")
    key.startsWith("tactic:") -> "Finding ${themeName(key.removePrefix("tactic:")).lowercase()}"
    else -> mapOf("kingside" to "Kingside pressure", "queenside" to "Queenside pressure", "early queen" to "Early queen",
        "early attack" to "Early attacks", "castles short" to "Castling short", "castles long" to "Castling long",
        "many checks" to "Giving many checks", "offers material" to "Offering material", "active king" to "Active king in endgames")[key]
        ?: key.replaceFirstChar { it.uppercase() }
}

/** A pattern of Stockfish's across Arena matches, as Tina would put it. */
fun tendencyLine(t: Tendency): String {
    val what = mapOf("kingside attack" to "comes at my king", "queenside attack" to "presses on the queenside",
        "many checks" to "gives a lot of checks", "pawn storm" to "storms forward with pawns",
        "early exchanges" to "trades pieces early", "early queen" to "brings the queen out early", "fork" to "looks for forks",
        "pin" to "sets up pins", "skewer" to "finds skewers", "discovered" to "uses discovered attacks")[t.name] ?: "goes in for ${t.name}"
    val sure = when (t.confidence) { "high" -> "I've seen that Stockfish often $what"; "medium" -> "Stockfish usually $what"; else -> "Stockfish sometimes $what" }
    val shift = when (t.trend) { "more often" -> ", more so lately"; "less often" -> ", though less lately"; else -> "" }
    return "$sure$shift."
}

/** Themes you get right far more than you miss, over enough games to mean something. */
fun strengths(events: List<Decision>, colour: Int?): List<String> = events.filter { colour == null || it.colour == colour }
    .groupBy { it.theme }.filter { (_, list) ->
        val found = list.count { it.success }
        found >= 3 && found >= 2 * (list.size - found) && list.filter { it.success }.map { it.time }.distinct().size >= 3
    }.keys.sorted()

fun strengthWords(theme: String, turn: Int): String {
    val what = themeName(theme).lowercase()
    return listOf("One thing you do well: $what.", "I've noticed you're reliable with $what.",
        "Your eye for $what keeps showing up.")[turn % 3]
}
