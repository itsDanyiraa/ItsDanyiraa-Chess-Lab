package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Side
import org.junit.Assert.*
import org.junit.Test

class V406Test {
    private fun of(fen: String) = features(boardOf(listOf("fen:$fen")))

    @Test fun passedPawnAndActiveKingInAnEndgame() {
        val found = of("4k3/8/8/1P6/4K3/8/8/8 w - - 0 1")
        assertTrue(found.any { it.key == "passed" && it.side == Side.WHITE })
        assertTrue(found.any { it.key == "active king" && it.side == Side.WHITE })
    }

    @Test fun nothingInventedAtTheStart() = assertTrue(of("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
        .none { it.key in listOf("passed", "active king", "weak colour") })

    @Test fun wordingNeverAddressesStockfishAsYou() {
        val you = Regex("\\b(you|your)\\b", RegexOption.IGNORE_CASE)
        for (f in of("4k3/8/8/1P6/4K3/8/8/2b2B2 w - - 0 1"))
            for (side in listOf(Side.WHITE, Side.BLACK)) for (turn in 0..2) assertFalse(you.containsMatchIn(describe(f, side, turn)))
    }
}
