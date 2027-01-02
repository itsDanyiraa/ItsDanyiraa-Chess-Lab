# Changelog

## 4.1.1
- New move-quality badge artwork on the board during games and in the Arena move list.
- Book and Missed Win keep their symbols. Good Defense and Forced Move artwork is included but the app has no such ratings yet.

## 4.1.0
- Pawn-structure comments are silent while tactics decide the position, and otherwise state the compensation and the engine's verdict.
- Back-rank, sacrifice, conversion, passed-pawn, mate-threat and defensive-resource notes, each checked on the board.
- Arena tactic explanations address Stockfish, not the viewer.
- Natural wording for remembered habits; strengths in the tracker.
- Lazy saved-games list, background memory work, synced file writes, Arena history kept on merge.

## 4.0.10
- Merge restore; atomic file writes; cached tracker work off the main thread; unsettled exchanges are not scored.

## 4.0.9
- Tactical tracker (found and missed, by colour, trend and confidence); multi-move line steps with other defences; weakness-aware greeting.

## 4.0.8
- Arena: Tina and Stockfish now play the engine's best move from the identical full-strength search. The style filter no longer changes Arena moves (it still applies to your games against Tina).
- Arena: before a tactical move Tina explains it with arrows: mate, mate threats, sacrifices, deflection, interference, overloaded defenders, forks, pins, skewers, discovered attacks and longer combinations.
- A stopped engine process is started again.

## 4.0.7
- Tactical playing style for Tina between near-equal engine moves, in both modes; defends when worse, simplifies when winning.

## 4.0.6
- Positional coaching: passed pawns, shut-in bishops, weak colour squares, active endgame kings.

## 4.0.5
- Deeper notes for repeated mistakes, back-rank warnings, more Arena openers.

## 4.0.4
- Study unreviewed games from Profile; practice suggestions; overloaded defenders; Tina remembers her own Arena slips.

## 4.0.3
- Your progress: weaknesses from analysed games, with improving or getting worse.
- Arena memory records the engine setup; older limited-strength matches are set aside once three full-strength ones exist.
- Less repeated wording across games; doubled and isolated pawn explanations.

## 4.0.2
- Change Log screen in Settings.
- Arena matches are saved after every move and can be continued or discarded; the Arena pauses in the background.

## 4.0.1
- Arena: Stockfish now plays with the same full-strength search as Tina. The Stockfish setting is removed.
- Arena: the description reads "Tina plays at her full strength."
- Arrows and dialogue name every relevant protector (up to three, plus one lined up behind), attackers, and two pieces bearing on one target. Pinned pieces are not counted as protectors.
- Arena: Tina sometimes adds the reply she expects and her next idea, with arrows.
- Analysis: a "Team play" chip shows the same relationships.

## 3.9.0
- Below 1320 the opponent searches deeper and favours good moves, takes free pieces and slips only sometimes.
- Arena arrows also show a protecting piece and a possible exchange.
- Settings screen (backup, licences), Profile button and Rivalry tab.

## 3.8.0
- Summary headings are now Your Mistake, Tina's Mistake and Stockfish's Mistake; lessons name the actual mover.
- Third-party notices, licence texts, Stockfish source and an in-app licences screen. The build publishes the engine's corresponding source.

## 3.7.2
- Coaching: during a game against her, Tina connects what just happened to your saved games (loose pieces, repeated knight moves, knights on the rim, missed free pieces). Each needs three earlier games, and she speaks only after the fact.
- Engines: a move that only goes back and forth is replaced when the engine rates another at least as highly. Perpetual checks and repetitions that save a worse game are kept. Applies to Engine vs Engine and to Tina at 1320 and above.
- A knight or bishop that returned home no longer counts as a new piece.
- Analysis arrows: the recommended move, and the attack it would open, are shown together in separate colours. Arrows for the current position are hidden while an earlier one is displayed.
- Arena arrows: drawn for the squares Tina names, plus a separate colour for the reply she expects.
- Attribution: analysis text, Summary and Tina's lessons say "You", "I" or the engine's name according to who moved, and include Tina's own mistakes.

## 3.2.0
### Tina's Arena
- Tina says what she did, why, and what to watch for, using checks on the board and the engine lines already computed.
- She admits her own mistakes instead of presenting them as plans, and points out her opponent's when something is left to win.
- Recaptures are no longer described as winning material.
- Routine moves are commented on less often, and each lesson wording appears at most once per game.
- Comments start with the move they are about.

### Endgame training
- A wrong move is explained, taken back after a moment, and you can try again from the same position.
- "Try again" is now "Start over".
- Incorrect moves and retries are counted separately. "Mastered" still needs three solves without a wrong move.
- Older progress is unchanged.

### Fixes
- Move notation now works from exercise positions.
