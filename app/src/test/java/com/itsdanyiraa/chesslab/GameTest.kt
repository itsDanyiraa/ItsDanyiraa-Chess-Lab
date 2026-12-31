package com.itsdanyiraa.chesslab

import org.junit.Assert.*
import org.junit.Test

class GameTest {
    private fun m(s: String) = s.split(" ")
    private fun legal(s: String) = boardOf(m(s)).legalMoves().map { it.toString() }

    @Test fun checkmate() =
        assertEquals("Checkmate: Black wins", statusOf(boardOf(m("f2f3 e7e5 g2g4 d8h4"))))

    @Test fun castling() = assertTrue("e1g1" in legal("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6"))

    @Test fun enPassant() = assertTrue("e5d6" in legal("e2e4 a7a6 e4e5 d7d5"))

    @Test fun repetition() {
        val cycle = "g1f3 g8f6 f3g1 f6g8"
        assertTrue(isOver(boardOf(m("$cycle $cycle"))))
    }

    @Test fun enPassantIsCapture() {
        val b = boardOf(m("e2e4 a7a6 e4e5 d7d5"))
        assertTrue(isCapture(b, b.legalMoves().first { it.toString() == "e5d6" }))
    }

    @Test fun checkedKingIsReported() =
        assertEquals("E1", checkedKing(boardOf(m("f2f3 e7e5 g2g4 d8h4")))?.name)
}

class EngineTest {
    @Test fun scores() {
        assertEquals(50, parseScore("info depth 5 score cp 50 nodes 1"))
        assertEquals(9998, parseScore("info score mate 2"))
    }

    @Test fun labels() {
        assertEquals("Best", classify(true, 30, 20))
        assertEquals("Blunder", classify(false, 30, -600))
        assertEquals(12, Level.entries.size)
    }

    @Test fun explainsMate() =
        assertEquals("It allows checkmate with Qh4#.", explain("f2f3 e7e5 g2g4".split(" "), "d8h4"))

    @Test fun recordRoundTrip() {
        val game = Record(1L, "You", "Chery Tina", "0-1", "f2f3 e7e5 g2g4 d8h4".split(" "))
        assertEquals(game, decode(game.encode()))
        assertTrue(game.pgn().endsWith("2. g4 Qh4# 0-1\n"))
        assertTrue(accuracy(0, 0) > 99.0 && accuracy(0, -500) < 30.0)
    }

    @Test fun hangingQueenIsSeen() =
        assertEquals("queen", hanging(boardOf("e2e4 e7e5 d1h5 b8c6 h5g5".split(" ")))?.first)

    @Test fun defendedPawnIsNotHanging() = assertTrue(hanging(boardOf("e2e4 e7e5 g1f3 b8c6".split(" "))) == null)

    @Test fun threatOnYourTurn() = assertEquals("pawn", threat(boardOf("e2e4 d7d5".split(" ")))?.first)

    @Test fun missedWin() = assertEquals("Missed Win", classify(false, 500, 20))

    @Test fun ideaNamesTheMate() = assertEquals("It's checkmate!", idea("f2f3 e7e5 g2g4".split(" "), "d8h4"))

    @Test fun finishedPositionScores() {
        assertEquals(-10000, terminalScore(boardOf("f2f3 e7e5 g2g4 d8h4".split(" "))))
        assertTrue(terminalScore(boardOf(emptyList())) == null)
        assertTrue(winChance(0) == 50.0 && winChance(10000) > 99.0 && winChance(-10000) < 1.0)
    }

    @Test fun openingMovesAreBook() = assertEquals("Book", rate("e2e4 c7c5".split(" "), listOf(Line("c7c5", 0)), 0))

    @Test fun onlyGoodMoveIsGreat() =
        assertEquals("Great", rate("a2a3".split(" "), listOf(Line("a2a3", 100), Line("h2h3", -100)), 100))

    @Test fun soundSacrificeIsBrilliant() = assertEquals("Brilliant",
        rate("e2e4 e7e5 f1c4 b8c6 c4f7".split(" "), listOf(Line("c4f7", 50), Line("g1f3", 40)), 50))

    @Test fun pinIsFound() =
        assertEquals("pin", motifs("e2e4 d7d6 d2d4 b8c6 f1b5".split(" ")).firstOrNull()?.first)

    @Test fun forkIsFound() =
        assertEquals("fork", motifs("b1c3 e7e5 c3d5 d8h4 d5c7".split(" ")).firstOrNull()?.first)

    @Test fun hintHidesTheSquare() = assertTrue("d5" !in hintFor("e2e4 d7d5".split(" "), "e4d5"))

    @Test fun linesDoNotRepeatSoon() {
        val tina = Persona()
        assertTrue((1..10).map { tina.say("strong", it, 0) }.toSet().size == 10)
    }

    @Test fun cooldownKeepsHerQuiet() {
        val tina = Persona()
        tina.say("strong", 2)
        assertTrue(tina.say("strong", 4) == null)
    }

    @Test fun everyEndingHasALine() {
        val moves = "f2f3 e7e5 g2g4 d8h4".split(" ")
        for (resigned in listOf(true, false)) for (mated in listOf(true, false)) for (won in listOf(true, false))
            assertTrue(Persona().ending(moves, resigned, mated, won).isNotBlank())
    }

    private fun ply(label: String, best: String = "") = Ply(label, best, 0, -300, listOf(best), "", emptyList())

    @Test fun adviceNamesTheLooseQueen() {
        val advice = advise("e2e4 e7e5 d1h5 b8c6 h5g5".split(" "), ply("Blunder"))
        assertEquals("hanging", advice.theme)
        assertTrue("queen on g5" in advice.text)
    }

    @Test fun adviceSeesARemovedDefender() {
        val advice = advise("e2e4 d7d5 b1c3 d5e4 c3b5".split(" "), ply("Good"))
        assertTrue(advice.theme == null || advice.theme.isNotEmpty())
        val bad = advise("e2e4 g8f6 b1c3 e7e6 c3b5".split(" "), ply("Blunder"))
        assertEquals("defender", bad.theme)
        assertTrue("pawn on e4" in bad.text)
    }

    @Test fun analysisCacheMatchesOnlyItsGame() {
        val moves = "e2e4 e7e5".split(" ")
        val plies = listOf(ply("Book", "e2e4"), ply("Best", "e7e5"))
        assertEquals(plies, decodeAnalysis(moves, encodeAnalysis(moves, plies)))
        assertTrue(decodeAnalysis(listOf("d2d4", "e7e5"), encodeAnalysis(moves, plies)) == null)
    }

    @Test fun momentsPointAtTheRightMove() =
        assertEquals(2, moments(listOf(ply("Good"), ply("Good"), ply("Blunder")), 0).first().second)

    @Test fun hangingQueenIsWarned() =
        assertEquals(true, Persona().herMove("e2e4 e7e5 d1g4 d7d5".split(" "), 0)?.second)

    @Test fun checkIsAlwaysAnnounced() =
        assertEquals(true, Persona().herMove("e2e4 f7f6 d2d4 g7g5 d1h5".split(" "), 0)?.second)

    @Test fun soundsMatchMoves() {
        assertEquals("move", soundFor("e2e4".split(" ")))
        assertEquals("capture", soundFor("e2e4 d7d5 e4d5".split(" ")))
        assertEquals("castle", soundFor("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 e1g1".split(" ")))
        assertEquals("mate", soundFor("f2f3 e7e5 g2g4 d8h4".split(" ")))
    }

    @Test fun memoryNeedsRealGames() {
        assertTrue(memory(emptyList()) == null)
        assertEquals("You beat me last time. I've been thinking about it.",
            memory(listOf(Record(1L, "You", "Chery Tina", "1-0", listOf("e2e4")))))
    }

    @Test fun evaluationsUseWhitesView() {
        assertEquals(50, whiteView(50, 0))
        assertEquals(-50, whiteView(50, 1))
        assertEquals("-0.50", evalText(-50))
        assertEquals("Black slightly better", assess(-50))
    }

    @Test fun movesAreNumberedWithSides() =
        assertEquals(listOf("1... Black: e5", "2. White: Nf3"), numbered("e2e4 e7e5 g1f3".split(" "), 1))

    @Test fun variationsDoNotMix() {
        val asked = mutableListOf<String>()
        val game = "c2c4 e7e5".split(" ")
        val result = snapshot({ asked.add(it.joinToString(" ")); listOf(Line(boardOf(it).legalMoves().first().toString(), 30)) }, game, 0, listOf("e2e4", "c7c5"))
        assertEquals(listOf("c2c4", "e2e4"), result.options.map { it.move }.take(2))
        assertEquals(-30, result.options[1].score)
        assertTrue("e2e4 c7c5" in asked && asked.none { "c2c4 c7c5" in it })
        assertEquals("c2c4 e7e5", game.joinToString(" "))
    }

    @Test fun shortestMateIsAlwaysChosen() = assertEquals("d8h4", pickWeak("f2f3 e7e5 g2g4".split(" "),
        listOf(Line("d8h4", 9999), Line("b8c6", 9995), Line("a7a6", 20)), 600) { it.last() })

    @Test fun winningPositionAllowsSmallerErrors() = assertEquals("g1f3",
        pickWeak(emptyList(), listOf(Line("g1f3", 500), Line("a2a3", 100)), 600) { it.last() })

    @Test fun avoidsRepeatingWhenAhead() = assertEquals("e2e4", pickWeak("g1f3 g8f6 f3g1 f6g8".split(" "),
        listOf(Line("e2e4", 400), Line("g1f3", 400)), 100) { it.last() })

    @Test fun castlingSlidesKingAndRook() =
        assertEquals(2, movers("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 e1g1".split(" ")).size)

    @Test fun ratingFollowsResults() {
        assertEquals(1020, newRating(1000, 1000, 1.0, 0))
        assertEquals(980, newRating(1000, 1000, 0.0, 0))
        assertEquals(1000, newRating(1000, 1000, 0.5, 0))
        assertEquals(1010, newRating(1000, 1000, 1.0, 20))
    }

    @Test fun strengthRisesWithRating() {
        assertTrue(strengthFor(900).slack > strengthFor(1100).slack)
        assertTrue(strengthFor(1500).limited && strengthFor(1500).elo == 1500)
    }

    @Test fun profileCountsStreaks() {
        val win = Record(1L, "You", "Chery Tina", "1-0", listOf("e2e4"))
        val stats = profile(listOf(win.copy(result = "0-1"), win, win))
        assertEquals(2, stats.wins)
        assertEquals(2, stats.streak)
    }

    @Test fun puzzleRoundTrip() {
        val puzzle = Puzzle("e2e4 e7e5".split(" "), "g1f3", "d1h5", 2, 1)
        assertEquals(puzzle, decodePuzzle(puzzle.encode()))
    }

    @Test fun onlyClearLessonsBecomePuzzles() {
        assertTrue(worthLearning("Blunder", "g1f3", "d1h5", 40, -400))
        assertTrue(!worthLearning("Blunder", "g1f3", "d1h5", -600, -900))
        assertTrue(!worthLearning("Good", "g1f3", "d1h5", 40, 0))
    }

    @Test fun moodFollowsEventsAndPersists() {
        assertEquals(Mood.FRUSTRATED, nextMood(Mood.CONFIDENT, 400, 0, false, false))
        assertEquals(Mood.HAPPY, nextMood(Mood.CALM, 0, 400, false, false))
        assertEquals(Mood.HAPPY, nextMood(Mood.HAPPY, 80, 90, false, false))
        assertEquals(Mood.CELEBRATING, nextMood(Mood.CALM, 0, 10000, true, true))
    }

    @Test fun backupRoundTripAndDamage() {
        val backup = Backup(mapOf("game" to mapOf("rating" to 1040, "adaptive" to true)),
            mapOf("games.txt" to Record(1L, "You", "Chery Tina", "1-0", listOf("e2e4")).encode()))
        val text = encodeBackup(backup)
        assertEquals(backup, decodeBackup(text))
        assertTrue(decodeBackup(text.dropLast(3)) == null)
        assertTrue(decodeBackup(text.replaceFirst("|I|", "|S|")) == null)
    }

    @Test fun startingKingsAndQueens() {
        val board = boardOf(emptyList())
        listOf("E1" to "WHITE_KING", "D1" to "WHITE_QUEEN", "E8" to "BLACK_KING", "D8" to "BLACK_QUEEN").forEach { (at, piece) ->
            assertEquals(piece, board.getPiece(com.github.bhlangonijr.chesslib.Square.valueOf(at)).name)
        }
    }

    @Test fun puzzleLinesVaryAndNeverNameTheEngine() {
        listOf("puzzleThink", "puzzleRight", "puzzleWrong", "puzzleStuck").forEach { key ->
            val first = say(key)
            assertTrue(first != say(key) && !first.contains("Stockfish"))
        }
    }

    @Test fun backupCarriesAnalysisAndRejectsOtherPaths() {
        val good = Backup(emptyMap(), mapOf("analysis/123.txt" to "e2e4"))
        assertEquals(good, decodeBackup(encodeBackup(good)))
        assertTrue(decodeBackup(encodeBackup(Backup(emptyMap(), mapOf("analysis/../x.txt" to "a")))) == null)
    }

    @Test fun reportNeedsEnoughGames() {
        val game = GameStat(1.0, 80.0, listOf("Best"), setOf("hanging"), "Open Game", false, null, false)
        assertTrue(report(listOf(game)).single().contains("Review 2 more"))
        assertTrue(weaknesses(listOf(game, game)).isEmpty())
        assertEquals(3, weaknesses(listOf(game, game, game)).single().second)
    }

    @Test fun autoBackupKeepsTheFullerCopy() {
        val one = Backup(emptyMap(), mapOf("games.txt" to "a"))
        val none = Backup(emptyMap(), emptyMap())
        assertTrue(!safeToReplace(one, none) && safeToReplace(none, one) && safeToReplace(null, none))
    }

    @Test fun matingPuzzleIsEasier() =
        assertEquals("Easier", difficulty(Puzzle("f2f3 e7e5 g2g4".split(" "), "d8h4", "a7a6")))

    @Test fun habitsNeedThreeGames() {
        val game = Record(1L, "You", "Chery Tina", "1-0", "e2e4 e7e5 d1h5 b8c6".split(" "))
        assertTrue(habits(listOf(game, game)).isEmpty())
        val found = habits(listOf(game, game, game)).first { it.key == "early queen" }
        assertEquals(3, found.games)
        assertEquals("high", found.confidence)
    }

    @Test fun waryChoiceStaysCloseAndLegal() {
        val moves = "e2e4".split(" ")
        val pool = listOf(Line("g8f6", 0), Line("g8h6", -10), Line("a7a6", -200))
        val pick = wary(pool, moves, "kingside") { it.first() }
        assertTrue(pick.score >= -30)
        assertTrue(boardOf(moves).legalMoves().any { it.toString() == pick.move })
        assertEquals("a7a6", wary(pool.takeLast(1), moves, "kingside").move)
    }

    @Test fun arrowsBelongToTheirPosition() {
        val line = "e2e4 e7e5 d1g4 d7d5".split(" ")
        val shown = steps(line.dropLast(1), "Blunder", "g1f3", "d7d5")
        assertTrue(shown.any { it.title.startsWith("Loose queen") || it.title.startsWith("Threat") })
        shown.forEach { step ->
            val arrow = step.marks.first { it.length == 4 }
            assertTrue(boardOf(step.moves).legalMoves().any { it.toString().startsWith(arrow) })
        }
    }
}
