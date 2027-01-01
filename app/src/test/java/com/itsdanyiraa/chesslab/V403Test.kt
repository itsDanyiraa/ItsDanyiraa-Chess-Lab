package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V403Test {
    @Test fun oneGameIsNeverAHabit() {
        val w = growth(listOf(setOf("fork"), emptySet(), emptySet())).single()
        assertEquals("low", w.confidence)
        assertNull(growthWords(w, 0))
    }

    @Test fun improvementIsNoticed() {
        val w = growth(List(6) { setOf("fork") } + List(5) { emptySet<String>() }).single()
        assertEquals("improving", w.status)
        assertTrue("forks" in growthWords(w, 0)!!)
    }

    @Test fun engineSetupIsKeptAndOldRecordsStillLoad() {
        assertEquals("", bouts("1:0.5:1800:0:fork").single().config)
        val one = recordBout(emptyList(), 2, 0.5, listOf("pin"), FULL)
        assertEquals(one, bouts(one.single().encode()))
    }

    @Test fun oldLimitedMatchesAreSetAside() {
        var h = emptyList<Bout>()
        for (i in 1L..5L) h = recordBout(h, i, 0.5, listOf("early queen"))
        for (i in 6L..8L) h = recordBout(h, i, 0.5, listOf("kingside attack"), FULL)
        assertEquals(listOf("kingside attack"), tendencies(h).map { it.name })
    }

    @Test fun wordingChangesBetweenGames() =
        assertNotEquals(Voice(0).pick("k", "a", "b", "c"), Voice(1).pick("k", "a", "b", "c"))

    @Test fun doubledPawnsAreExplainedOnlyWhenTheyAppear() {
        assertNull(structure(emptyList(), "e2e4"))
        val text = structure("e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5c6".split(" "), "d7c6")
        assertTrue(text, "Black now has doubled pawns on the c-file" in text!!)
    }
}
