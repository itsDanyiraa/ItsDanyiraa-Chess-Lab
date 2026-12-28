package com.itsdanyiraa.chesslab

enum class Level(val label: String, val skill: Int, val go: String) {
    BEGINNER("Beginner", 0, "depth 1"), EASY("Easy", 3, "depth 4"),
    MEDIUM("Medium", 8, "depth 8"), HARD("Hard", 14, "depth 12"),
    MAX("Maximum", 20, "movetime 2000")
}

data class Reply(val move: String, val eval: String)

/** UCI client for the bundled Stockfish process. Call think() off the main thread. */
class Engine(private val dir: String) {
    @Volatile private var process: Process? = null
    @Volatile private var closed = false

    private fun send(p: Process, command: String) {
        p.outputStream.write("$command\n".toByteArray())
        p.outputStream.flush()
    }

    @Synchronized
    fun think(moves: List<String>, level: Level): Reply {
        check(!closed) { "engine closed" }
        val p = process ?: ProcessBuilder("$dir/libstockfish.so").redirectErrorStream(true).start()
            .also { process = it; send(it, "uci"); read(it, "uciok") {}; send(it, "setoption name Hash value 32") }
        send(p, "setoption name Skill Level value ${level.skill}")
        send(p, "isready")
        read(p, "readyok") {}
        send(p, "position startpos" + if (moves.isEmpty()) "" else " moves " + moves.joinToString(" "))
        send(p, "go ${level.go}")
        var eval = ""
        val best = read(p, "bestmove") { line -> parseEval(line, moves.size % 2 == 0)?.let { eval = it } }
        return Reply(best.split(" ")[1], eval)
    }

    private val readers = HashMap<Process, java.io.BufferedReader>()

    private fun read(p: Process, until: String, onLine: (String) -> Unit): String {
        val reader = readers.getOrPut(p) { p.inputStream.bufferedReader() }
        while (true) {
            val line = reader.readLine() ?: error("engine stopped")
            if (line.startsWith(until)) return line
            onLine(line)
        }
    }

    fun close() {
        closed = true
        process?.destroy()
    }
}

/** UCI scores are for the side to move; convert them to White's point of view. */
fun parseEval(line: String, whiteToMove: Boolean): String? {
    val match = Regex("score (cp|mate) (-?\\d+)").find(line) ?: return null
    val (type, number) = match.destructured
    val value = number.toInt() * if (whiteToMove) 1 else -1
    return if (type == "mate") "mate ${value}" else "%+.2f".format(java.util.Locale.US, value / 100.0)
}
