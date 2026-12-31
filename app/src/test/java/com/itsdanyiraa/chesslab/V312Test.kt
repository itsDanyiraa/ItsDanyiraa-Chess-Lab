package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V312Test {
    @Test fun tinaSitsAtTheBottom() {
        assertEquals(false, arenaTurned(true))
        assertEquals(true, arenaTurned(false))
    }

    @Test fun explanationsStateOnlyWhatHappens() {
        val check = tinaExplains("f2f3 e7e5 g2g4".split(" "), "d8h4", emptyList())
        assertEquals("That's checkmate.", check)
        assertEquals(null, tinaExplains(emptyList(), "a2a3", emptyList()))
    }

    @Test fun aBlunderNeverLooksHappy() {
        val face = tinaFeels(Mood.HAPPY, "Blunder", true, 100, -800, false).first
        assertEquals(Mood.DISAPPOINTED, face)
        assertEquals("Missed Win", labelName("Miss"))
    }

    @Test fun unfinishedExerciseResumes() {
        val start = "fen:${exercises[0].fen}"
        assertEquals(listOf(start, "e6d6"), savedLine(start, "e6d6"))
        assertEquals(listOf(start), savedLine(start, "a1a8"))
    }
}
