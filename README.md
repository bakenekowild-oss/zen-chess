# Zen Chess

Epic chess app. English interface. No API key. Engine, courses and puzzles run on the phone; internet is used only to fetch your public Chess.com games by username.

## v10
- Performance Comparison radar (Analyse -> Performance Radar): Opening, Tactics,
  Ending, Advantage Conversion, Resourcefulness and Time Management scores from
  your analysed Chess.com games, rating-range peer comparison clearly labelled
  as an ESTIMATE (not measured peer data), interpretation per aspect with %,
  verdict vs peer estimate, fix, linked lesson and Review/Train button.
  Advantage/resourcefulness use engine eval signals (+200cp / -200cp) recorded
  during batch analysis; older batches show labelled fallbacks until re-run.
- Studies / Training Library (Learn tab): structured studies grouped by
  Openings / Middlegame / Endgames / Positional / Master Games / Other with
  lesson counts, search modules by title or description, bookmarked courses,
  My Studies (save your own mistake positions and replay them as long puzzles),
  themed practices (fork, pin, Lucena, sacrifice, restriction, calculation...).
- Knowledge expanded: 14 courses, 68 lessons (new Openings II, Middlegame Plans,
  Positional Play, Master Games II, Endgames II, Calculation & Defence) and
  13 knowledge chapters. Every new lesson move verified legal with the engine.
- versionCode 13 / versionName 10.0. Install over v9, do not uninstall.

## v8
- Full game review fixed: completed/imported/Chess.com games review EVERY move;
  in-progress games are labelled clearly (moves played so far only)
- Review transport: Prev/Next with end-of-review message, Start/End, auto-play,
  tappable full move list (tap any move to jump), accuracy summary
- Tough long super-important puzzles: own-mistake puzzles need 4-5 best moves
  in a row (only near-best within 30cp accepted), opponent replies, rating shown
- Puzzles unlock after exactly one analysed completed game (first batch game counts)
- Duplicate audit: Home info-only, one PDF button, no Solution/Hint duplicate,
  username entered once, opening stats only on Stats page
- New epic premium navy/emerald/gold king-crown + knight adaptive icon

## v7
- Premium navy/emerald/gold UI, duplicate options removed (each feature one entry point), subtle animations
- Puzzles locked until first game analysed ('Analyse a game first'); then mistake/spot puzzles unlock

## Features
- Play vs AI: 5 levels, Beginner 500 to Grandmaster 2400+
- Pass and play: 2 players on one phone
- Turn indicator, opponent thinking indicator, last move highlight, move list
- Legal moves only: castling, en passant, promotion, check, checkmate, stalemate, draws
- Eval bar, hint arrow (hint uses deepest timed search, labelled Brilliant/Best with tactic name)
- Undo takes back the AI move so you can play that move yourself; AI then continues
- Resign, flip board, play as White or Black
- Game review: accuracy plus move-by-move board replay (Prev / Next under the
  board) for your own games and imported Chess.com / PGN games. Symbol badge on
  the played piece: Brilliant !!, Excellent !, Best ★, Good ✓, Inaccuracy ?!,
  Mistake ?, Blunder ??. Cyan arrow shows the best move, explanation per move
  (why it hurts, what the best move does, tactic/threat, plan), and 10-Step Plan
  shows the engine principal variation up to 10 moves ahead.
- Mistakes recorded on the phone; puzzles are generated from your own mistakes first
- Built-in puzzles by weakness type: Opening, Tactics, Endgame, Blunder
- Free grandmaster courses: Famous Openings (Italian, Sicilian, London, Queen's Gambit,
  King's Indian), Tactics (fork, pin, skewer, discovered, smothered mate), Strategy
  (prophylaxis, pawn structure, weak squares, piece activity), Endgames (Lucena,
  Philidor, opposition, rook endgames), Grandmaster Habits (calculation, candidate
  moves, blunder check), Famous Games (Morphy Opera Game, Fischer, Carlsen)
- Famous Players Tactics course: Morphy attack, Fischer endgame, Kasparov dynamic,
  Carlsen squeeze, Tal sacrifices, Capablanca simplicity
- GM Student Path course: daily pro routine, mistake-data puzzle plan, 90-day plan,
  honest rating milestones (GM takes years, no guarantee)
- Course popups: tap a course title for its overview; tap a lesson for a full
  explanation popup (what/why, key ideas, plan steps, common mistakes, example
  moves), then Play The Move. Correct move shows a recap popup with Next Lesson.
  All 38 lessons have detailed explanations. Puzzles show explanation popups
  after solving or missing.
- Import review (Review tab): paste a PGN from Chess.com Share / Download PGN,
  choose Review As White or Black, get accuracy, Best/Mistake/Blunder per move,
  and mistakes saved as puzzles. No login needed.
- Import FEN: load any position, see evaluation, top 3 candidate moves and best
  move, explore moves on the board, or play vs AI from that position.
- My Chess.com Games: enter your Chess.com username only (password is NEVER
  needed or asked). The app uses the Chess.com public API
  (api.chess.com/pub/player/{username}/games/archives), lists your latest games
  (date, opponent, result, time class), and tapping one reviews the full game
  with mistakes saved as puzzles. Internet permission is used only for this.
- Progress, record and mistakes saved locally on the phone

## Build the APK (GitHub Actions)
1. Create a new GitHub repository named `zen-chess` (public or private, empty).
2. Download `Zen Chess app v4.zip` on the phone.
3. In Termux, run one command at a time:

```
cd ~
git clone https://github.com/bakenekowild-oss/zen-chess.git
cd ~/zen-chess
unzip -o ~/storage/downloads/"Zen Chess app v4.zip"
git add -A
git commit -m "Zen Chess v4 separate pages batch analysis"
git push
```

4. Open the repo on GitHub, go to Actions, wait for **Build Zen Chess APK** to turn green.
5. Open the run, download the `zen-chess-debug-apk` artifact, unzip it, install `app-debug.apk`.
6. If Android asks, allow install from your browser/files app once.

## Notes
- Engine v2: iterative deepening with time budget (Grandmaster thinks about 2.5s),
  transposition table, null-move pruning, late move reductions, killer/history move
  ordering, aspiration windows, principal variation search, deeper quiescence with
  delta pruning, opening book (Italian, Ruy Lopez, Sicilian, French, Caro-Kann,
  London, Queen's Gambit, King's Indian, English, Catalan), endgame knowledge
  (KQ/KR mate drive, rook behind passed pawn, Lucena/Philidor patterns, opposition),
  contempt at top levels so the AI fights for the win instead of easy draws.
  Lower levels pick among near-best moves, never randomly hang material.
- Hint and review always use full-depth best moves. Only the AI opponent is weakened by level.
- No data leaves the phone, except the Chess.com username you type, sent only to
  api.chess.com to fetch your public games. No password is ever asked or stored.

## v4: Separate pages + Chess.com batch analysis
- Separate clear pages with top navigation: Home, Play, Learn (Courses),
  Lesson page (What/Why, Key Ideas, Plan, Mistakes, Example, Task; Prev/Next),
  Techniques & Knowledge (8 grandmaster chapters readable in-app),
  Puzzles, Review, Chess.com Batch Analysis, Profile & Progress.
  Board shows only on Play / Lesson / Puzzles / Review pages.
- Chess.com: enter username once (password never needed), tap Analyse All Games.
  Latest 30 games (latest 2 months, public API) are analysed automatically with
  progress bar and Cancel. Report shows average accuracy, blunders/mistakes per
  game, common mistakes among ALL games, weakest phase, missed attacks
  (tactic name + in how many games), games lost and why (turning point move),
  improvements-to-remember checklist, improvement plan with linked lessons.
- Each game row shows its mistake type and needs-improvement note; tap a game
  for its separate move-by-move review replay (symbols, best-move arrow,
  explanation, 10-step plan).
- Generate My Improvement PDF: saves ZenChess-Improvement-Report.pdf in app
  storage and opens the Android print dialog to save/share as PDF.
- Next puzzles are prioritized: most frequent mistake type first, then biggest loss.
- Grandmaster course PDF regenerated clearer: contents, 8 chapters, all 38
  lessons with full explanations (32 pages).

## v5: All-time Stats page + 100-game batch analysis
- New Stats page (top navigation): enter Chess.com username once, tap
  Refresh All-Time Stats. Fetches profile + ratings
  (api.chess.com/pub/player/{username} and /stats) and EVERY archive month
  from your first game (metadata only: result, ratings, time class, opening
  from PGN ECO/ECOUrl headers; no PGN stored). Progress per month, Cancel,
  results cached on phone.
- Rating cards Rapid/Blitz/Bullet/Daily: current, best, W/L/D, win% donut.
  Tactics and Puzzle Rush best. All-time total games, first game date, score.
- Charts (Canvas): rating trend for most-played format from first game,
  recent-40 vs previous-40 form, wins by colour, openings weakest-first,
  time-class breakdown, streaks, best win, worst loss.
- Engine batch analysis now latest 100 games (about 10-15 minutes, progress,
  Cancel = partial report). Accuracy trend, blunders per game, weakest phase
  and improvement vs previous batch appear on Stats after a batch run.
- Zen Insights: strongest/weakest format, colour leak, opening leak,
  accuracy direction, blunder rate - exact fixes, better than Chess.com stats.
- versionCode 7 / versionName 5.0. Install over v4.2, do not uninstall.

## v5.1: Progressive per-game batch reports
- During the latest-100 Chess.com batch analysis, each game's individual
  report card appears immediately when that game finishes: game 1, then 2,
  then 3 (opponent/date/result/accuracy/blunders/mistakes/worst move/best
  move/needs improvement).
- Running summary updates live after every game: analysed count, W/L/D,
  average accuracy, blunders/mistakes, common mistakes so far.
- Tap any finished game to open its move-by-move review while the remaining
  games keep analysing in the background. 10-Step Plan needs the engine, so
  it works after the batch finishes or is cancelled.
- Cancel keeps all finished game reports and builds the partial report.
- versionCode 8 / versionName 5.1. Install over v5, do not uninstall.

## v6: Coach redesign, playable puzzles, stronger engine
- Bottom navigation: Home / Train / Play / Analyse / Profile. Own Zen design,
  training-coach layout (no third-party assets, branding or code copied).
- Puzzles are fully playable on the board: tap piece -> legal-move dots -> tap
  target, or drag the piece. Correct/wrong feedback, opponent reply move in
  multi-move puzzles, then find the next best move. Hint, Solution, Retry.
  Puzzles run on their own thread, so they stay playable while Chess.com batch
  analysis runs in the background.
- Spot Puzzles: after each analysed game (1, 2, 3...) in the 100-game batch,
  the live report card has a "Spot Puzzles" button with playable puzzles from
  that game's mistakes/misses, on the spot, while analysis continues.
- Train hub: Puzzle Trainer by weakness, Blunder Preventer (your biggest
  blunders), Endgame Trainer, Puzzle Rush (3 minutes, best score saved),
  Advantage Conversion, courses, techniques.
- Analyse hub: AI Coach summary from your real analysis data, game review,
  Chess.com batch, all-time stats, Opening Explorer/repertoire from your own
  games, Opponent Scouting (most faced, score, nemesis).
- Engine strengthened toward Stockfish level as far as free/offline allows:
  iterative deepening (Grandmaster level 4s, hint 3.5s), transposition table
  with depth-preferred replacement, null-move pruning, log-formula late move
  reductions, futility + SEE pruning in quiescence, countermove + history
  gravity ordering, tighter aspiration windows, positional eval (mobility,
  king safety/pawn shield, pawn structure, rook open files/7th rank, knight
  outposts, centre), 32-line opening book, endgame knowledge (Lucena/Philidor,
  opposition, mate drive). Honest limit: this does NOT equal Stockfish, whose
  NNUE network and years of tuning are far stronger. Integrating the real
  Stockfish binary is legally possible under GPLv3 (with licence/source
  obligations and a native build per CPU architecture); it is not bundled here.

## v11 (2026-12-18)
- Analyse range select: latest-100 games, sliders + presets 1-20 / 21-50 / 51-100 / 1-100 (1 = most recent). Only selected range analysed.
- Mistakes practical: each game card lists top 5 mistakes; tap one -> board animates played move vs best move, then you play best line vs AI from that position.
