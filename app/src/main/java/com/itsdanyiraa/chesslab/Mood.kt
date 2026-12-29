package com.itsdanyiraa.chesslab

/** Affects what she shows and says only. The engine never sees it. */
enum class Mood(val color: Long, private val lines: List<String>) {
    CALM(0xFFB9A0FF, listOf("Back to level ground. Let's think.", "Nothing wild here. I like it.")),
    CONFIDENT(0xFF7E57FF, listOf("This position suits me.", "I can feel the board tilting my way.")),
    FOCUSED(0xFF42A5F5, listOf("Quiet, please. This one matters.", "Every move counts from here.")),
    CAUTIOUS(0xFFFFB74D, listOf("I need to tread carefully.", "No heroics. Defence first.")),
    SURPRISED(0xFF26C6DA, listOf("Well, that changed quickly.", "I did not see the game swinging like that.")),
    HAPPY(0xFF66BB6A, listOf("Oh, I like how this turned.", "That swing made my day.")),
    DISAPPOINTED(0xFF90A4AE, listOf("Not my finest experiment.", "I had hoped for better.")),
    FRUSTRATED(0xFFEF5350, listOf("I had that, and I let it slip.", "Ugh. My advantage, where did you go?")),
    CELEBRATING(0xFFFFD54F, listOf("Experiment successful!", "That one goes on the wall."));

    val title get() = name.lowercase().replaceFirstChar { it.uppercase() }
    fun line(turn: Int) = lines[turn % lines.size]
}

/** `now` and `before` are centipawns from her side. Without a meaningful event the mood stays. */
fun nextMood(current: Mood, before: Int, now: Int, inCheck: Boolean, over: Boolean): Mood {
    if (over) return if (now > 9000) Mood.CELEBRATING else if (now < -9000) Mood.DISAPPOINTED else Mood.CALM
    val swing = now.coerceIn(-1000, 1000) - before.coerceIn(-1000, 1000)
    return when {
        swing <= -250 -> if (before > 150) Mood.FRUSTRATED else Mood.SURPRISED
        swing >= 250 -> Mood.HAPPY
        now >= 300 -> Mood.CONFIDENT
        now <= -300 -> Mood.CAUTIOUS
        inCheck || kotlin.math.abs(now) >= 120 -> Mood.FOCUSED
        kotlin.math.abs(now) <= 50 -> Mood.CALM
        else -> current
    }
}
