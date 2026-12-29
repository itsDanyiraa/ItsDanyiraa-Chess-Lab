package com.itsdanyiraa.chesslab

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/** Short effects generated for this project. Settings are read on each play so changes apply at once. */
class Sounds(context: Context) {
    private val prefs = context.getSharedPreferences("sound", 0)
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private val ids = mapOf("move" to R.raw.move, "capture" to R.raw.capture, "check" to R.raw.check,
        "mate" to R.raw.mate, "castle" to R.raw.castle, "promote" to R.raw.promote, "win" to R.raw.win,
        "lose" to R.raw.lose, "draw" to R.raw.draw, "click" to R.raw.click)
        .mapValues { pool.load(context, it.value, 1) }

    fun play(name: String) {
        if (prefs.getBoolean("mute", false)) return
        val volume = prefs.getFloat("master", 0.8f) * prefs.getFloat("effects", 1f)
        pool.play(ids.getValue(name), volume, volume, 1, 0, 1f)
    }

    fun release() = pool.release()
}

/** Which effect a move makes. `board` is the position before it. */
fun soundFor(moves: List<String>): String {
    val before = boardOf(moves.dropLast(1))
    val move = before.legalMoves().first { it.toString() == moves.last() }
    val capture = isCapture(before, move)
    val castle = before.getPiece(move.from).name.endsWith("KING") &&
        kotlin.math.abs(move.from.name[0] - move.to.name[0]) == 2
    val after = boardOf(moves)
    return when {
        after.isMated() -> "mate"
        after.isKingAttacked() -> "check"
        moves.last().length == 5 -> "promote"
        castle -> "castle"
        capture -> "capture"
        else -> "move"
    }
}
