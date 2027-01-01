package com.itsdanyiraa.chesslab

/** Arena only. Takes no rating on purpose: nothing about a player or opponent can weaken it. */
fun fullStrengthOptions(cores: Int): Map<String, Any> = linkedMapOf(
    "UCI_LimitStrength" to false, "Skill Level" to 20, "MultiPV" to 1,
    "Threads" to (cores - 2).coerceIn(1, 4), "Hash" to 64, "Clear Hash" to 0)

const val FULL_STRENGTH_GO = "movetime 3000"
