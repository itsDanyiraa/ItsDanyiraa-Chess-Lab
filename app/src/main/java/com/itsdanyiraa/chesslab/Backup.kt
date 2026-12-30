package com.itsdanyiraa.chesslab

import java.util.Base64

data class Backup(val prefs: Map<String, Map<String, Any>>, val files: Map<String, String>)

private const val HEADER = "CHESSLAB-BACKUP|1"
private fun pack(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())
private fun unpack(s: String) = String(Base64.getDecoder().decode(s))
private fun checksum(s: String) = java.util.zip.CRC32().apply { update(s.toByteArray()) }.value.toString()

fun encodeBackup(backup: Backup): String {
    val body = StringBuilder("$HEADER\n")
    backup.prefs.forEach { (store, values) ->
        values.forEach { (key, value) ->
            val type = when (value) { is Int -> "I"; is Boolean -> "B"; is Float -> "F"; is Long -> "L"; else -> "S" }
            body.append("P|$store|$type|${pack(key)}|${pack(value.toString())}\n")
        }
    }
    backup.files.forEach { (name, text) -> body.append("F|$name|${pack(text)}\n") }
    return body.toString() + "END|" + checksum(body.toString())
}

/** null for anything damaged, cut short, from another version or naming unknown data. */
fun decodeBackup(text: String): Backup? = runCatching {
    val end = text.lastIndexOf("END|")
    val body = text.substring(0, end)
    require(body.startsWith("$HEADER\n") && text.substring(end + 4).trim() == checksum(body))
    val prefs = HashMap<String, HashMap<String, Any>>()
    val files = HashMap<String, String>()
    body.lines().drop(1).filter { it.isNotEmpty() }.forEach { row ->
        val p = row.split("|")
        if (p[0] == "F") {
            require(p[1] == "games.txt" || p[1] == "puzzles.txt" || p[1].matches(Regex("analysis/\\d+\\.txt")))
            files[p[1]] = unpack(p[2])
        } else {
            require(p[0] == "P" && (p[1] == "game" || p[1] == "sound"))
            val raw = unpack(p[4])
            prefs.getOrPut(p[1]) { HashMap() }[unpack(p[3])] = when (p[2]) {
                "I" -> raw.toInt(); "B" -> raw.toBooleanStrict(); "F" -> raw.toFloat(); "L" -> raw.toLong(); else -> raw
            }
        }
    }
    require(files["games.txt"].orEmpty().lines().filter { it.isNotEmpty() }.all { decode(it) != null })
    require(files["puzzles.txt"].orEmpty().lines().filter { it.isNotEmpty() }.all { decodePuzzle(it) != null })
    Backup(prefs, files)
}.getOrNull()

/** An automatic backup never replaces a good one that holds more saved games. */
fun safeToReplace(old: Backup?, new: Backup): Boolean {
    fun games(b: Backup) = b.files["games.txt"].orEmpty().lines().count { it.isNotEmpty() }
    return old == null || games(new) >= games(old)
}
