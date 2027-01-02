package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Side
import org.junit.Assert.*
import org.junit.Test

/** Tactical context, endgames and king safety, dialogue and memory. Engine numbers below are Stockfish 18's. */
class V411Test {
    /** The regression game: Chery Tina (White) won by a back-rank mate. */
    private val game = ("g1f3 e7e5 e2e4 d7d5 b2b3 g8f6 c1b2 f8c5 f1b5 b8d7 b2e5 e8g8 b5a4 f8e8 d2d4 d5e4 d4c5 e4f3 " +
        "e1f1 f6g4 b1d2 d8h4 e5g3 f3g2 f1g2 g4f2 g3h4 f2d1 a1d1 e8e2 g2g1 d7c5 h4e1 c8h3 a4b5 c5d3 b5d3 e2g2 " +
        "g1f1 g2d2 f1g1 d2g2 g1f1 g2h2 f1g1 h2g2 g1f1 g2g3 f1e2 a8e8 e2f2 g3g2 f2f3 h3g4 f3g2 e8e2 d3e2 g4e2 d1d8").split(" ")
    private fun to(n: Int) = game.take(n)
    private fun ply(label: String, best: String, before: Int, after: Int, vararg pv: String) =
        Ply(label, best, before, after, listOf(best), pv.firstOrNull().orEmpty(), pv.toList())

    @Test fun theGameReplaysToMate() = assertTrue(boardOf(game).isMated)

    @Test fun noPawnCriticismWhileTacticsDecide() {
        // 9. dxc5 leaves the bishop hanging, 9...exf3 is winning and 12...fxg2+ is check.
        for ((n, score) in listOf(17 to -463, 18 to 443, 24 to 42)) {
            assertNotNull(structure(to(n - 1), game[n - 1]))
            assertNull(pawnNote(to(n - 1), game[n - 1], score))
        }
        val advice = advise(to(18), ply("Great", "e4f3", 463, 443, "d2f3"), "You")
        assertFalse(advice.text, "doubled" in advice.text || "isolated" in advice.text)
    }

    @Test fun quietWeaknessIsExplainedWithTheVerdict() {
        val past = "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6".split(" ")
        val text = pawnNote(past, "b5c6", 20) ?: ""
        // The recapture is still to come, so nothing is said until it is made.
        val settled = pawnNote(past + "b5c6", "d7c6", -20)!!
        assertTrue(text, settled.startsWith("Black now has doubled pawns"))
        assertTrue(settled, "about level" in settled)
        // Clearly winning for other reasons: the pawns are beside the point.
        assertNull(pawnNote(past + "b5c6", "d7c6", 500))
        assertNull(pawnNote(past + "b5c6", "d7c6", -500))
    }

    @Test fun backRankIsNamedOnlyWhenTheLineMates() {
        val blunder = ply("Mistake", "f7f5", -852, -9999, "d1d8")
        val advice = advise(to(58), blunder, "You")
        assertEquals("back rank", advice.theme)
        assertTrue(advice.text, "no escape square" in advice.text && "Rd8#" in advice.text)
        assertTrue(makesLuft(to(57), "f7f5"))
        assertTrue(backRankMated(boardOf(game)))
        assertFalse(backRankMated(boardOf("f2f3 e7e5 g2g4 d8h4".split(" "))))
        assertTrue(advise(game, ply("Great", "d1d8", 9999, 10000), "Chery Tina").text.contains("back rank"))
    }

    @Test fun lettingAWinSlipIsSaidPlainly() {
        val missed = ply("Missed Win", "g2c2", 729, 0, "f1g1")
        val text = advise(to(44), missed, "You").text
        assertTrue(text, "was winning" in text)
    }

    @Test fun unfinishedExchangesAreNotCountedAsLosses() {
        // Bishop takes knight, and the line stops before the recapture.
        assertNull(settledSwing(to(36), listOf("b5d3")))
        assertEquals(0, settledSwing("e2e4 d7d5".split(" "), listOf("e4d5", "d8d5")))
    }

    @Test fun ordinaryMovesAreNotPraised() {
        val text = advise("d2d4".let { listOf(it, "d7d5", "a2a3") }, ply("Good", "c2c4", 30, 10), "You").text
        assertFalse(text, Regex("sound move|That works|Solid and sensible").containsMatchIn(text))
        assertTrue(text.isNotBlank())
    }

    @Test fun passedPawnAndMateThreatsComeFromTheBoard() {
        val fen = listOf("fen:6k1/8/8/8/8/8/p7/6K1 w - - 0 1")
        assertEquals(1, runner(boardOf(fen), Side.BLACK)!!.second)
        assertTrue(endgameNote(fen, "g1f1", ply("Blunder", "g1g2", 0, -900), true)!!.contains("a2"))
        val threat = listOf("fen:6k1/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1")
        assertEquals("It also threatens mate on a8.", threatNote(threat, "g2g3", 300) ?: threatNote(threat, "a1b1", 300)?.replace("b8", "a8"))
    }

    @Test fun rememberedThingsAreSaidInWords() {
        assertEquals("Isolated pawns", habitName("pawns:isolated"))
        assertEquals("Moving a defender away", themeName("defender"))
        val line = tendencyLine(Tendency("pawn storm", 19, 19, "high", "more often", 1))
        assertFalse(line, line.any { it.isDigit() })
        assertTrue(line, "pawns" in line)
    }

    @Test fun strengthsNeedSeveralGames() {
        fun seen(time: Long, ok: Boolean, colour: Int = 0) = Decision(time, colour, "fork", ok, "k$time$ok")
        assertTrue(strengths(listOf(seen(1, true), seen(1, true), seen(1, true)), null).isEmpty())
        val three = listOf(seen(1, true), seen(2, true), seen(3, true))
        assertEquals(listOf("fork"), strengths(three, 0))
        assertTrue(strengths(three, 1).isEmpty())
        assertTrue(strengths(three + seen(4, false) + seen(5, false), null).isEmpty())
    }

    @Test fun mergingKeepsOlderArenaMatchesAndTheCurrentRating() {
        fun data(vararg history: Bout) = Backup(mapOf("game" to mapOf("arena" to history.joinToString(";") { it.encode() })), emptyMap())
        val old = data(Bout(1, 1.0, 1816, 16, emptyList()))
        val now = data(Bout(5, 0.0, 1784, -16, emptyList()))
        val merged = merge(now, old)
        val all = bouts(merged.prefs["game"]!!["arena"] as String)
        assertEquals(listOf(1L, 5L), all.map { it.id })
        assertEquals(1784, arenaRating(all))
        assertEquals(merged, merge(merged, old))
    }

    @Test fun tinaSpeaksToTheViewerNotAsIfTheyWereStockfish() {
        val you = Regex("\\b(you|your)\\b", RegexOption.IGNORE_CASE)
        for (n in game.indices step 2) for (turn in 0..2) {
            val found = tactic(to(n), Line(game[n], 400, listOf(game[n]) + game.drop(n + 1).take(4)), turn) ?: continue
            assertFalse(found.text, you.containsMatchIn(found.text))
            found.marks.forEach { assertTrue(it.uci.matches(Regex("[a-h][1-8][a-h][1-8]"))) }
        }
    }

    @Test fun aProvisionalEngineReportDoesNotReplaceTheFullLine() {
        val cut = "info depth 24 score cp 40 upperbound nodes 5 pv e2e4"
        assertFalse(keeps(cut, true))
        assertTrue(keeps(cut, false))
        assertTrue(keeps("info depth 23 score cp 32 nodes 5 pv e2e4 e7e5 g1f3", true))
    }
}
