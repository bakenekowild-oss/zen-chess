# Zen Chess

Epic chess app. English interface. No internet. No API key. Everything runs on the phone.

## Features
- Play vs AI: 5 levels, Beginner 500 to Grandmaster 2400+
- Pass and play: 2 players on one phone
- Turn indicator, opponent thinking indicator, last move highlight, move list
- Legal moves only: castling, en passant, promotion, check, checkmate, stalemate, draws
- Eval bar, hint arrow (hint uses deepest timed search, labelled Brilliant/Best with tactic name)
- Undo takes back the AI move so you can play that move yourself; AI then continues
- Take Back button in Review as well
- Resign, flip board, play as White or Black
- Game review: accuracy, every move Best / Mistake / Blunder, engine best move shown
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
- Progress, record and mistakes saved locally on the phone

## Build the APK (GitHub Actions)
1. Create a new GitHub repository named `zen-chess` (public or private, empty).
2. Download `Zen Chess app.zip` on the phone.
3. In Termux, run one command at a time:

```
cd ~
git clone https://github.com/bakenekowild-oss/zen-chess.git
cd ~/zen-chess
unzip -o ~/storage/downloads/"Zen Chess app v2.zip"
git add -A
git commit -m "Zen Chess v2 stronger engine"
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
- No data leaves the phone.
