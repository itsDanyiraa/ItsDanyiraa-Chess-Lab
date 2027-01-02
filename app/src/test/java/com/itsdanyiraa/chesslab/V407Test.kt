package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V407Test {
    private val past = "e2e4 e7e5 f1c4 b8c6".split(" ")
    private val lines = listOf(Line("b1c3", 30), Line("d1h5", 20), Line("a2a3", 25))

    @Test fun prefersPressureBetweenNearEqualMoves() {
        assertTrue(sharpness(past, "d1h5") > sharpness(past, "a2a3"))
        assertEquals("d1h5", talPick(lines, past, "b1c3"))
    }

    @Test fun neverTakesAClearlyWorseMove() =
        assertEquals("b1c3", talPick(listOf(Line("b1c3", 100), Line("d1h5", 20)), past, "b1c3"))

    @Test fun defendsWhenWorseAndStaysSimpleWhenWinning() {
        for (base in listOf(-200, 400)) assertEquals("b1c3",
            talPick(listOf(Line("b1c3", base), Line("d1h5", base - 5)), past, "b1c3"))
    }
}
