package com.itsdanyiraa.chesslab

import kotlin.math.pow
import kotlin.math.roundToInt

/** How the engine is configured. Below 1320 (Stockfish's UCI_Elo floor) it is weakened by hand. */
data class Strength(val elo: Int, val slack: Int, val depth: Int, val limited: Boolean, val reach: Int)

fun strengthFor(rating: Int): Strength {
    if (rating >= 1320) return Strength(rating.coerceAtMost(3190), 0, 0, true, 99)
    val points = listOf(300 to 450, 500 to 250, 700 to 180, 900 to 120, 1100 to 80, 1320 to 40)
    val r = rating.coerceAtLeast(300)
    val (low, high) = points.zipWithNext().first { r <= it.second.first }
    val slack = low.second + (high.second - low.second) * (r - low.first) / (high.first - low.first)
    // Six plies is enough to see a simple capture and recapture.
    return Strength(1320, slack, 6, false, if (r < 700) 1 else if (r < 1100) 2 else 3)
}

fun Level.strength() = when {
    this == Level.L12 -> Strength(elo, 0, 0, false, 99)
    slack > 0 -> strengthFor(elo).copy(reach = mateReach(this))
    else -> Strength(elo, 0, 0, true, 99)
}

const val PROVISIONAL_GAMES = 20

/** Elo update. score is 1 win, 0.5 draw, 0 loss; larger steps while provisional. */
fun newRating(rating: Int, opponent: Int, score: Double, gamesPlayed: Int): Int {
    val expected = 1 / (1 + 10.0.pow((opponent - rating) / 400.0))
    val k = if (gamesPlayed < PROVISIONAL_GAMES) 40 else 20
    return (rating + k * (score - expected)).roundToInt().coerceIn(300, 3190)
}

data class Profile(val games: Int, val wins: Int, val losses: Int, val draws: Int, val streak: Int,
    val bestStreak: Int, val openings: List<Pair<String, Int>>) {
    val winRate get() = if (games == 0) 0 else wins * 100 / games
}

/** Your results against Tina, oldest game first. */
fun profile(records: List<Record>): Profile {
    val mine = records.filter { it.white == "Chery Tina" || it.black == "Chery Tina" }
    var wins = 0; var losses = 0; var streak = 0; var best = 0
    mine.forEach {
        val won = it.result != "1/2-1/2" && (it.result == "1-0") == (it.black == "Chery Tina")
        if (won) wins++ else if (it.result != "1/2-1/2") losses++
        streak = if (won) streak + 1 else 0
        best = maxOf(best, streak)
    }
    val openings = mine.map { opening(it.moves) }.filter { it != "Not recognised" }
        .groupingBy { it }.eachCount().toList().sortedByDescending { it.second }.take(3)
    return Profile(mine.size, wins, losses, mine.size - wins - losses, streak, best, openings)
}
