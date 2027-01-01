package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import org.junit.Assert.*
import org.junit.Test

class V401Test {
    private fun from(fen: String) = listOf("fen:$fen")

    // Nc3-d5 with the queen (d1), rook (a5) and bishop (g2) all covering d5; a black bishop on e6 attacks it.
    private val backed = from("6k1/8/4b3/R7/8/2N5/6B1/3Q2K1 w - - 0 1")

    @Test fun allThreeProtectorsAreNamedAndDrawn() {
        val team = teamwork(backed, "c3d5", 0)!!
        for (words in listOf("queen on d1", "rook on a5", "bishop on g2", "bishop on e6")) assertTrue(team.text, words in team.text)
        val arrows = team.marks.map { it.uci }
        assertTrue(arrows.toString(), arrows.containsAll(listOf("d1d5", "a5d5", "g2d5", "e6d5")))
    }

    @Test fun aPinnedPieceIsNotCountedAsAProtector() {
        // The e2 bishop is pinned to its king by the rook on e8, so it cannot recapture on d3.
        val board = boardOf(from("4r1k1/8/8/8/8/3N4/4B3/4K3 w - - 0 1"))
        assertTrue(capturers(board, Square.D3, Side.WHITE).isEmpty())
    }

    @Test fun pawnsCountAsProtectorsAndAttackers() {
        val board = boardOf(from("6k1/8/4p3/3N4/4P3/8/8/6K1 w - - 0 1"))
        assertEquals(listOf(Square.E4), capturers(board, Square.D5, Side.WHITE))
        assertEquals(listOf(Square.E6), capturers(board, Square.D5, Side.BLACK))
    }

    @Test fun aPieceLinedUpBehindIsFound() {
        val board = boardOf(from("6k1/8/8/3N4/8/8/3R4/3Q2K1 w - - 0 1"))
        assertEquals(listOf(Square.D1), behind(board, Square.D5, listOf(Square.D2)))
    }

    @Test fun twoAttackersOfOneTargetAreBothShown() {
        val team = teamwork(from("6k1/8/8/4p3/8/8/1N2Q3/6K1 w - - 0 1"), "b2d3", 0)!!
        assertTrue(team.text, "pawn on e5" in team.text && "no defender" in team.text)
        assertTrue(team.marks.map { it.uci }.containsAll(listOf("d3e5", "e2e5")))
    }

    @Test fun aLoneQuietMoveGetsNoTeamArrows() = assertNull(teamwork(emptyList(), "a2a3", 0))

    @Test fun everyArrowIsARealLineOnTheBoard() {
        val game = "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5 a4b3 d7d6 c2c3 e8g8 h2h3 c6a5 b3c2 c7c5 d2d4 d8c7".split(" ")
        for (i in game.indices) {
            val team = teamwork(game.take(i), game[i], i) ?: continue
            val board = boardOf(game.take(i + 1))
            assertTrue(team.marks.size <= 6)
            for (mark in team.marks) {
                val from = Square.valueOf(mark.uci.take(2).uppercase())
                val to = Square.valueOf(mark.uci.takeLast(2).uppercase())
                assertNotEquals("NONE", board.getPiece(from).name)
                val attacks = board.squareAttackedBy(to, board.getPiece(from).pieceSide) and from.bitboard != 0L
                val lined = behind(board, to, capturers(board, to, board.getPiece(from).pieceSide)).contains(from)
                val pawnStep = board.getPiece(from).name.endsWith("PAWN")
                assertTrue("${mark.uci} after move $i", attacks || lined || pawnStep)
            }
        }
    }

    @Test fun reviewNamesTheSidesInsteadOfMine() {
        val team = teamwork(backed, "c3d5", 0, "Black", "White")!!
        assertTrue(team.text, team.text.startsWith("White's knight") && "My " !in team.text && " my " !in team.text)
    }

    @Test fun aLaterIdeaIsAPossibilityWithItsOwnArrows() {
        val idea = nextIdea(listOf("e2e4"), listOf("e7e5", "g1f3"), 1)!!
        assertTrue(idea.text, "Nf3" in idea.text && "nothing" !in idea.text.take(5))
        assertEquals(listOf(Kind.EXPECTED, Kind.PLAN), idea.marks.map { it.kind })
        assertNull(nextIdea(listOf("e2e4"), listOf("e7e5"), 1))
    }
}
