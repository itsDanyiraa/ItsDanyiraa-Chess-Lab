package com.itsdanyiraa.chesslab

/** Something true about your saved games against her, or null if there are none. */
fun memory(games: List<Record>): String? {
    val mine = games.filter { it.white == "Chery Tina" || it.black == "Chery Tina" }
    if (mine.isEmpty()) return null
    val common = mine.map { opening(it.moves) }.filter { it != "Not recognised" }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }
    if (common != null && common.value >= 3 && mine.size % 2 == 0)
        return "The ${common.key} again? It's in ${common.value} of our ${mine.size} saved games."
    val last = mine.last()
    if (last.result == "1/2-1/2") return "We drew last time. I want a result today."
    val youWon = (last.result == "1-0") == (last.black == "Chery Tina")
    return if (youWon) "You beat me last time. I've been thinking about it." else "I took the last one. Ready for revenge?"
}
