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
