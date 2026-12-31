package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

private fun pool(text: String) = text.trim().lines().map { it.trim() }

/** Chery Tina treats every game as an experiment: curious, competitive, a little cheeky. */
private val voice = mapOf(
    "strong" to pool("""Okay, I didn't expect that.
        Oh, I'm not forgetting that one.
        You're making this rather difficult for me.
        Hmm. My hypothesis was that you'd miss that.
        Clean. Annoyingly clean.
        Oh, so we're playing properly today.
        No complaints from me. Annoyingly.
        Someone has been paying attention.
        Right. Time to actually concentrate.
        That changes my calculations."""),
    "mistake" to pool("""Are you planning something, or did I just get lucky?
        Wait, are you sure about that one?
        Interesting experiment. Risky, though.
        Ooh. I have questions about that.
        That might sting a little.
        Hmm. That looks suspicious to me.
        Bold. Let's find out if it's wise.
        I think something slipped past you.
        You may want that one back.
        Hmm, that's not how I'd have run the test."""),
    "missed" to pool("""There was something interesting hiding there.
        That position had more in it than you took.
        Phew. I was hoping you wouldn't look.
        An opportunity just walked past you.
        I'll pretend I didn't see that chance either.
        You left a good result on the bench."""),
    "youTake" to pool("""There goes my %s.
        Hey, I was using that %s.
        You really wanted my %s, didn't you?
        Fair enough, that %s was asking for it.
        Well spotted. My %s is retired.
        One %s fewer in my experiment."""),
    "tinaTakes" to pool("""I'll take that %s, thank you.
        Your %s was a little too generous.
        Collecting one %s, for research.
        I couldn't walk past that %s.
        That %s looks better on my side of the table.
        Did you still need that %s?"""),
    "myQueen" to pool("""Wait, my queen?
        Okay, that's a problem.
        Eyes off Her Majesty, please.
        I see you lining up my queen.
        Right, she needs a new address.
        You're going after the big one already?"""),
    "yourQueen" to pool("""Hey, your queen looks a little uncomfortable there.
        Have a look at your queen before anything else.
        I'd check on your queen, if I were you.
        Your queen and my pieces are getting acquainted.
        She can't stay there for free, you know.
        Small notice: your queen is in danger."""),
    "tinaCheck" to pool("""Check. Let's see how you handle this.
        Knock knock. That's check.
        Your king has a visitor.
        Check! Show me your escape plan.
        Time to move, Your Majesty. Check.
        Now we're getting somewhere. Check."""),
    "gotChecked" to pool("""Rude. Effective, but rude.
        Oh, bothering my king now?
        Noted. My king would like some privacy.
        A check! You're feeling brave.
        Fine, I'll take a little walk."""),
    "defence" to pool("""Nice defence. That wasn't easy.
        You wriggled out of that one.
        I thought I had you there.
        Calm under pressure. Respect.
        There goes my trap."""),
    "streak" to pool("""Three good ones in a row. Who trained you?
        You're on a run, and I don't love it.
        You're finding your rhythm, aren't you?
        Consistent today, aren't you?
        Alright, I'm officially paying attention."""),
    "youAhead" to pool("""You're in a comfortable spot now. Don't nap.
        I'm running short of good options.
        The results favour you, for the moment.
        You've got the initiative. I want it back.
        This experiment is not going my way."""),
    "tinaAhead" to pool("""I'm starting to like this position.
        You've got some defending to do.
        The data is leaning my way.
        Think hard. You can still turn this around.
        I have the upper hand, but I've seen comebacks."""),
    "idle" to pool("""Take your time. I'm comfortable.
        Your turn. Impress me.
        I'm curious what you'll try.
        Quiet position. Those are sneaky."""),
    "tinaWins" to pool("""Checkmate. Good experiment, shall we repeat it?
        That's mate. You made me work, though.
        Checkmate! Come and find your revenge."""),
    "youWin" to pool("""Checkmate. You earned that one.
        Well. My hypothesis was completely wrong.
        You got me. Rematch, please."""),
    "comeback" to pool("""From that position? What a comeback.
        I had you, and you escaped with the whole game. Superb."""),
    "resign" to pool("""Stopping the experiment early? We'll run it again.
        A tactical retreat. See you in the next one.
        Fair. Some positions aren't worth the suffering."""),
    "draw" to pool("""A draw. The data is inconclusive.
        Nobody blinked. Again?
        Even result. I want a tiebreak."""))

class Persona {
    private val recent = ArrayDeque<String>()
    private val lastPly = HashMap<String, Int>()
    private var last = ""
    private var good = 0
    private var wasBehind = false

    /** null means she stays quiet. A line can return only after many others have been used. */
    fun say(key: String, ply: Int, gap: Int = 6, chance: Double = 1.0, piece: String = ""): String? {
        val previous = lastPly[key]
        if (gap > 0 && (key == last || previous != null && ply >= previous && ply - previous < gap)) return null
        if (Math.random() >= chance) return null
        val all = voice.getValue(key)
        val line = all.filter { it !in recent }.ifEmpty { all }.random()
        recent.addLast(line)
        if (recent.size > 40) recent.removeFirst()
        lastPly[key] = ply
        last = key
        return line.replace("%s", piece)
    }

    /** Reaction to your move as (text, important). `score` is from your side. */
    fun yourMove(moves: List<String>, label: String, score: Int, teach: () -> String): Pair<String, Boolean>? {
        val ply = moves.size
        val past = moves.dropLast(1)
        val board = boardOf(moves)
        val to = Square.valueOf(moves.last().substring(2, 4).uppercase())
        val taken = boardOf(past).getPiece(to)
        val fine = label in listOf("Brilliant", "Great", "Best", "Excellent", "Good", "Book")
        good = if (fine) good + 1 else 0
        if (score >= 300) wasBehind = true
        if (label == "Missed Win") return listOfNotNull(say("missed", ply, 0), teach()).joinToString(" ") to true
        if (label == "Blunder" || label == "Mistake" || label == "Inaccuracy")
            return listOfNotNull(say("mistake", ply, 4, 0.7), teach()).joinToString(" ") to (label != "Inaccuracy")
        val text = (if (threat(board)?.first == "queen") say("myQueen", ply) else null)
            ?: (if (label == "Brilliant" || label == "Great") say("strong", ply, 0) else null)
            ?: (if (taken.name != "NONE" && see(board, to) == 0)
                say("youTake", ply, 4, 0.8, taken.pieceType.name.lowercase()) else null)
            ?: (if (board.isKingAttacked()) say("gotChecked", ply, 6, 0.7) else null)
            ?: (if (fine && threat(boardOf(past)) != null) say("defence", ply, 12, 0.4) else null)
            ?: (if (score >= 300) say("youAhead", ply, 20) else null)
            ?: (if (good >= 3) say("streak", ply, 16, 0.6) else null)
            ?: (if (label == "Best") say("strong", ply, 8, 0.25) else null)
        return text?.let { it to false }
    }

    /** Reaction to her own move; `moves` ends with it. */
    fun herMove(moves: List<String>, yourScore: Int): Pair<String, Boolean>? {
        val ply = moves.size
        val board = boardOf(moves)
        val to = Square.valueOf(moves.last().substring(2, 4).uppercase())
        val taken = boardOf(moves.dropLast(1)).getPiece(to)
        if (board.isMated()) return say("tinaWins", ply, 0)!! to true
        val danger = threat(board)
        if (board.isKingAttacked()) return say("tinaCheck", ply, 0)!! to true
        if (danger?.first == "queen") return say("yourQueen", ply, 0)!! to true
        if (danger != null && danger.first != "pawn") return com.itsdanyiraa.chesslab.say(danger.first) to true
        val text = (if (taken.name != "NONE" && see(board, to) == 0)
            say("tinaTakes", ply, 4, 0.8, taken.pieceType.name.lowercase()) else null)
            ?: (if (yourScore <= -300) say("tinaAhead", ply, 20) else null)
            ?: say("idle", ply, 16, 0.07)
        return text?.let { it to false }
    }

    fun ending(moves: List<String>, resigned: Boolean, mated: Boolean, youWon: Boolean): String = say(
        when {
            resigned -> "resign"
            !mated -> "draw"
            !youWon -> "tinaWins"
            wasBehind -> "youWin"
            moves.size > 60 -> "comeback"
            else -> "youWin"
        }, moves.size, 0)!!
}
