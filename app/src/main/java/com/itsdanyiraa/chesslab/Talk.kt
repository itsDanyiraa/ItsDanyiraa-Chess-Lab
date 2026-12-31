package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Square

private fun worth(p: Piece) = if (p.name == "NONE") 0 else
    mapOf("PAWN" to 1, "KNIGHT" to 3, "BISHOP" to 3, "ROOK" to 5, "QUEEN" to 9)[p.pieceType.name] ?: 100

/** Material the side to move can win by capturing on sq, using legal moves only (so pins count). */
fun see(board: Board, sq: Square): Int {
    val victim = worth(board.getPiece(sq))
    val move = board.legalMoves().filter { it.to == sq }.minByOrNull { worth(board.getPiece(it.from)) } ?: return 0
    board.doMove(move)
    val gain = maxOf(0, victim - see(board, sq))
    board.undoMove()
    return gain
}

/** The most valuable loss the side to move can inflict, as (piece name, square). */
fun hanging(board: Board): Pair<String, Square>? = Square.entries
    .filter { it.name != "NONE" && board.getPiece(it).name != "NONE" &&
        board.getPiece(it).pieceSide != board.sideToMove && board.getPiece(it).pieceType.name != "KING" }
    .map { it to see(board, it) }.filter { it.second > 0 }
    .maxByOrNull { it.second }?.let { board.getPiece(it.first).pieceType.name.lowercase() to it.first }

/** What the opponent threatens while it is your turn. */
fun threat(board: Board): Pair<String, Square>? {
    if (board.isKingAttacked()) return null
    val parts = board.fen.split(" ").toMutableList()
    parts[1] = if (parts[1] == "w") "b" else "w"
    parts[3] = "-"
    return hanging(Board().apply { loadFromFen(parts.joinToString(" ")) })
}

private val lines = mapOf(
    "arena_great" to listOf("Now that's a move I'm happy with.", "Oh, I really like that one.", "There it is. I knew something was there.",
        "That felt good.", "Watch this one closely."),
    "arena_mistake" to listOf("That wasn't my best decision.", "Ugh. I wanted that one back the moment I played it.",
        "Careless of me.", "No excuses, I misjudged that.", "Right. Now I have to repair it."),
    "arena_lost" to listOf("Well... I didn't see that coming.", "That hurts. Stay with me.", "Okay, that was sharp.",
        "I gave ground there.", "Not how I pictured this."),
    "arena_chance" to listOf("Wait, I think I see something.", "That's an opening for me.", "Thank you. I can use that.",
        "Now we have something to work with."),
    "arena_pressure" to listOf("Okay, I need to be careful here.", "This is getting tight.", "Deep breath. Defence first.",
        "No heroics for a few moves."),
    "end_win" to listOf("You got me. I want a rematch.", "That was yours from start to finish. Well played.",
        "Fine, you win this round. I'm taking notes.", "Nicely done. I didn't make it easy, did I?"),
    "end_lose" to listOf("That one is mine. Want to see where it turned?", "Good fight. Let's find the moment together.",
        "I win this time, but you had ideas.", "Don't frown. Every loss leaves a clue."),
    "end_draw" to listOf("Even. Neither of us would blink.", "A draw. We both have something to prove next time.",
        "Honours shared. Shall we settle it?"),
    "end_mate" to listOf("What a finish."),
    "puzzleThink" to listOf("Let me check that move for you.", "Hmm, let's see if that's the right one.",
        "Interesting move! Let's analyse it.", "I'm checking the position. Give me a moment!",
        "Hold that thought while I test it.", "Let me follow that idea through."),
    "puzzleRight" to listOf("Correct!", "That's the one.", "Nicely found.", "Yes, that works.",
        "Good eye. You solved it.", "Better than the game move. Well done.", "Exactly what the position needed."),
    "puzzleWrong" to listOf("Not this one. Look at checks, then captures.", "Close, but there's something stronger.",
        "That lets a chance slip. Try again.", "Not quite. What is left unprotected?",
        "Pause and count attackers and defenders.", "No rush. Have another look."),
    "puzzleStuck" to listOf("I couldn't check that move, so I won't guess. Try it again.",
        "Something went wrong while I was checking. Give it another try."),
    "brilliant" to listOf("Wow! A real sacrifice, and it works!", "Brilliant! I did not expect you to give that up.", "What a move! That takes courage."),
    "great" to listOf("Great find! That was the one move that really worked.", "Excellent judgement, the alternatives were much weaker.", "Great move! You saw the key idea."),
    "book" to listOf("A well-known opening move.", "Straight from opening theory.", "You know your openings!"),
    "fork" to listOf("Careful, there's a fork waiting for you.", "Watch out: two of your pieces can be hit at once.", "Think about double attacks here."),
    "pin" to listOf("Watch out for a pin.", "One of your pieces could get stuck in front of a bigger one.", "Check your lines, a pin is possible."),
    "skewer" to listOf("Careful, a skewer is possible.", "Two pieces on one line can be trouble.", "Look at what stands behind your big piece."),
    "discovered" to listOf("Beware of a discovered attack.", "Something is hiding behind one of those pieces.", "A piece stepping aside could surprise you."),
    "queen" to listOf("Oh no! Your queen is under attack!", "Careful! Your queen can be captured!",
        "Wait! Your opponent is threatening your queen.", "Your queen is in trouble. Do something!",
        "That's dangerous! Your opponent can win your queen.", "Oops! You might lose your queen here."),
    "rook" to listOf("Watch out, your rook can be won!", "Your rook is in real danger.",
        "Hold on! That rook needs help.", "A whole rook is at stake here.", "Uh-oh, they're eyeing your rook, and it counts."),
    "bishop" to listOf("Careful, you could lose your bishop.", "Your bishop is in trouble!",
        "Hmm, that bishop can be picked off.", "Don't let your bishop slip away.", "Your bishop needs a rescue."),
    "knight" to listOf("Careful, your knight can be won!", "Your knight is in a tight spot.",
        "Wait, check on your knight.", "That knight could be lost.", "Your knight needs backup."),
    "pawn" to listOf("A pawn of yours can be won.", "Keep an eye on your pawns, one is loose.",
        "Small warning: a pawn is up for grabs.", "Your opponent can grab a pawn.", "One of your pawns needs support."),
    "mated" to listOf("Danger! Your king can be checkmated!", "Stop and look at your king. This is serious!",
        "Your king is in real trouble here."),
    "missmate" to listOf("Oh! There was a checkmate in that position.", "You had a mating chance. Look for checks first!",
        "So close! A forced mate was there."),
    "miss" to listOf("You had a big chance there. Check every capture.", "An opportunity slipped by. Look for forcing moves.",
        "There was something juicy in that position!"),
    "weak" to listOf("Hmm, there was something stronger.", "Not quite. Think about checks, captures and threats.",
        "That gives a little ground. Look around the board again.", "Take your time, your position can do better.",
        "I think you missed an idea there."),
    "best" to listOf("Spot on!", "Lovely, that's the top move.", "Sharp eyes!", "Exactly what I'd fear!", "Beautifully played."),
    "good" to listOf("Nice idea. Let's see what happens.", "Solid move!", "I like that. My turn!",
        "Sensible and calm.", "Good, you're keeping things together."))

private val used = HashMap<String, Int>()

/** Cycles through every variation before repeating one. */
fun say(key: String): String {
    val n = used.getOrDefault(key, (0..99).random())
    used[key] = n + 1
    return lines.getValue(key).let { it[n % it.size] }
}

/** Coaching after your move. `moves` ends with it; scores are from your side. Never names a better move. */
fun coach(moves: List<String>, label: String, before: Int, after: Int, reply: String): String {
    if (label in listOf("Brilliant", "Great", "Book")) return say(label.lowercase())
    if (label == "Best") return say("best")
    if (label == "Excellent" || label == "Good") return say("good")
    if (after < -9000) return say("mated")
    if (before > 9000) return say("missmate")
    if (reply.isNotEmpty()) motifs(moves + reply).firstOrNull()?.let { return say(it.first) }
    val loss = hanging(boardOf(moves))
    return say(loss?.first ?: if (label == "Missed Win") "miss" else "weak")
}

private val openings = listOf("e2e4 e7e5 g1f3 b8c6 f1b5" to "Ruy Lopez", "e2e4 e7e5 g1f3 b8c6 f1c4" to "Italian Game",
    "e2e4 e7e5 g1f3 b8c6 d2d4" to "Scotch Game", "e2e4 e7e5 f2f4" to "King's Gambit", "e2e4 e7e5" to "Open Game",
    "e2e4 c7c5" to "Sicilian Defence", "e2e4 e7e6" to "French Defence", "e2e4 c7c6" to "Caro-Kann Defence",
    "d2d4 d7d5 c2c4" to "Queen's Gambit", "d2d4 g8f6 c2c4 g7g6" to "King's Indian setup", "d2d4 d7d5" to "Closed Game",
    "c2c4" to "English Opening", "g1f3" to "Réti Opening")

fun opening(moves: List<String>) =
    openings.firstOrNull { (moves.joinToString(" ") + " ").startsWith(it.first + " ") }?.second ?: "Not recognised"

/** Review text for one move, from the board and the engine's lines. */
fun explainPlayed(moves: List<String>, label: String, best: String, reply: String, after: Int): String {
    val past = moves.dropLast(1)
    val text = StringBuilder(idea(past, moves.last()))
    val board = boardOf(moves)
    if (label in listOf("Inaccuracy", "Mistake", "Blunder", "Missed Win")) {
        if (after < -9000) text.append(" It allows a forced checkmate.")
        else hanging(board)?.let { text.append(" It leaves the ${it.first} on ${it.second.name.lowercase()} able to be won.") }
        if (best.isNotEmpty()) text.append("\nStronger: ${sanOf(past + best).last()}. ${idea(past, best)}")
    }
    if (reply.isNotEmpty()) {
        text.append("\nOpponent's best response: ${sanOf(moves + reply).last()}.")
        val danger = motifs(moves + reply)
        if (danger.isNotEmpty()) text.append(" It " + danger.joinToString(" and ") { it.second } + ".")
    }
    return text.toString()
}
