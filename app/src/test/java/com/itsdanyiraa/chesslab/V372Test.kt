package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class V372Test {
    private fun from(fen: String, vararg moves: String) = listOf("fen:$fen") + moves
    private fun words(s: String) = s.split(" ")
    private fun ply(label: String, best: String = "") = Ply(label, best, 0, -300, emptyList(), "", emptyList())
    private val blunder = words("e2e4 e7e5 d1h5 b8c6 h5g5")

    @Test fun lessonsNameWhoeverMoved() {
        val plies = blunder.indices.map { ply(if (it == 4) "Blunder" else "Good") }
        assertTrue(lessons(blunder, plies, 0).single().second.startsWith("You played"))
        val hers = lessons(blunder, plies, 0, "Chery Tina").single().second
        assertTrue(hers, hers.startsWith("I played") && "You played" !in hers && !Regex("\\byour\\b").containsMatchIn(hers))
        assertTrue(lessons(blunder, plies, 0, "Stockfish").single().second.startsWith("Stockfish played"))
    }

    @Test fun tinaOwnsHerMistake() {
        val text = advise(blunder, ply("Blunder"), "Chery Tina").text
        assertTrue(text, listOf("my mistake", "I got", "on me", "own this").any { it in text })
        assertTrue(insight(blunder, blunder.indices.map { ply("Good") }, 0, "Chery Tina").startsWith("My own game."))
    }

    @Test fun aPieceGoingBackAndForthIsReplacedOnlyByAnEqualMove() {
        val past = words("g1f3 g8f6 f3g1 f6g8 g1f3 g8f6")
        assertTrue(retreads(past, "f3g1"))
        val lines = listOf(Line("f3g1", 20), Line("d2d4", 25), Line("a2a3", -80))
        assertEquals("d2d4", steadied(past, "f3g1", lines) { 0 })
        // Clearly the best move: going back is right, so it stays.
        assertEquals("f3g1", steadied(past, "f3g1", listOf(Line("f3g1", 200), Line("d2d4", 20))) { 0 })
        assertEquals("d2d4", steadied(past, "d2d4", lines) { 0 })
    }

    @Test fun aRepetitionThatSavesAWorsePositionIsKept() {
        val past = words("g1f3 g8f6 f3g1 f6g8 g1f3 g8f6")
        assertEquals("f3g1", steadied(past, "f3g1", listOf(Line("f3g1", -100), Line("d2d4", -100))) { 0 })
    }

    @Test fun perpetualCheckIsKept() {
        val past = from("6k1/5p1p/6p1/4Q3/8/8/3q1PPP/6K1 w - - 0 1", "e5e8", "g8g7", "e8e5", "g7g8")
        assertTrue(retreads(past, "e5e8"))
        assertEquals("e5e8", steadied(past, "e5e8", listOf(Line("e5e8", 0), Line("g2g3", 0))) { 0 })
    }

    @Test fun aKnightThatCameHomeIsNotANewPiece() {
        assertTrue(why(emptyList(), "g1f3").any { "new piece" in it })
        assertFalse(why(words("g1f3 g8f6 f3g1 f6g8"), "g1f3").any { "new piece" in it })
    }

    private val wander = words("g1f3 e7e5 f3g5 d7d6 g5f3")

    @Test fun pastHabitsAreMentionedOnlyWithEvidenceAndOnlyWhenTheyRecur() {
        assertTrue(slips(wander, 0).any { it.kind == "knight" && it.ply == 4 })
        val (kind, text) = pastRemark(wander, true, mapOf("knight" to 4) to 10)!!
        assertEquals("knight", kind)
        assertTrue(text, "4 of your last 10 games" in text)
        assertNull(pastRemark(wander, true, mapOf("knight" to 2) to 10))
        assertNull(pastRemark(wander.take(3), true, mapOf("knight" to 4) to 10))
        // Tina's knight is not your habit.
        assertNull(pastRemark(wander, false, mapOf("knight" to 4) to 10))
    }

    @Test fun aLoosePieceIsSpokenOfAfterItIsTaken() {
        val line = words("e2e4 e7e5 d1h5 b8c6 h5f7")
        assertTrue(slips(words("e2e4 d7d5 g1f3 c8g4 f1a6 b7a6"), 0).any { it.kind == "loose" && it.piece == "bishop" })
        assertTrue(slips(line.take(2), 0).isEmpty())
    }

    @Test fun anEvenTradeIsNotALoosePiece() {
        assertTrue(slips(words("b1c3 d7d5 c3d5 d8d5"), 0).none { it.kind == "loose" })
    }

    @Test fun pastGamesCountOnlyGamesAgainstTina() {
        val mine = Record(1, "You", "Chery Tina", "0-1", wander)
        val local = Record(2, "White", "Black", "0-1", wander)
        val (counts, total) = pastSlips(listOf(mine, local))
        assertEquals(1, total)
        assertEquals(1, counts["knight"])
    }

    @Test fun arrowsMatchOnlyWhatIsSaid() {
        val past = from("r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1")
        val arrows = spokenArrows(past, "b5c7", "My knight on c7 forks your king on e8 and rook on a8.")
        assertEquals(setOf("b5c7", "c7e8", "c7a8"), arrows.map { it.uci }.toSet())
        assertEquals(listOf("b5c7"), spokenArrows(past, "b5c7", "A quiet move.").map { it.uci })
    }

    @Test fun betterMoveShowsTheMoveAndTheAttackItOpens() {
        // The rook on e3 looks at the queen on h3 once the knight leaves f3.
        val past = from("4k3/8/8/4p3/8/4RN1q/8/K7 w - - 0 1")
        val better = steps(past + "a1a2", "Blunder", "f3e5", "").first { it.title.startsWith("Better") }
        assertEquals("f3e5", better.marks.first())
        assertTrue(better.follow.toString(), "e3h3" in better.follow)
        assertEquals(past, better.moves)
    }
}
