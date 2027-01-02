package com.itsdanyiraa.chesslab

/** Add each new version at the top. Separate several items with a new line. */
data class Release(val version: String, val date: String, val added: String = "", val improved: String = "",
    val fixed: String = "", val engine: String = "") {
    fun sections() = listOf("New Features" to added, "Improvements" to improved, "Bug Fixes" to fixed,
        "Engine & Coaching" to engine).filter { it.second.isNotEmpty() }.map { it.first to it.second.split("\n") }
}

val releases = listOf(
    Release("4.1.1", "2 January 2027", improved = "New badge artwork for move ratings."),
    Release("4.1.0", "2 January 2027", added = "Strengths in the tactical tracker.",
        improved = "Long lists of saved games scroll smoothly, and memory is worked out in the background.\nMerging a backup also brings back older Arena matches.",
        fixed = "Tina no longer speaks to you as if you were Stockfish in the Arena.\nMaterial losses are only counted once the exchanges have finished.",
        engine = "Pawn weaknesses are judged with the tactics and the engine's verdict.\nBack-rank mates, winning positions, passed pawns and sacrifices are explained.\nRemembered habits are said in plain words."),
    Release("4.0.10", "2 January 2027", added = "Merge a backup into your current data.",
        improved = "The tactical tracker loads without freezing the screen.",
        fixed = "Files are saved more safely.\nMove lines no longer claim a material result in the middle of an exchange."),
    Release("4.0.9", "2 January 2027", added = "Tactical tracker in Profile, split by White and Black.\nStep through the engine's multi-move line with arrows.",
        engine = "Tina's opening words can mention a recurring weakness for the colour you play."),
    Release("4.0.8", "2 January 2027", improved = "In the Arena, both players now play the engine's best move from the same search.",
        fixed = "A stopped chess engine is started again.",
        engine = "Before a tactical move, Tina explains what she sees and shows it with arrows."),
    Release("4.0.7", "2 January 2027", engine = "Tina has her own tactical style: when moves are about equal she picks the one that creates more problems."),
    Release("4.0.6", "2 January 2027", engine = "Tina explains passed pawns, shut-in bishops, weak colour squares and active kings."),
    Release("4.0.5", "2 January 2027", improved = "More ways for Tina to introduce a move.",
        engine = "Longer explanations for mistakes you repeat.\nBack-rank warnings."),
    Release("4.0.4", "1 January 2027", added = "Let Tina study games you have not reviewed.\nPractice suggestions under Your progress.",
        engine = "Tina spots overloaded defenders and remembers her own recurring Arena slips."),
    Release("4.0.3", "1 January 2027", added = "Your progress section in Profile.",
        improved = "Tina repeats herself less from one game to the next.",
        engine = "Tina explains new doubled and isolated pawns.\nArena habits from full-strength matches are kept apart from older ones."),
    Release("4.0.2", "1 January 2027", added = "Change Log in Settings.\nContinue or discard an interrupted Arena match.",
        improved = "The Arena pauses when you leave the app."),
    Release("4.0.1", "1 January 2027", engine = "Both Arena players now use the same full strength.\nArrows show protectors and pieces working together."),
    Release("3.9.0", "1 January 2027", added = "Settings screen, Profile button and Rivalry history.",
        engine = "Opponents below 1320 play more sensibly and slip less often."),
    Release("3.8.0", "1 January 2027", added = "Open source licences screen.", fixed = "Mistakes are credited to whoever actually made them."),
    Release("3.7.2", "1 January 2027", engine = "Tina links what just happened to your earlier games."),
    Release("3.7.0", "1 January 2027", improved = "New name, CT Chess Lab, with a new app icon.\nFresh designs for saved games, summary, profile and endgames."),
    Release("3.6.0", "1 January 2027", engine = "Tina reacts to surprises and threats she overlooked."),
    Release("3.5.0", "31 December 2026", added = "Random colour for Tina in the Arena.", engine = "More coaching arrows.",
        fixed = "Tina no longer calls Stockfish \"you\"."),
    Release("3.4.0", "31 December 2026", engine = "Tina explains important Arena moves with arrows before playing them.", fixed = "Tina's Arena rating is easy to see."),
    Release("3.3.0", "31 December 2026", added = "Arena rating and match history.", engine = "Tina learns Stockfish's habits."),
    Release("3.2.0", "31 December 2026", engine = "Clearer Arena explanations, including Tina's own mistakes."),
    Release("3.1.0", "31 December 2026", added = "Tina's Arena and Endgame Training."),
    Release("3.0.0", "31 December 2026", added = "Lessons and highlights after a game.\nA warning before Undo makes a game unrated."))
