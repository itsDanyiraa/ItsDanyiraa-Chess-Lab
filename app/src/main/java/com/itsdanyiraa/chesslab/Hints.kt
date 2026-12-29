package com.itsdanyiraa.chesslab

import com.github.bhlangonijr.chesslib.Square

private var turn = 0

/** An idea drawn from the engine's move. It never names a square. */
fun hintFor(moves: List<String>, best: String): String {
    val board = boardOf(moves)
    val move = board.legalMoves().first { it.toString() == best }
    val piece = board.getPiece(move.from).pieceType.name.lowercase()
    val target = board.getPiece(move.to)
    val motif = motifs(moves + best).firstOrNull()?.first
    val wins = target.name != "NONE" && see(board, move.to) > 0
    val danger = threat(board)
    val after = boardOf(moves + best)
    val options = when {
        after.isMated() -> listOf("There is a checkmate here. Look at every check.", "Their king has no way out if you find the right check.")
        motif == "fork" -> listOf("Your $piece may be able to attack two things at once.", "Look for a double attack with your $piece.")
        motif == "pin" -> listOf("Can your $piece pin something to a bigger piece?", "Look along your $piece's lines for a pin.")
        motif == "skewer" -> listOf("Two enemy pieces share a line. Can your $piece use that?", "Think about a skewer with your $piece.")
        motif == "discovered" -> listOf("Think about a discovered attack. Which piece is blocking another?", "Moving your $piece could uncover something.")
        wins -> listOf("Something of theirs is not defended well enough. Can your $piece use that?", "Count the attackers and defenders. Your $piece may win material.")
        after.isKingAttacked() -> listOf("Look for a useful check with your $piece.", "Your $piece can put their king under pressure.")
        danger != null -> listOf("Deal with a threat first: your ${danger.first} needs attention.", "Before attacking, check that your ${danger.first} is safe.")
        piece == "king" -> listOf("Is your king as safe as it could be?", "Think about where your king belongs.")
        target.name != "NONE" -> listOf("There is a trade worth calculating for your $piece.", "Would an exchange with your $piece help you?")
        piece in listOf("knight", "bishop") -> listOf("Your $piece could be more active. What could it influence?", "Can your $piece put pressure on the centre or an enemy piece?")
        piece == "rook" -> listOf("Is there an open or useful file for your rook?", "Your rook can do more than it does now.")
        piece == "pawn" -> listOf("A pawn move could gain space or ask a question.", "Think about which pawn could challenge their setup.")
        else -> listOf("Your queen has a way to make a threat without overreaching.", "Where could your queen influence more of the board?")
    }
    return options[turn++ % options.size]
}
