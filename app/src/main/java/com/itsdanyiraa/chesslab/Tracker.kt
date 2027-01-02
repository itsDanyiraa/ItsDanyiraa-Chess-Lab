package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

/** One verified decision of yours. colour is 0 White, 1 Black. */
data class Decision(val time: Long, val colour: Int, val theme: String, val success: Boolean, val key: String)

private fun same(theme: String) = when (theme) {
    "discovered attack" -> "discovered"; "checkmate", "mate threat", "forced mate" -> "mate"; "loose piece" -> "hanging"; else -> theme
}

/** Read from analysed games. The same move in the same position counts once. */
fun tactics(games: List<Record>, plies: (Record) -> List<Ply>?): List<Decision> = games.sortedBy { it.time }.flatMap { g ->
    val colour = if (g.white == "You") 0 else if (g.black == "You") 1 else return@flatMap emptyList<Decision>()
    val found = plies(g) ?: return@flatMap emptyList<Decision>()
    once("tactics|${g.time}|${g.moves.hashCode()}|${found.hashCode()}") {
    found.indices.filter { it % 2 == colour && it < g.moves.size }.flatMap { i ->
        val ply = found[i]
        val past = g.moves.take(i)
        val line = g.moves.take(i + 1)
        val before = boardOf(past)
        val after = boardOf(line)
        val to = Square.valueOf(g.moves[i].substring(2, 4).uppercase())
        val key = before.fen.split(" ").take(4).joinToString(" ") + g.moves[i]
        val themes = mutableListOf<Pair<String, Boolean>>()
        if (ply.label in badLabels) {
            advise(line, ply).theme?.let { themes.add(it.removePrefix("missed ") to false) }
            if (see(after, to) > 0 && !isCapture(before, before.legalMoves().first { it.toString() == g.moves[i] })) themes.add("sacrifice" to false)
            if (before.isKingAttacked || hanging(after) != null && ply.reply.isNotEmpty()) themes.add("defence" to false)
        } else if (ply.label in listOf("Best", "Great", "Brilliant")) {
            if (after.isMated) themes.add("mate" to true)
            motifs(line).firstOrNull()?.let { themes.add(it.first to true) }
            if (ply.label == "Brilliant") themes.add("sacrifice" to true)
            if (before.isKingAttacked) themes.add("defence" to true)
        }
        // The Arena's verified detector adds deflection, interference and the like.
        val move = g.moves[i]
        fun seen(line: Line) = runCatching { tactic(past, line, 0)?.kind }.getOrNull()
        if (ply.label in badLabels && ply.best.isNotEmpty() && ply.best != move)
            seen(Line(ply.best, ply.before, listOf(ply.best)))?.let { themes.add(it to false) }
        if (ply.label in listOf("Best", "Great", "Brilliant"))
            seen(Line(move, ply.after, listOf(move) + ply.pv))?.let { themes.add(it to true) }
        themes.map { same(it.first) to it.second }.distinct().map { Decision(g.time, colour, it.first, it.second, key) }
    }
}
}.distinctBy { Triple(it.key, it.theme, it.success) }

/** Trend and confidence of each weakness, reusing the per-game rules. colour null means both. */
fun weaknesses(games: List<Record>, events: List<Decision>, analysed: Set<Long>, colour: Int?): List<Weakness> =
    growth(games.filter { g -> g.time in analysed && (colour == null || (if (colour == 0) g.white else g.black) == "You") }
        .sortedBy { it.time }.map { g -> events.filter { it.time == g.time && !it.success }.map { it.theme }.toSet() })

/** Purpose of each move along the engine's main line, ending with what it achieves. */
fun pvSteps(line: List<String>, pv: List<String>, score: Int, replies: List<Line>): List<Step> {
    val moves = mutableListOf<String>()
    for (m in pv.take(5)) { if (boardOf(line + moves).legalMoves().none { it.toString() == m }) break; moves.add(m) }
    if (moves.size < 2) return emptyList()
    val sharp = moves.indices.any { i ->
        val b = boardOf(line + moves.take(i))
        isCapture(b, b.legalMoves().first { it.toString() == moves[i] }) || boardOf(line + moves.take(i + 1)).isKingAttacked
    }
    if (!sharp) return emptyList()
    fun points(l: List<String>, white: Boolean): Int = balance(l).second * if (white) 1 else -1
    val white = boardOf(line).sideToMove.name == "WHITE"
    val start = points(line, white)
    val gain = points(line + moves, white) - start
    val gave = moves.indices.any { points(line + moves.take(it + 1), white) < start }
    val side = if (white) "White" else "Black"
    val mate = boardOf(line + moves).isMated
    val last = com.github.bhlangonijr.chesslib.Square.valueOf(moves.last().substring(2, 4).uppercase())
    val unfinished = !mate && see(boardOf(line + moves), last) > 0
    val outcome = when {
        mate -> "The line ends in checkmate."
        unfinished -> "The line stops in the middle of an exchange, so the material result is not settled."
        gain > 0 -> "By the end $side is $gain points of material ahead." + if (gave) " That is why giving material first works here." else ""
        gain < 0 -> "$side is still ${-gain} points down at the end, so the point is the position, not the material."
        else -> "Material ends level."
    } + if (kotlin.math.abs(score) > 9000) " The engine sees a forced mate." else " This is the engine's main line, not a forced sequence."
    return moves.indices.map { i ->
        val past = line + moves.take(i)
        val san = sanOf(past + moves[i]).last()
        val mover = if (boardOf(past).sideToMove.name == "WHITE") "White" else "Black"
        var note = "$mover plays $san" + why(past, moves[i]).let { r -> if (r.isEmpty()) "." else ": it " + r.joinToString(" and ").replace("your ", "its ") + "." }
        if (i == 1) replies.filter { r -> r.move != moves[1] && boardOf(past).legalMoves().any { it.toString() == r.move } }.take(2).let { others ->
            if (others.isNotEmpty()) note += " Other replies: " + others.joinToString(", ") {
                "${sanOf(past + it.move).last()} (${evalText(whiteView(it.score, past.size))})" } + "."
        }
        if (i == moves.lastIndex) note += " $outcome"
        Step("Line ${i + 1}: $san", san, past, listOf(moves[i].take(4)), 0xD09B4DFF, note = note)
    }
}
