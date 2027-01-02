package com.itsdanyiraa.chesslab

/** elo: UCI_Elo (Stockfish accepts 1320+). Below that, a move within `slack` centipawns is picked. */
enum class Level(private val title: String, val elo: Int, val slack: Int = 0, val depth: Int = 0) {
    L1("Beginner", 300, 600, 1), L2("Novice", 500, 350, 1), L3("Casual", 700, 220, 2),
    L4("Learner", 900, 130, 2), L5("Club Starter", 1100, 70, 3), L6("Club Player", 1320),
    L7("Intermediate", 1500), L8("Advanced", 1700), L9("Expert", 1900),
    L10("Master", 2100), L11("Grandmaster", 2300), L12("Maximum", 2500);
    val label get() = "$title (target ${if (this == L6) 1300 else elo}${if (this == L12) "+" else ""} Elo)"
}

/** score is in centipawns for the side to move. */
data class Line(val move: String, val score: Int, val pv: List<String> = emptyList())

fun parseScore(line: String): Int? {
    val (type, number) = Regex("score (cp|mate) (-?\\d+)").find(line)?.destructured ?: return null
    val n = number.toInt()
    return if (type == "cp") n else if (n > 0) 10000 - n else -10000 - n
}

/**
 * A search stopped by the clock can end on a provisional "lowerbound" or "upperbound" report, whose line is
 * cut to a move or two. It only counts when there is no completed line for that rank.
 */
fun keeps(info: String, haveLine: Boolean) = !haveLine || (" lowerbound " !in info && " upperbound " !in info)

/** UCI client for the bundled Stockfish process. Call off the main thread. */
class Engine(private val dir: String) {
    @Volatile private var process: Process? = null
    @Volatile private var closed = false
    private var reader: java.io.BufferedReader? = null

    private fun send(command: String) {
        process!!.outputStream.apply { write("$command\n".toByteArray()); flush() }
    }

    private fun read(until: String, onLine: (String) -> Unit = {}): String {
        while (true) {
            val line = reader!!.readLine() ?: error("engine stopped")
            if (line.startsWith(until)) return line
            onLine(line)
        }
    }

    /** Returns the engine's best move, plus the top line of each MultiPV. */
    private fun search(moves: List<String>, options: Map<String, Any>, go: String): Pair<String, List<Line>> {
        check(!closed) { "engine closed" }
        // Android can end the engine while the app is in the background.
        if (process?.isAlive == false) process = null
        if (process == null) {
            process = ProcessBuilder("$dir/libstockfish.so").redirectErrorStream(true).start()
            reader = process!!.inputStream.bufferedReader()
            // close() may have run while the process was starting.
            if (closed) { process?.destroy(); error("engine closed") }
            send("uci"); read("uciok"); send("setoption name Hash value 32")
        }
        options.forEach { (name, value) -> send("setoption name $name value $value") }
        send("isready"); read("readyok")
        send(position(moves))
        send("go $go")
        val lines = sortedMapOf<Int, Line>()
        val best = read("bestmove") { text ->
            val score = parseScore(text)
            val pv = text.substringAfter(" pv ", "").substringBefore(" ")
            val rank = Regex("multipv (\\d+)").find(text)?.groupValues?.get(1)?.toInt() ?: 1
            if (score != null && pv.isNotEmpty() && keeps(text, rank in lines))
                lines[rank] = Line(pv, score, text.substringAfter(" pv ").trim().split(" "))
        }.split(" ")[1]
        return best to lines.values.toList()
    }

    @Synchronized
    fun think(moves: List<String>, level: Strength, wing: String? = null, habits: Set<String> = emptySet()): String {
        // Check for a forced mate at full strength first, so a winning attack is finished.
        val full = top(moves).first()
        if (full.score > 9000 && 10000 - full.score <= level.reach) return full.move
        val weak = level.slack > 0
        val limited = level.limited
        val options = mapOf("Threads" to 1, "MultiPV" to if (weak) 20 else 1, "UCI_LimitStrength" to limited,
            "UCI_Elo" to level.elo.coerceIn(1320, 3190))
        val go = if (weak) "depth ${level.depth}" else "movetime ${if (limited) 1000 else 2000}"
        val (best, lines) = search(moves, options, go)
        // Above 1320: swap only between the chosen move and candidates the full search rates about the same.
        if (!weak && limited) {
            val candidates = top(moves)
            val chosen = candidates.firstOrNull { it.move == best } ?: return best
            return wary(candidates, moves, wing) { pool ->
                val style = talPick(pool, moves, chosen.move, habits)
                pool.first { it.move == style }
            }.move
        }
        if (!weak || lines.isEmpty()) return best
        return humanPick(moves, lines, level.slack) { near ->
            wary(near, moves, wing) { pool -> pool.first { it.move == talPick(pool, moves, pool.first().move, habits, 30) } }
        }
    }

    /**
     * The one Arena search, used for both sides: no rating, style filter or substitute move. The line
     * carries the engine's expected continuation, which Tina only reads to explain the move.
     */
    @Synchronized
    fun best(moves: List<String>): Line {
        val (move, lines) = search(moves, fullStrengthOptions(Runtime.getRuntime().availableProcessors()), FULL_STRENGTH_GO)
        return lines.firstOrNull { it.move == move } ?: Line(move, lines.firstOrNull()?.score ?: 0, listOf(move))
    }

    fun full(moves: List<String>): String = best(moves).move

    /** See [steadied]. Costs a search only when the move really does go back on itself. */
    @Synchronized
    fun steady(moves: List<String>, chosen: String): String =
        steadied(moves, chosen, top(moves)) { -top(moves + it).first().score }

    private val cache = HashMap<String, List<Line>>()

    /** Full-strength top lines, cached so a position is only searched once. */
    @Synchronized
    fun top(moves: List<String>): List<Line> = cache.getOrPut(moves.joinToString(" ")) {
        val (best, lines) = search(moves, mapOf("Threads" to 1, "MultiPV" to 3, "UCI_LimitStrength" to false), "depth 11")
        lines.ifEmpty { listOf(Line(best, 0)) }
    }

    fun analyse(moves: List<String>): Line = top(moves).first()

    fun close() {
        closed = true
        process?.destroy()
    }
}
