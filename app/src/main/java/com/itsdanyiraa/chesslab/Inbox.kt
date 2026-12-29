package com.itsdanyiraa.chesslab

import androidx.compose.runtime.mutableStateListOf

/** Important messages stay until dismissed; routine ones give way to the next message. */
class Inbox(greeting: String) {
    private val items = mutableStateListOf(greeting to false)
    val current get() = items.firstOrNull()?.first ?: "Take your time."
    val waiting get() = (items.size - 1).coerceAtLeast(0)
    val canDismiss get() = items.isNotEmpty()

    fun post(text: String, important: Boolean = false, now: Boolean = false) {
        if (items.any { it.first == text }) return
        items.removeAll { !it.second }
        if (now) items.add(0, text to important) else items.add(text to important)
        while (items.size > 4) items.removeAt(1)
    }

    fun dismiss() { if (items.isNotEmpty()) items.removeAt(0) }
    fun clear() = items.clear()
}
