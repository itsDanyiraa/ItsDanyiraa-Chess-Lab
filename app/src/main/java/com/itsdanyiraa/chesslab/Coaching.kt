package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square

/** Engine results for one move; scores are from the mover's side. */
data class Ply(val label: String, val best: String, val before: Int, val after: Int,
    val top: List<String>, val reply: String, val pv: List<String>)

/** theme is null unless a concrete reason was verified on the board. */
data class Advice(val theme: String?, val text: String)

val badLabels = listOf("Inaccuracy", "Mistake", "Blunder", "Missed Win")

/** A piece the moved one was guarding, safe before the move and winnable after it. */
private fun abandoned(moves: List<String>): String? {
    val before = boardOf(moves.dropLast(1))
    if (before.isKingAttacked) return null
    val after = boardOf(moves)
    val from = Square.valueOf(moves.last().substring(0, 2).uppercase())
    val to = Square.valueOf(moves.last().substring(2, 4).uppercase())
    val me = before.sideToMove
    val parts = before.fen.split(" ").toMutableList()
    parts[1] = if (parts[1] == "w") "b" else "w"; parts[3] = "-"
    val asTheirs = Board().apply { loadFromFen(parts.joinToString(" ")) }
    val square = Square.entries.firstOrNull {
        it.name != "NONE" && it != from && it != to && after.getPiece(it).name != "NONE" &&
            after.getPiece(it).pieceSide == me && after.getPiece(it).pieceType.name != "KING" &&
            before.squareAttackedBy(it, me) and from.bitboard != 0L &&
            after.squareAttackedBy(it, me) and to.bitboard == 0L &&
            see(after, it) > 0 && see(asTheirs, it) == 0
    } ?: return null
    return "${after.getPiece(square).pieceType.name.lowercase()} on ${square.name.lowercase()}"
}

private fun pick(n: Int, vararg lines: String) = lines[n % lines.size]

private const val TINA = "Chery Tina"

/** Rewrites "your" so that it always points at whoever made the move. */
/** Heading for one side's lessons. */
fun mistakeLabel(name: String) = if (name == "You") "Your Mistake" else if (name == TINA) "Tina's Mistake" else "$name's Mistake"

private fun short(name: String) = if (name == TINA) "Tina" else name

private fun voiced(text: String, owner: String) = if (owner == "You") text else {
    val word = if (owner == TINA) "Tina's" else "$owner's"
    text.replace(Regex("\\byour\\b"), word).replace(Regex("\\bYour\\b"), word.replaceFirstChar { it.uppercase() })
}

/** `moves` ends with the move being discussed. `mine` is false for the opponent's moves. */
fun advise(moves: List<String>, ply: Ply, owner: String = "You"): Advice {
    val n = moves.size
    val past = moves.dropLast(1)
    val san = sanOf(moves).last()
    val after = boardOf(moves)
    val tina = owner == TINA
    val ends = if (owner == "You") "you end up" else if (tina) "Tina ends up" else "$owner ends up"
    fun said(theme: String?, text: String) = Advice(theme, voiced(text, owner))
    if (after.isMated) return said(null, "$san is checkmate. " + if (backRankMated(after))
        "The king had no escape square on the back rank." else pick(n, "Nothing left to answer it.", "The king has no way out."))
    val best = if (ply.best.isEmpty()) "" else sanOf(past + ply.best).last()
    if (ply.label in badLabels) {
        val open = if (tina) pick(n, "That was Tina's mistake.", "Tina got this one wrong.", "This one is on Tina.", "Tina has to own this one.")
            else pick(n, "Oh, careful.", "Hmm, let's look at this one.", "This is worth learning from.", "Wait a moment.")
        val reasons = if (ply.best.isNotEmpty() && ply.best != moves.last()) why(past, ply.best) else emptyList()
        val tail = if (best.isEmpty() || ply.best == moves.last()) "" else
            " $best was stronger" + if (reasons.isEmpty()) "." else ": it ${reasons.joinToString(" and ")}."
        val context = listOfNotNull(conversionNote(past, moves.last(), ply, true), endgameNote(past, moves.last(), ply, true))
            .joinToString("") { " $it" }
        fun say(theme: String?, reason: String) = said(theme, "$open $reason$tail$context")
        if (ply.after < -9000) {
            val mate = mateLine(moves, ply.pv)
            if (mate != null && backRankMated(mate.second)) return say("back rank", "$san leaves the king with no escape square on the back rank, " +
                (if (mate.first.size == 1) "and ${mate.first[0]} is mate." else "and the engine's line ends in ${mate.first.last()}.") +
                if (ply.best.isNotEmpty() && makesLuft(past, ply.best)) " A square to run to was needed first." else "")
            return say("mate", "$san allows a forced checkmate" + if (mate != null && mate.first.size == 1) ": ${mate.first[0]}." else ".")
        }
        if (ply.before > 9000) return say("missed mate", "There was a forced checkmate here.")
        abandoned(moves)?.let { return say("defender", "That piece was protecting the $it, which can now be won.") }
        hanging(after)?.let { return say("hanging", "After $san, the ${it.first} on ${it.second.name.lowercase()} can be won.") }
        if (ply.reply.isNotEmpty()) motifs(moves + ply.reply).firstOrNull()?.let {
            return say(it.first, "The reply ${sanOf(moves + ply.reply).last()} ${it.second}.")
        }
        // Counted only where the exchanges have finished, so a half-played sequence is never called a loss.
        settledSwing(past, listOf(moves.last()) + ply.pv)?.let { swing ->
            if (swing <= -2) return say("material", "In the engine's line, $ends about ${-swing} points of material down." +
                (if (offersMaterial(past, moves.last())) " As a sacrifice it does not work." else ""))
        }
        if (ply.best.isNotEmpty() && ply.best != moves.last()) motifs(past + ply.best).firstOrNull()?.let {
            return said("missed " + it.first, "$open $best was available: it ${it.second}.$context")
        }
        return say(null, pick(n, "Nothing drops at once, but the position gets harder from here.",
            "This one is subtle: it gives up some control without losing material.",
            "A quieter slip. Your pieces had a more useful job available.",
            "No tactic punishes it immediately, yet it hands over some of the initiative.",
            "It's playable, just less purposeful than it could be.",
            "Think about which piece was doing the least here."))
    }
    val praise = if (tina) when (ply.label) {
        "Brilliant" -> "Tina sacrificed here, and it holds up."
        "Great" -> "A strong choice by Tina: the other moves were much weaker."
        "Book" -> "Tina stayed in known opening territory."
        "Best" -> pick(n, "Tina matched the engine's first choice.", "Tina found the top move here.", "The engine agrees with Tina.")
        else -> ""
    } else when (ply.label) {
        "Brilliant" -> "Brilliant! A real sacrifice that holds up."
        "Great" -> "Great find. The alternatives were much weaker."
        "Book" -> pick(n, "Known opening territory.", "Straight from the opening book.")
        "Best" -> pick(n, "Spot on, that's the engine's choice.", "Exactly the move.", "Sharp eyes.", "The engine agrees.")
        else -> ""
    }
    val motif = motifs(moves).firstOrNull()
    val reasons = why(past, moves.last())
    val main = if (reasons.isNotEmpty()) "$san ${reasons.joinToString(" and ")}." else idea(past, moves.last())
    val more = listOfNotNull(sacrificeVerdict(past, moves.last(), ply.after, ply.pv), threatNote(past, moves.last(), ply.after),
        conversionNote(past, moves.last(), ply, false), endgameNote(past, moves.last(), ply, false))
    // Taking back or stepping out of check is expected, so it is described without applause.
    val routine = ply.label == "Best" && (boardOf(past).isKingAttacked ||
        past.isNotEmpty() && past.last().substring(2, 4) == moves.last().substring(2, 4))
    return said(motif?.first, (listOf(if (routine) "" else praise, main) + more).filter { it.isNotEmpty() }.joinToString(" "))
}

private val focus = mapOf("defender" to "Before moving a piece, check what it is protecting.",
    "hanging" to "After choosing a move, scan for pieces that can be captured.",
    "mate" to "Check your king's safety and every enemy check first.",
    "missed mate" to "Look at every check before anything else.",
    "fork" to "Watch for one piece attacking two at once.", "pin" to "Watch the lines behind your pieces for pins.",
    "material" to "Count the whole exchange before you start it.",
    "back rank" to "Give your king an escape square before the heavy pieces arrive.")

/** Summary for one colour (0 White, 1 Black), built only from this game's verified findings. */
fun insight(moves: List<String>, plies: List<Ply>, colour: Int, owner: String = "You"): String {
    val own = plies.indices.filter { it % 2 == colour }
    if (own.isEmpty()) return "No moves to discuss yet."
    val good = own.count { plies[it].label in listOf("Brilliant", "Great", "Best", "Excellent") }
    val themes = own.filter { plies[it].label in badLabels }
        .mapNotNull { advise(moves.take(it + 1), plies[it]).theme }.groupingBy { it }.eachCount()
    val again = themes.filterValues { it >= 2 }.maxByOrNull { it.value }
    val missed = own.count { plies[it].label == "Missed Win" }
    val main = again?.key ?: themes.maxByOrNull { it.value }?.key
    val whose = if (owner == "You") "Your game." else "${short(owner)}'s game."
    return "$whose\n" + voiced("Done well: $good of ${own.size} moves were excellent or better.\n" +
        (if (again != null) "Recurring: ${again.key} problems, ${again.value} times.\n" else "No single mistake repeated.\n") +
        (if (missed > 0) "Missed chances: $missed.\n" else "") +
        "Next focus: " + (focus[main?.removePrefix("missed ")] ?: focus[main] ?: "Take a moment for checks, captures and threats."), owner)
}

/** Title to ply index. */
fun moments(plies: List<Ply>, colour: Int): List<Pair<String, Int>> {
    val own = plies.indices.filter { it % 2 == colour }
    fun drop(i: Int) = winChance(plies[i].before) - winChance(plies[i].after)
    return listOfNotNull(
        own.filter { plies[it].label in listOf("Blunder", "Mistake") }.maxByOrNull { drop(it) }?.let { "Biggest mistake" to it },
        own.filter { plies[it].label == "Missed Win" || (plies[it].label in badLabels && plies[it].before >= 150) }
            .maxByOrNull { drop(it) }?.let { "Missed opportunity" to it },
        plies.indices.filter { (winChance(plies[it].before) - 50) * (winChance(plies[it].after) - 50) < 0 }
            .maxByOrNull { kotlin.math.abs(drop(it)) }?.let { "Turning point" to it },
        listOf("Brilliant", "Great", "Best").firstNotNullOfOrNull { l -> own.firstOrNull { plies[it].label == l } }
            ?.let { "Strongest move" to it })
}

/** Rebuildable cache; not part of saved games or backups. */
fun encodeAnalysis(moves: List<String>, plies: List<Ply>) = moves.joinToString(" ") + "\n" + plies.joinToString("\n") {
    listOf(it.label, it.best, it.before, it.after, it.top.joinToString(" "), it.reply, it.pv.joinToString(" ")).joinToString("|")
}

fun decodeAnalysis(moves: List<String>, text: String): List<Ply>? = runCatching {
    val rows = text.split("\n")
    require(rows[0] == moves.joinToString(" ") && rows.size == moves.size + 1)
    rows.drop(1).map { row ->
        val p = row.split("|")
        fun words(s: String) = s.split(" ").filter { it.isNotEmpty() }
        Ply(if (p[0] == "Miss") "Missed Win" else p[0], p[1], p[2].toInt(), p[3].toInt(), words(p[4]), p[5], words(p[6]))
    }
}.getOrNull()

private val habitAdvice = mapOf("fork" to "forks", "pin" to "pins", "skewer" to "skewers")

/** Up to three of one colour's costliest mistakes, each a different kind: ply index to lesson. */
fun lessons(moves: List<String>, plies: List<Ply>, colour: Int, owner: String = "You"): List<Pair<Int, String>> =
    plies.indices.filter { it % 2 == colour && plies[it].label in badLabels }
        .sortedByDescending { winChance(plies[it].before) - winChance(plies[it].after) }
        .map { it to advise(moves.take(it + 1), plies[it], owner) }
        .distinctBy { it.second.theme ?: "move ${it.first}" }.take(3)
        .map { (i, advice) ->
            val kind = advice.theme?.removePrefix("missed ")
            val learn = focus[advice.theme] ?: focus[kind]
                ?: habitAdvice[kind]?.let { "Before each move, look for $it on both sides." }
                ?: "Compare at least two candidate moves before choosing."
            val who = short(owner)
            i to "$who played ${sanOf(moves.take(i + 1)).last()}. ${advice.text}\n" +
                "Take away: " + voiced(learn, owner)
        }

/** A strong move of this colour with a tactic verified on the board. */
fun tacticalHighlight(moves: List<String>, plies: List<Ply>, colour: Int): Int? = plies.indices.firstOrNull {
    it % 2 == colour && plies[it].label !in badLabels && motifs(moves.take(it + 1)).isNotEmpty()
}

/** Why a candidate is weaker than the best one, using only the engine gap and board facts. */
fun weaker(line: List<String>, best: String, other: String, gap: Int): String {
    if (gap < 30) return "about as good"
    val missing = why(line, best) - why(line, other).toSet()
    val amount = if (gap > 5000) "far weaker" else "weaker by %.1f".format(gap / 100.0)
    return amount + if (missing.isEmpty()) "" else "; unlike the top move, it misses this: the top move ${missing.first()}"
}
