package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

/** A weakness seen in analysed games. Confidence counts games, never single moves. */
data class Weakness(val theme: String, val games: Int, val total: Int, val confidence: String, val status: String)

/** `played` holds the verified mistake themes of each analysed game, oldest first. */
fun growth(played: List<Set<String>>): List<Weakness> = played.flatten().distinct().map { theme ->
    val seen = played.count { theme in it }
    val recent = played.takeLast(5)
    val lately = recent.count { theme in it }
    val earlier = played.dropLast(5).takeLast(10)
    val before = if (earlier.isEmpty()) 0.0 else earlier.count { theme in it }.toDouble() / earlier.size
    val now = lately.toDouble() / recent.size
    val status = when {
        earlier.size >= 3 && before >= 0.4 && now <= before / 2 -> "improving"
        earlier.size >= 3 && now >= before + 0.3 -> "getting worse"
        else -> "ongoing"
    }
    val confidence = if (seen >= 5 && lately >= 2) "high" else if (seen >= 3) "medium" else "low"
    Weakness(theme, seen, played.size, confidence, status)
}.sortedByDescending { it.games }

private val plain = mapOf("hanging" to "leaving pieces loose", "defender" to "moving a defender away", "fork" to "forks",
    "pin" to "pins", "skewer" to "skewers", "discovered" to "discovered attacks", "mate" to "king safety",
    "missed mate" to "spotting checkmates", "material" to "counting exchanges", "back rank" to "back-rank safety", "missed fork" to "finding forks",
    "missed pin" to "finding pins")

/** Said in Tina's words, and only with enough games behind it. */
fun growthWords(w: Weakness, turn: Int): String? {
    if (w.confidence == "low") return null
    val what = plain[w.theme] ?: w.theme
    val lines = when (w.status) {
        "improving" -> listOf("You're getting much better at $what. That's real progress.", "I've noticed $what troubles you less now.",
            "Remember how often $what caught you? Not so much lately.")
        "getting worse" -> listOf("Lately $what has been creeping back in. Let's watch for it.", "We should spend some time on $what again.")
        else -> listOf("Something to work on together: $what.", "I still see $what coming up. One careful look before moving will help.",
            "Our next project is $what.")
    }
    return lines[turn % lines.size]
}

/** Each analysed game's mistake themes for your side. */
fun mistakeThemes(games: List<Record>, plies: (Record) -> List<Ply>?): List<Set<String>> = games.sortedBy { it.time }.mapNotNull { g ->
    val colour = if (g.white == "You") 0 else if (g.black == "You") 1 else return@mapNotNull null
    val found = plies(g) ?: return@mapNotNull null
    once("themes|${g.time}|${g.moves.hashCode()}|${found.hashCode()}") {
    found.indices.filter { it % 2 == colour && found[it].label in badLabels }
        .mapNotNull { advise(g.moves.take(it + 1), found[it]).theme }.toSet() }
}

/** A pawn weakness the last move has just created, for either colour. */
fun structure(past: List<String>, uci: String): String? {
    val before = boardOf(past)
    val after = boardOf(past + uci)
    fun files(b: com.github.bhlangonijr.chesslib.Board, side: String) =
        Square.entries.filter { it.name != "NONE" && b.getPiece(it).name == "${side}_PAWN" }.map { it.ordinal % 8 }
    fun doubled(f: List<Int>) = f.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
    fun lonely(f: List<Int>) = f.toSet().filter { it - 1 !in f && it + 1 !in f }.toSet()
    for ((side, name) in listOf("WHITE" to "White", "BLACK" to "Black")) {
        (doubled(files(after, side)) - doubled(files(before, side))).firstOrNull()?.let {
            return "$name now has doubled pawns on the ${'a' + it}-file. They can't protect each other, so they can become a target."
        }
    }
    for ((side, name) in listOf("WHITE" to "White", "BLACK" to "Black")) {
        (lonely(files(after, side)) - lonely(files(before, side))).firstOrNull { it in files(before, side) }?.let {
            return "$name's pawn on the ${'a' + it}-file is now isolated, with no neighbouring pawn to guard it."
        }
    }
    return null
}

/** Practice that matches a weakness, using only training the app already has. */
fun practice(theme: String): String = when (theme.removePrefix("missed ")) {
    "fork", "pin", "skewer", "discovered" -> "Practice: Puzzles from my mistakes, looking for ${if (theme == "discovered") "discovered attacks" else theme.removePrefix("missed ") + "s"}."
    "hanging", "defender", "material" -> "Practice: replay your puzzles and count attackers and defenders before moving."
    "mate" -> "Practice: puzzles, then the Queen mate and Rook mate exercises."
    "back rank" -> "Practice: before each rook or queen move, check both back ranks."
    else -> "Practice: Puzzles from my mistakes."
}

/** What went wrong for Tina in one Arena match, checked on the board. */
fun tinaSlips(moves: List<String>, labels: List<String>, tinaWhite: Boolean): List<String> =
    moves.indices.filter { (it % 2 == 0) == tinaWhite && labels.getOrNull(it) in badLabels }.mapNotNull { i ->
        val next = moves.take(i + 1)
        when {
            hanging(boardOf(next)) != null -> "tina:loose pieces"
            i + 1 < moves.size && motifs(moves.take(i + 2)).isNotEmpty() -> "tina:tactics against me"
            else -> null
        }
    }.distinct()

/** One enemy piece that alone guards two attacked pieces, right after the last move made it so. */
fun overloaded(past: List<String>, uci: String): String? {
    val after = boardOf(past + uci)
    val them = after.sideToMove
    val me = them.flip()
    val squares = Square.entries.filter { it.name != "NONE" && after.getPiece(it).name != "NONE" }
    val targets = squares.filter {
        after.getPiece(it).pieceSide == them && after.getPiece(it).pieceType.name !in listOf("KING", "PAWN") &&
            after.squareAttackedBy(it, me) != 0L
    }
    val guards = targets.associateWith { t ->
        squares.filter { after.getPiece(it).pieceSide == them && after.squareAttackedBy(t, them) and it.bitboard != 0L }
    }
    val alone = guards.filter { it.value.size == 1 }.entries.groupBy({ it.value.single() }, { it.key })
    val found = alone.entries.firstOrNull { it.value.size >= 2 } ?: return null
    // Only worth saying if this move started the attack on one of them.
    if (found.value.all { boardOf(past).squareAttackedBy(it, me) != 0L }) return null
    val (guard, held) = found.toPair()
    fun name(s: Square) = "${after.getPiece(s).pieceType.name.lowercase()} on ${s.name.lowercase()}"
    val colour = if (them.name == "WHITE") "White's" else "Black's"
    return "$colour ${name(guard)} is the only guard of both the ${name(held[0])} and the ${name(held[1])}. " +
        "That is an overloaded defender: it may not manage both jobs."
}

private val steps = mapOf(
    "hanging" to "Before you let go of a piece: who can take it, and who takes back?",
    "defender" to "Before you move a piece: what is it guarding, and who takes over that job?",
    "fork" to "Look for enemy moves that hit two of your pieces, starting with the knights and pawns.",
    "pin" to "Check what stands behind each piece on the enemy's bishop, rook and queen lines.",
    "skewer" to "Keep your king and queen off lines where something valuable stands behind them.",
    "mate" to "First every check against your king, then every square it can run to.",
    "back rank" to "Look along your first rank: if your king cannot step forward, make it a square.",
    "material" to "Count attackers and defenders, then play the exchange through in your head.")

/** A repeated weakness earns a step-by-step note and a look back; anything else stays short. */
fun deeper(theme: String?, known: List<Weakness>, turn: Int): String? {
    val w = known.firstOrNull { it.theme == theme && it.confidence != "low" } ?: return null
    val how = steps[w.theme.removePrefix("missed ")] ?: "Compare two candidate moves before you choose."
    val back = listOf("I've noticed this one catching you before.", "This is a familiar one from your earlier games.",
        "You and I have seen this before.")[turn % 3]
    return "$back $how"
}

/** The side to move's king is shut in on its back rank while the mover has a rook or queen. */
fun backRank(past: List<String>, uci: String): String? {
    fun shutIn(line: List<String>, whiteKing: Boolean): Boolean {
        val b = boardOf(line)
        val side = if (whiteKing) "WHITE" else "BLACK"
        val squares = Square.entries.filter { it.name != "NONE" }
        val king = squares.firstOrNull { b.getPiece(it).name == "${side}_KING" } ?: return false
        val home = if (whiteKing) 0 else 7
        if (king.ordinal / 8 != home) return false
        val front = if (whiteKing) 1 else 6
        val escape = (-1..1).map { king.ordinal % 8 + it }.filter { it in 0..7 }.map { Square.squareAt(front * 8 + it) }
        val guarded = squares.any { it != king && it.ordinal / 8 == home && b.getPiece(it).name in listOf("${side}_ROOK", "${side}_QUEEN") }
        val heavy = squares.any { b.getPiece(it).name in (if (whiteKing) listOf("BLACK_ROOK", "BLACK_QUEEN") else listOf("WHITE_ROOK", "WHITE_QUEEN")) }
        return !guarded && heavy && escape.all { b.getPiece(it).name == "${side}_PAWN" }
    }
    val whiteKing = boardOf(past).sideToMove.name == "BLACK"
    if (!shutIn(past + uci, whiteKing) || shutIn(past, whiteKing)) return null
    val name = if (whiteKing) "White's" else "Black's"
    return "$name king has no way off the back rank now. A rook or queen arriving there could be serious, so an escape square is worth thinking about."
}
