package com.itsdanyiraa.chesslab

import androidx.compose.runtime.*

data class Note(val text: String, val priority: Int, val ply: Int)

/** One bubble at a time, plus at most one important follow-up. Nothing needs a tap. */
class Inbox(greeting: String) {
    var current by mutableStateOf<Note?>(Note(greeting, 1, 0))
        private set
    private var next: Note? = null
    private var ply = 0

    fun post(text: String, important: Boolean = false, now: Boolean = false) {
        val note = Note(text, if (now) 3 else if (important) 2 else 1, ply)
        val shown = current
        if (shown?.text == text) return
        if (shown == null || now || note.priority > shown.priority || shown.priority == 1) current = note
        else if (note.priority >= 2) next = note
    }

    /** Drops talk about positions that are gone (old moves or undone ones). */
    fun moved(count: Int) {
        ply = count
        fun stale(n: Note) = count < n.ply || count - n.ply > 3
        if (next?.let(::stale) == true) next = null
        if (current?.let(::stale) == true) dismiss()
    }

    fun millis(note: Note) = (2500L + 60L * note.text.length + if (note.priority == 3) 8000L else 0L)
        .coerceAtMost(if (note.priority == 1) 6000L else 25000L)

    fun dismiss() { current = next; next = null }
    fun clear() { current = null; next = null }
}
