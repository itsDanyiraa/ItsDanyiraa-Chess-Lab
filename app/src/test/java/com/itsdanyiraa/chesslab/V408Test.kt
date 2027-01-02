package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V408Test {
    private fun from(fen: String) = listOf("fen:$fen")

    @Test fun mateIsAnnouncedWithItsLine() {
        val t = tactic(from("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"), Line("d1d8", 9999, listOf("d1d8")), 0)
        // The mating move itself is left to the result comment.
        assertNull(t)
        val two = from("r5k1/5ppp/8/8/8/8/3R1PPP/3R2K1 w - - 0 1")
        val found = tactic(two, Line("d2d8", 9998, "d2d8 a8d8 d1d8".split(" ")), 0)!!
        assertEquals("mate", found.kind)
        assertTrue(found.text, "mate in 2" in found.text && "Rxd8#" in found.text)
    }

    @Test fun aMateThreatIsCheckedOnTheBoard() {
        val past = from("6k1/5ppp/8/8/8/8/5PPP/3Q2K1 w - - 0 1")
        val found = tactic(past, Line("d1d3", 300, listOf("d1d3")), 0)
        assertTrue(found.toString(), found != null && found.kind == "mate threat")
        assertTrue(found!!.marks.any { it.uci.startsWith("d3") && it.kind == Kind.THREAT })
    }

    @Test fun aForkNamesRealTargetsAndDrawsThem() {
        val past = from("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1")
        val found = tactic(past, Line("b5c7", 500, "b5c7 e8d7 c7a8".split(" ")), 0)!!
        assertEquals("fork", found.kind)
        assertTrue(found.marks.map { it.uci }.containsAll(listOf("c7e8", "c7a8")))
        assertTrue(found.text, "Nxa8" in found.text)
    }

    @Test fun nothingIsClaimedWhenTheEngineDisagrees() {
        val past = from("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1")
        assertNull(tactic(past, Line("b5c7", -200, listOf("b5c7")), 0))
    }

    @Test fun aSacrificeNeedsTheEngineBehindIt() {
        val past = "e2e4 e7e5 f1c4 b8c6".split(" ")
        val sound = tactic(past, Line("c4f7", 120, "c4f7 e8f7 d1h5".split(" ")), 0)!!
        assertEquals("sacrifice", sound.kind)
        assertTrue(sound.text, "Qh5+" in sound.text)
        assertTrue(tactic(past, Line("c4f7", -250, listOf("c4f7")), 0)?.kind != "sacrifice")
    }

    @Test fun deflectionNamesTheGuardAndWhatItLeaves() {
        // The d8 rook alone guards the queen on d5, and taking on a8 draws it away.
        val past = from("3r2k1/5ppp/8/3q4/8/8/R4PPP/3R2K1 w - - 0 1")
        val found = tactic(past, Line("a2a8", 300, "a2a8 d8a8 d1d5".split(" ")), 0)!!
        assertEquals("deflection", found.kind)
        assertTrue(found.text, "queen on d5" in found.text && "rook on d8" in found.text)
    }

    @Test fun quietMovesGetNoTacticAndWordingVaries() {
        assertNull(tactic(emptyList(), Line("e2e4", 30, "e2e4 e7e5 g1f3".split(" ")), 0))
        val past = from("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1")
        val line = Line("b5c7", 500, listOf("b5c7"))
        assertNotEquals(tactic(past, line, 0)!!.text, tactic(past, line, 1)!!.text)
    }

    @Test fun interferenceNamesTheLineThatIsCut() {
        val past = from("3r2k1/5ppp/8/2Nn4/8/1B5B/5PPP/6K1 w - - 0 1")
        val found = tactic(past, Line("c5d7", 300, "c5d7 g8h8 d7f6".split(" ")), 0)!!
        assertEquals("interference", found.kind)
        assertTrue(found.text, "rook on d8" in found.text && "knight on d5" in found.text)
    }
}
