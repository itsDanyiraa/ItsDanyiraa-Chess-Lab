package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V32Test {
    private fun from(fen: String, vararg moves: String) = listOf("fen:$fen") + moves
    private fun said(fen: String, move: String, label: String = "Best", reply: String? = null) =
        tinaExplains(from(fen), move, emptyList(), label, reply?.let { Line(it, 0) })

    @Test fun freeCaptureIsCalledWinning() {
        val text = said("4k3/8/8/3r4/8/8/8/3QK3 w - - 0 1", "d1d5")!!
        assertTrue(text, "winning Stockfish's rook on d5" in text)
    }

    @Test fun recaptureIsNotCalledWinning() {
        val past = "e2e4 d7d5 e4d5".split(" ")
        val text = tinaExplains(past, "d8d5", emptyList())!!
        assertTrue(text, "d5" in text && "winning" !in text)
    }

    @Test fun forkNamesBothRealTargets() {
        val text = said("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "b5c7")!!
        assertTrue(text, "king" in text && "rook" in text && "forks" in text)
    }

    @Test fun aForkingPieceThatCanJustBeTakenIsNotPraised() {
        val text = said("r2qk3/8/8/1N6/8/8/8/4K3 w - - 0 1", "b5c7")
        assertTrue(text.toString(), text == null || "forks" !in text)
    }

    @Test fun aBlunderIsAdmittedNotJustified() {
        val text = said("4k3/8/8/3r4/8/8/8/3QK3 w - - 0 1", "d1d4", "Blunder", "d5d4")!!
        assertTrue(text, "queen on d4" in text)
        assertFalse(text, "threatens" in text)
    }

    @Test fun threatIsOnlyClaimedWhenItExists() {
        val text = said("4k3/8/8/4r3/8/8/8/1N1K4 w - - 0 1", "b1c3")
        assertTrue(text.toString(), text == null || "threaten" !in text)
        val real = said("4k3/8/8/4r3/8/8/8/1N1K4 w - - 0 1", "b1d2")
        assertTrue(real.toString(), real == null || "rook" !in real)
    }

    @Test fun quietMovesDoNotAllGetCommentAndLessonsDoNotRepeat() {
        val voice = Voice()
        val first = tinaExplains(emptyList(), "g1f3", emptyList(), voice = voice)!!
        assertTrue(first, "Pieces out first" in first)
        assertNull(tinaExplains(listOf("g1f3", "g8f6"), "b1c3", emptyList(), voice = voice))
        val later = tinaExplains("g1f3 g8f6 a2a3 a7a6 h2h3 h7h6".split(" "), "b1c3", emptyList(), voice = voice)!!
        assertFalse(later, "Pieces out first" in later)
    }

    @Test fun opponentSlipIsOnlyNamedWhenSomethingHangs() {
        val start = from("3qk3/8/8/8/8/8/8/3RK3 b - - 0 1")
        assertTrue(tinaSpots(start, "d8d5", "Blunder", Voice())!!.contains("queen on d5"))
        assertNull(tinaSpots(start, "d8a5", "Blunder", Voice()))
        assertNull(tinaSpots(start, "d8d5", "Good", Voice()))
    }

    @Test fun notationWorksFromAnExercisePosition() {
        assertEquals("Kd6", sanOf(from(exercises[0].fen, "e6d6")).last())
    }

    @Test fun stalemateIsExplained() {
        val text = endgameMistake("mate", from("7k/8/8/5K2/8/8/8/6Q1 w - - 0 1", "g1g6"), null)
        assertTrue(text, "stalemate" in text)
    }

    @Test fun aLoosePieceIsExplained() {
        val text = endgameMistake("mate", from("8/8/8/4k3/8/8/8/3QK3 w - - 0 1", "d1d5"), "e5d5")
        assertTrue(text, "queen on d5" in text)
    }

    @Test fun takingBackOnlyTheWrongMoveRestoresThePosition() {
        val good = from(exercises[0].fen, "e6d6", "e8d8")
        var line = good
        repeat(3) {
            val wrong = line + "e5e6"
            line = wrong.dropLast(1)
            assertEquals(good, line)
            assertEquals(boardOf(good).fen, boardOf(line).fen)
        }
        assertEquals(good, savedLine(good.first(), line.drop(1).joinToString(" ")))
    }

    @Test fun mistakesAndRetriesAreCountedSeparately() {
        var t = Tries().moved().missed().moved().missed().moved()
        var d = Drill().started()
        assertEquals(2, t.misses)
        assertEquals(2, t.retries)
        assertEquals(0, d.solved)
        assertTrue(t.running)
        t = t.solved(); d = d.won()
        assertEquals(Tries(2, 2, 1), t)
        assertEquals(Drill(1, 1, 1), d)
        assertEquals(t, tries(t.encode()))
    }

    @Test fun masteryNeedsThreeCleanSolves() {
        assertTrue(mastered(Drill(3, 3, 1), tries(null)))
        assertFalse(mastered(Drill(3, 3, 1), Tries(assisted = 1)))
        assertEquals(Drill(4, 2, 2), drill("4,2,2"))
    }
}
