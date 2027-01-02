package com.itsdanyiraa.chesslab

import androidx.annotation.DrawableRes

/** Artwork for each move rating. null (Book, Missed Win) keeps the drawn symbol. */
@DrawableRes
fun badgeArt(label: String): Int? = when (label) {
    "Brilliant" -> R.drawable.badge_brilliant
    "Great" -> R.drawable.badge_great
    "Best" -> R.drawable.badge_best
    "Excellent" -> R.drawable.badge_excellent
    "Good" -> R.drawable.badge_good
    "Inaccuracy" -> R.drawable.badge_inaccuracy
    "Mistake" -> R.drawable.badge_mistake
    "Blunder" -> R.drawable.badge_blunder
    else -> null
}
