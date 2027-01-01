package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/** Tina is always at the bottom: the board turns when she has Black. */
fun arenaTurned(tinaWhite: Boolean) = !tinaWhite

/** Rotates her wording and keeps a lesson from coming back too soon. One per exhibition game. */
class Voice(private val start: Int = 0) {
    private val used = HashMap<String, Int>()
    private val taught = HashMap<String, Int>()
    var spokeAt = -99

    fun pick(key: String, vararg options: String): String {
        val n = used.getOrDefault(key, start)
        used[key] = n + 1
        return options[n % options.size]
    }

    fun lesson(key: String, ply: Int, vararg options: String): String {
        // Each wording is taught once in a game.
        val told = used.getOrDefault("lesson $key", 0)
        val last = taught[key]
        if (told >= options.size || last != null && ply - last < 12) return ""
        taught[key] = ply
        return " " + pick("lesson $key", *options)
    }
}

private val centre = listOf("D4", "E4", "D5", "E5")
private val slips = listOf("Mistake", "Blunder", "Missed Win")

private fun points(piece: Piece) = if (piece.name == "NONE") 0 else
    mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[piece.pieceType.name] ?: 100
private fun kind(piece: Piece) = piece.pieceType.name.lowercase()
private fun at(square: Square) = square.name.lowercase()
private fun squares() = Square.entries.filter { it.name != "NONE" }
private fun attacks(board: Board, from: Square, target: Square, side: Side) =
    board.squareAttackedBy(target, side) and from.bitboard != 0L

/** No enemy pawn on this file or a neighbouring one can still block or capture it. */
private fun passed(board: Board, square: Square, side: Side) = squares().none {
    val p = board.getPiece(it)
    p.name != "NONE" && p.pieceType.name == "PAWN" && p.pieceSide != side &&
        kotlin.math.abs(it.ordinal % 8 - square.ordinal % 8) <= 1 &&
        (if (side == Side.WHITE) it.ordinal / 8 > square.ordinal / 8 else it.ordinal / 8 < square.ordinal / 8)
}

private fun pawnsOnFile(board: Board, file: Int, side: Side) = squares().count {
    it.ordinal % 8 == file && board.getPiece(it).name == "${side.name}_PAWN"
}

/**
 * Her reason in her own words: what she did, why, and what to watch. Every claim is read off the board
 * or the engine lines already computed. `after` is from her side. null means she has nothing worth saying.
 */
fun tinaExplains(past: List<String>, uci: String, lines: List<Line>, label: String = "Best",
    reply: Line? = null, after: Int = 0, voice: Voice = Voice()): String? {
    val before = boardOf(past)
    val move = before.legalMoves().first { it.toString() == uci }
    val next = past + uci
    val now = boardOf(next)
    val ply = next.size
    if (now.isMated) return "That's checkmate."
    if (isOver(now)) return null
    val piece = before.getPiece(move.from)
    val me = piece.pieceSide
    val them = me.flip()
    val name = kind(piece)
    val to = at(move.to)
    fun said(text: String): String {
        voice.spokeAt = ply
        val only = lines.size > 1 && lines[0].move == uci && lines[0].score - lines[1].score >= 100
        return if (only && label !in slips) "$text Everything else looked clearly worse." else text
    }

    // A real mistake is never dressed up as a plan.
    if (label in slips) {
        val answer = reply?.move?.takeIf { r -> now.legalMoves().any { it.toString() == r } }
        if (answer != null && boardOf(next + answer).isMated)
            return said("That was a serious mistake: ${sanOf(next + answer).last()} now mates me." +
                voice.lesson("king", ply, "Every check deserves a look first."))
        hanging(now)?.let { (what, square) ->
            return said(voice.pick("slip", "That was a slip: my $what on ${at(square)} can be won.",
                "I got that wrong. Stockfish can win my $what on ${at(square)} now.") +
                voice.lesson("loose", ply, "Leaving a piece loose is the thing to avoid."))
        }
        if (answer != null) motifs(next + answer).firstOrNull()?.let {
            val san = sanOf(next + answer).last()
            return said("That was inaccurate. Stockfish has $san, which ${it.second}.")
        }
        val best = lines.firstOrNull()?.move
        if (best != null && best != uci) why(past, best).firstOrNull()?.let {
            return said("I had better: ${sanOf(past + best).last()}, which ${it.replace("your ", "my ")}.")
        }
        return said(voice.pick("vague", "That wasn't accurate. Nothing drops at once, but the engine likes my position less.",
            "Not my best. It costs no material right away, but I've given up some ground."))
    }

    val exposed = see(now, move.to)
    val loose = hanging(now)
    if (label == "Brilliant" && loose != null)
        return said("I'm knowingly leaving my ${loose.first} on ${at(loose.second)} to be taken. The engine says it holds up." +
            voice.lesson("sacrifice", ply, "A gift like this usually opens something up."))

    val check = now.isKingAttacked
    val start = if (check) "Check. " else ""

    if (isCapture(before, move)) {
        val target = before.getPiece(move.to)
        val what = if (target.name == "NONE") "pawn" else kind(target)
        val gain = if (target.name == "NONE") 1 else points(target)
        val recapture = past.isNotEmpty() && past.last().substring(2, 4) == to && boardOf(past.dropLast(1)).let { b ->
            isCapture(b, b.legalMoves().first { it.toString() == past.last() })
        }
        val elsewhere = loose != null && loose.second != move.to
        if (recapture) return if (!check && ply - voice.spokeAt < 4) null
            else said(start + voice.pick("back", "I'm taking back on $to.", "And I recapture on $to."))
        if (!elsewhere && exposed == 0) return said(start + voice.pick("win", "I'm winning Stockfish's $what on $to: taking back doesn't pay for Stockfish.",
            "That $what on $to was not defended well enough, so I take it.") +
            voice.lesson("count", ply, "Counting attackers and defenders settles these.",
                "It pays to picture every capture on that square."))
        if (!elsewhere && gain == exposed) return said(start + "I'm offering a trade on $to, my $name for Stockfish's $what." +
            if (after >= 150) voice.lesson("trade", ply, "A side that's ahead usually wins more easily after trades.") else "")
        if (!elsewhere && gain > exposed) return said(start + "I'm giving my $name for Stockfish's $what on $to, which favours me on material.")
        return said(start + "I'm taking the $what on $to, though Stockfish has something to take in return.")
    }

    val tactic = motifs(next).firstOrNull { it.first == "discovered" || exposed == 0 }
    if (tactic != null) {
        if (tactic.first == "discovered") {
            val arrow = Regex("\\(([a-h][1-8]) to ([a-h][1-8])\\)").find(tactic.second)!!.groupValues
            val back = now.getPiece(Square.valueOf(arrow[1].uppercase()))
            val hit = now.getPiece(Square.valueOf(arrow[2].uppercase()))
            return said(start + "Moving my $name opens a line: my ${kind(back)} on ${arrow[1]} now attacks Stockfish's ${kind(hit)} on ${arrow[2]}." +
                voice.lesson("discovered", ply, "When a piece steps aside, look at what stood behind it."))
        }
        val text = "${start}My $name on $to ${tactic.second.replace("the ", "Stockfish's ")}."
            .replace("Stockfish's pawn and Stockfish's pawn", "two of Stockfish's pawns")
        return said(text + when (tactic.first) {
            "fork" -> voice.lesson("fork", ply, "Two targets, one move: both can't always be saved.",
                "Watch for squares that hit two pieces at once.")
            "pin" -> voice.lesson("pin", ply, "A pinned piece is a poor defender, so see what it was guarding.",
                "Before moving the pinned piece, check what is behind it.")
            else -> voice.lesson("skewer", ply, "If the front piece moves, look at what it leaves behind.")
        })
    }
    if (check) return said(voice.pick("check", "Check. Let's see how Stockfish gets its king out of that.",
        "Check from my $name. Stockfish has to deal with that first."))

    val castles = piece.pieceType.name == "KING" && kotlin.math.abs(move.from.ordinal % 8 - move.to.ordinal % 8) == 2
    if (castles) return said("I castle, moving my king off the centre and bringing a rook towards it." +
        voice.lesson("castle", ply, "An uncastled king is easier to attack once the centre opens."))
    if (before.isKingAttacked) return if (ply - voice.spokeAt < 4) null else said(voice.pick("escape", "That gets me out of check.", "I deal with Stockfish's check first."))

    val danger = threat(before)
    if (danger != null && danger.second == move.from && exposed == 0 && loose == null)
        return said(voice.pick("move away", "My $name was in danger, so it goes to $to, where taking it doesn't pay.",
            "Stockfish was about to win my $name. On $to it is safe."))
    if (danger != null && danger.second != move.from && loose == null) {
        val square = danger.second
        val help = if (attacks(now, move.to, square, me)) "I'm backing up my ${danger.first} on ${at(square)}, which Stockfish could have won."
            else "That takes care of the threat to my ${danger.first} on ${at(square)}."
        return said(help + voice.lesson("defend", ply, "An attacked piece can move, be defended, or have the line blocked."))
    }

    // Something new that she can win next turn, attacked by the piece that just moved.
    val aim = threat(now)
    if (aim != null && exposed == 0 && aim.second != hanging(before)?.second && attacks(now, move.to, aim.second, me))
        return said(voice.pick("threat", "My $name on $to now threatens Stockfish's ${aim.first} on ${at(aim.second)}.",
            "I'm eyeing Stockfish's ${aim.first} on ${at(aim.second)} from $to. It needs an answer.") +
            voice.lesson("threat", ply, "The next capture is always the thing to look for."))

    if (exposed > 0) return null
    val pawn = piece.pieceType.name == "PAWN"
    val relative = if (me == Side.WHITE) move.to.ordinal / 8 else 7 - move.to.ordinal / 8
    if (pawn && relative >= 3 && passed(now, move.to, me))
        return said("My pawn on $to is passed: none of Stockfish's pawns can stop it on the way." +
            voice.lesson("passed", ply, "Put a piece in front of a passed pawn early."))
    val enemyPawns = squares().filter { now.getPiece(it).name == "${them.name}_PAWN" && attacks(now, move.to, it, me) }
    if (pawn && enemyPawns.isNotEmpty())
        return said("I'm challenging Stockfish's pawn on ${at(enemyPawns.first())} with my pawn." +
            voice.lesson("break", ply, "Pawn exchanges open lines, so the better placed pieces gain from them."))

    // Routine moves: a short note, and not one after another.
    if (ply - voice.spokeAt < 4) return null
    val file = move.to.ordinal % 8
    if (piece.pieceType.name == "ROOK" && move.from.ordinal % 8 != file && pawnsOnFile(now, file, me) == 0) {
        val open = if (pawnsOnFile(now, file, them) == 0) "open" else "half-open"
        return said("My rook takes the $open ${to[0]}-file." + voice.lesson("file", ply, "Rooks work best on files without their own pawns."))
    }
    val isolated = enemyPawns.firstOrNull { s ->
        listOf(s.ordinal % 8 - 1, s.ordinal % 8 + 1).filter { it in 0..7 }.all { pawnsOnFile(now, it, them) == 0 }
    }
    if (isolated != null) return said("I'm putting pressure on Stockfish's pawn on ${at(isolated)}, which has no neighbouring pawn to guard it.")
    val eyes = centre.map { Square.valueOf(it) }.filter { attacks(now, move.to, it, me) }.map { at(it) }
    val home = if (me == Side.WHITE) '1' else '8'
    if (past.size < 24 && piece.pieceType.name in listOf("KNIGHT", "BISHOP") && move.from.name[1] == home)
        return said(voice.pick("develop", "I'm developing my $name to $to", "My $name comes into the game on $to") +
            (if (eyes.isEmpty()) "." else ", where it watches ${eyes.joinToString(" and ")}.") +
            voice.lesson("develop", ply, "Pieces out first, attack second."))
    if (pawn && move.to.name in centre) return said("My pawn takes its share of the centre on $to." +
        voice.lesson("centre", ply, "Central pawns give pieces room and take squares from the other side."))
    fun central(s: Square) = maxOf(kotlin.math.abs(2 * (s.ordinal % 8) - 7), kotlin.math.abs(2 * (s.ordinal / 8) - 7))
    val bare = squares().none { now.getPiece(it).name.endsWith("QUEEN") }
    if (piece.pieceType.name == "KING" && bare && central(move.to) < central(move.from))
        return said("With the queens gone, my king heads towards the centre." +
            voice.lesson("king up", ply, "In endgames the king is a fighting piece."))
    return null
}

/** The other side's slip, when it really leaves something she can win. */
fun tinaSpots(past: List<String>, uci: String, label: String, voice: Voice): String? {
    if (label !in slips) return null
    val (what, square) = hanging(boardOf(past + uci)) ?: return null
    voice.spokeAt = past.size + 1
    return voice.pick("spot", "Stockfish slipped: its $what on ${at(square)} can be won.",
        "Look at ${at(square)}. Stockfish's $what is there for the taking.") +
        voice.lesson("loose", past.size + 1, "Loose pieces are what I hunt for.")
}

/** Her face and an optional exclamation. Scores are from her side. */
fun tinaFeels(current: Mood, label: String, tinaMoved: Boolean, before: Int, after: Int, inCheck: Boolean): Pair<Mood, String?> {
    val bad = label == "Blunder" || label == "Mistake" || label == "Missed Win"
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
    "Inaccuracy" -> "?!" to 0xFFB8860B; "Mistake" -> "?" to 0xFFE06C1F; "Missed Win", "Miss" -> "\u00D7" to 0xFF8E24AA
    else -> "??" to 0xFFD32F2F
}

fun labelName(label: String) = if (label == "Miss") "Missed Win" else label
