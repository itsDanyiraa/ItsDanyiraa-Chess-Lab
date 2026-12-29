package com.itsdanyiraa.chesslab

import androidx.compose.runtime.*

data class Note(val text: String, val priority: Int, val ply: Int)

/** A message stays on screen until a newer relevant one replaces it. There is no timer. */
class Inbox(greeting: String) {
    var current by mutableStateOf<Note?>(Note(greeting, 1, 0))
        private set
    private var ply = 0

    fun post(text: String, important: Boolean = false, now: Boolean = false) {
        val note = Note(text, if (now) 3 else if (important) 2 else 1, ply)
        val shown = current
        if (shown?.text == text) return
        if (shown == null || now || ply > shown.ply || note.priority > shown.priority) current = note
        else if (note.priority == shown.priority)
            current = if (note.priority >= 2) note.copy(text = "${shown.text} $text") else note
    }

    fun moved(count: Int) {
        if (count < ply) current = null // the position being discussed was undone
        ply = count
    }

    fun dismiss() { current = null }
    fun clear() { current = null }
}
