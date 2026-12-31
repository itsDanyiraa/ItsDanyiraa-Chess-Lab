package com.itsdanyiraa.chesslab

/** goal is "mate", "win" (promote or mate) or "draw" (hold for eight moves). You always play White. */
data class Exercise(val category: String, val fen: String, val goal: String, val intro: String, val hint: String)

val exercises = listOf(
    Exercise("King and pawn", "4k3/8/4K3/4P3/8/8/8/8 w - - 0 1", "win", "Your king is already in front. Bring that pawn home.", "Step the king aside and keep it ahead of the pawn."),
    Exercise("Pawn promotion", "8/8/7k/1P6/8/8/8/K7 w - - 0 1", "win", "Can his king catch your pawn? Count before you move.", "Picture the square the pawn draws to the last rank."),
    Exercise("Opposition", "4k3/8/8/4K3/8/4P3/8/8 w - - 0 1", "win", "This one is about who has to give way.", "Face his king with one square between, on his turn."),
    Exercise("King activity", "8/3k4/8/8/8/3K4/3P4/8 w - - 0 1", "win", "Pawns can wait. Kings can't.", "King forward first. Save the pawn move for later."),
    Exercise("Queen mate", "8/8/8/4k3/8/8/8/3QK3 w - - 0 1", "mate", "Box him in, then bring your king.", "Shrink his space with the queen, a knight's move away."),
    Exercise("Rook mate", "8/8/8/4k3/8/8/8/R3K3 w - - 0 1", "mate", "The rook cuts, the king pushes.", "Fence him off with the rook and walk your king up."),
    Exercise("Preventing stalemate", "7k/8/8/5K2/8/8/8/6Q1 w - - 0 1", "mate", "Easy to win, easier to throw away. Leave him a move until it's mate.", "Check what squares he has before every quiet move."),
    Exercise("Queen endgame", "4K3/8/8/8/8/8/4p1k1/Q7 w - - 0 1", "win", "Stop that pawn, then collect it.", "Use checks to force his king in front of the pawn."),
    Exercise("Rook endgame", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "win", "A classic. Your king needs shelter from those checks.", "Build a bridge: the rook goes to the fourth rank."),
    Exercise("Defence", "8/8/8/4k3/4p3/8/8/4K3 w - - 0 1", "draw", "You're a pawn down. Hold your ground.", "Stay in front, and face his king when it advances."))

/** true solved, false failed, null keep playing. score is from your side after your move. */
fun judge(goal: String, mated: Boolean, drawn: Boolean, score: Int, promoted: Boolean, made: Int): Boolean? = when (goal) {
    "mate" -> if (mated) true else if (drawn || score < 300) false else null
    "win" -> if (mated || (promoted && score >= 300)) true else if (drawn || score < 200) false else null
    else -> if (score < -200) false else if (drawn || made >= 8) true else null
}

/** attempts, solves, and the attempt on which it was first solved (0 if never). */
data class Drill(val attempts: Int = 0, val solved: Int = 0, val first: Int = 0) {
    fun started() = copy(attempts = attempts + 1)
    fun won() = copy(solved = solved + 1, first = if (first == 0) attempts else first)
    fun encode() = "$attempts,$solved,$first"
}

fun drill(text: String?): Drill = text?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 3 }
    ?.let { Drill(it[0], it[1], it[2]) } ?: Drill()

/** Unsolved and often tried first, then untried, then the lowest success rate. */
fun nextExercise(drills: List<Drill>): Int = drills.indices.minWith(compareBy<Int> {
    if (drills[it].solved == 0 && drills[it].attempts > 0) 0 else if (drills[it].attempts == 0) 1 else 2
}.thenBy { drills[it].solved.toDouble() / drills[it].attempts.coerceAtLeast(1) })

/** Kept beside Drill, under its own key, so progress saved by older versions reads unchanged. */
data class Tries(val misses: Int = 0, val retries: Int = 0, val assisted: Int = 0,
    val running: Boolean = false, val flawed: Boolean = false, val takenBack: Boolean = false) {
    fun missed() = copy(misses = misses + 1, running = true, flawed = true, takenBack = true)
    fun moved() = copy(retries = retries + if (takenBack) 1 else 0, running = true, takenBack = false)
    fun solved() = copy(assisted = assisted + if (flawed) 1 else 0).restarted()
    fun restarted() = copy(running = false, flawed = false, takenBack = false)
    fun encode() = listOf(misses, retries, assisted, if (running) 1 else 0, if (flawed) 1 else 0, if (takenBack) 1 else 0).joinToString(",")
}

fun tries(text: String?): Tries = text?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 6 }
    ?.let { Tries(it[0], it[1], it[2], it[3] == 1, it[4] == 1, it[5] == 1) } ?: Tries()

/** Mastery still means three solves without a wrong move, as it did before takebacks. */
fun mastered(drill: Drill, tries: Tries) = drill.solved - tries.assisted >= 3

/** Why the last move of `line` missed the goal. `reply` is the engine's best answer, if the game goes on. */
fun endgameMistake(goal: String, line: List<String>, reply: String?, pv: List<String> = emptyList()): String {
    val board = boardOf(line)
    val san = sanOf(line).last()
    if (board.isStaleMate) return "$san is stalemate: his king is not in check but has no legal move, so it's only a draw."
    if (board.isRepetition) return "$san repeats the position for the third time, which is a draw."
    if (board.isInsufficientMaterial) return "$san leaves too little material for anyone to mate."
    if (board.halfMoveCounter >= 100) return "$san runs into the fifty-move rule, which is a draw."
    val lost = if (goal == "draw") "no longer sees you holding the draw" else "no longer sees you winning this cleanly"
    if (reply == null || board.legalMoves().none { it.toString() == reply }) return "After $san the engine $lost."
    val next = line + reply
    val answer = sanOf(next).last()
    if (boardOf(next).isMated) return "$san allows $answer, which is checkmate."
    hanging(board)?.let { return "$san leaves your ${it.first} on ${it.second.name.lowercase()} able to be won. His best reply is $answer." }
    motifs(next).firstOrNull()?.let { return "$san allows $answer, which ${it.second}." }
    val move = board.legalMoves().first { it.toString() == reply }
    if (isCapture(board, move)) {
        val taken = board.getPiece(move.to)
        return "$san lets him play $answer, taking your ${if (taken.name == "NONE") "pawn" else taken.pieceType.name.lowercase()}."
    }
    val after = boardOf(next)
    // Direct opposition: kings two squares apart in a straight line, with you to move.
    val mine = after.getKingSquare(after.sideToMove).ordinal
    val his = after.getKingSquare(after.sideToMove.flip()).ordinal
    val files = kotlin.math.abs(mine % 8 - his % 8)
    val ranks = kotlin.math.abs(mine / 8 - his / 8)
    if (goal != "draw" && (files == 0 && ranks == 2 || ranks == 0 && files == 2))
        return "After $san, $answer takes the opposition: it's your move and your king has to give way."
    // Otherwise, see whether the engine's own line takes one of your pieces for nothing.
    runCatching {
        val replay = boardOf(line)
        for ((i, uci) in pv.take(8).withIndex()) {
            val step = replay.legalMoves().first { it.toString() == uci }
            val taken = replay.getPiece(step.to)
            replay.doMove(step)
            if (i % 2 == 0 && taken.name != "NONE" && see(replay, step.to) == 0)
                return "After $san, his best reply is $answer, and in the engine's line you lose your ${taken.pieceType.name.lowercase()}."
        }
    }
    return "After $san, his best reply is $answer and the engine $lost."
}
