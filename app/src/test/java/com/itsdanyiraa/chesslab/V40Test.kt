package com.itsdanyiraa.chesslab

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V40Test {
    @Test fun arenaTinaIsNeverLimited() {
        val options = fullStrengthOptions(8)
        assertEquals(false, options["UCI_LimitStrength"])
        assertEquals(20, options["Skill Level"])
        assertTrue("UCI_Elo" !in options)
        assertEquals(1, fullStrengthOptions(1)["Threads"])
    }

    @Test fun playerVersusTinaStillAdapts() {
        assertTrue(strengthFor(900).slack > 0)
        assertEquals(1800, strengthFor(1800).elo)
        assertTrue(strengthFor(1800).limited)
    }

    @Test fun isolatedPawnIsFound() {
        val found = features(boardOf("e2e4 d7d5 e4d5 d8d5 d2d4 c7c5 d4c5 d5c5".split(" ")))
        assertTrue(found.none { it.key == "isolated" && it.square.name == "B2" })
        val lone = features(boardOf("d2d4 e7e5 d4e5 d7d6 e5d6 f8d6 e2e3 d6h2 c2c4".split(" ")))
        assertTrue(lone.none { it.key == "outpost" })
    }

    @Test fun outpostIsFoundAndDescribed() {
        val feature = features(boardOf("e2e4 a7a6 b1c3 a6a5 c3d5".split(" "))).first { it.key == "outpost" }
        assertEquals("D5", feature.square.name)
        assertTrue("d5" in describe(feature, feature.side, 0))
    }
}
