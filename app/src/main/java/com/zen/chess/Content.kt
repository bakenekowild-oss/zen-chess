package com.zen.chess

data class Puzzle(
    val title: String,
    val fen: String,
    val solutionUci: String,
    val type: String,
    val hint: String
)

data class Lesson(
    val title: String,
    val text: String,
    val fen: String,
    val expectedUci: String
)

data class Course(val title: String, val subtitle: String, val lessons: List<Lesson>)

object Content {
    val puzzles = listOf(
        Puzzle("Back Rank Mate", "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8", "Tactics", "The king has no escape square. Use the rook."),
        Puzzle("Scholar's Mate", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "h5f7", "Opening", "f7 is defended only by the king."),
        Puzzle("Fool's Mate", "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 1", "d8h4", "Opening", "The diagonal to the king is open."),
        Puzzle("Knight Fork", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7", "Tactics", "Attack king and rook at the same time."),
        Puzzle("Smothered Pattern", "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "g5f7", "Tactics", "The king is trapped by its own pieces."),
        Puzzle("Queen Mate", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7", "Endgame", "Cover every escape square."),
        Puzzle("Pin Win", "4k3/8/8/4q3/8/8/8/4R1K1 w - - 0 1", "e1e5", "Tactics", "The queen stands in front of the king."),
        Puzzle("Discovered Attack", "r3k3/8/8/3N4/8/8/8/3QK3 w - - 0 1", "d5c7", "Tactics", "Move the knight with check and open the queen line."),
        Puzzle("Promotion", "8/P7/8/8/8/8/k6K/8 w - - 0 1", "a7a8q", "Endgame", "Make a new queen."),
        Puzzle("Opera Mate", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8", "Tactics", "Morphy's famous finish. Sacrifice the queen."),
        Puzzle("Lucena Bridge", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4", "Endgame", "Build a bridge with the rook to shield your king."),
        Puzzle("Save The Queen", "4k3/8/8/8/8/8/4r3/4QK2 w - - 0 1", "e1e2", "Blunder", "Your queen is attacked. Capture the attacker.")
    )

    val courses = listOf(
        Course("Famous Openings", "Italian, Sicilian, London, Queen's Gambit, King's Indian", listOf(
            Lesson("Italian Game", "After 1.e4 e5 2.Nf3 Nc6, play Bc4. The bishop targets f7, the weakest square. Plan: c3 and d4 to build a strong centre.", "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 1", "f1c4"),
            Lesson("Sicilian Defense", "Black answers 1.e4 with c5, fighting for d4 without mirroring White. White develops with Nf3 and prepares d4. Sharp, unbalanced games follow.", "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq c6 0 1", "g1f3"),
            Lesson("London System", "Play d4, then Bf4 before e3 locks the bishop in. Solid structure: pawns d4-e3-c3, bishop outside the chain, knight to f3, castle kingside.", "rnbqkbnr/ppp1pppp/8/3p4/3P4/8/PPP1PPPP/RNBQKBNR w KQkq - 0 1", "c1f4"),
            Lesson("Queen's Gambit", "After 1.d4 d5, offer the c-pawn with c4. It is not a real sacrifice: if Black takes, White gains the centre with e3 and Bxc4.", "rnbqkbnr/ppp1pppp/8/3p4/3P4/8/PPP1PPPP/RNBQKBNR w KQkq - 0 1", "c2c4"),
            Lesson("King's Indian Defense", "Black lets White build a big centre, then attacks it with e5 or c5. White develops Nc3, the most natural move, supporting e4 and d5 breaks.", "rnbqkb1r/pppppp1p/5np1/8/2PP4/8/PP2PPPP/RNBQKBNR w KQkq - 0 1", "b1c3")
        )),
        Course("Tactics Mastery", "Fork, pin, skewer, discovered attack, smothered mate", listOf(
            Lesson("Knight Fork", "A fork attacks two targets at once. Knights fork best because they jump. Find the check that also attacks the rook.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7"),
            Lesson("The Pin", "A pinned piece cannot move without exposing something bigger behind it. The queen is pinned to the king. Capture it.", "4k3/8/8/4q3/8/8/8/4R1K1 w - - 0 1", "e1e5"),
            Lesson("Skewer Idea", "A skewer is a reverse pin: the valuable piece is in front and must move, exposing the piece behind. Here the rook check on the back rank wins because the king has no flight.", "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8"),
            Lesson("Discovered Attack", "Move one piece to unleash another behind it. Move the knight with check; the queen line opens and the rook falls next.", "r3k3/8/8/3N4/8/8/8/3QK3 w - - 0 1", "d5c7"),
            Lesson("Smothered Mate", "A knight mates a king surrounded by its own pieces. Classic pattern: Qg8+ Rxg8, then Nf7#. Here one knight move finishes it.", "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "g5f7")
        )),
        Course("Strategy", "Prophylaxis, pawn structure, weak squares, piece activity", listOf(
            Lesson("Prophylaxis", "Ask what your opponent wants, then stop it. In the Italian, d3 supports e4, opens the bishop, and prevents central breaks before they happen.", "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "d2d3"),
            Lesson("Pawn Break", "Pawn structure decides plans. Against a d5 pawn, the f4 break challenges the centre and opens lines for your pieces.", "4k3/8/8/3p4/3P4/8/5P2/4K3 w - - 0 1", "f2f4"),
            Lesson("Weak Square Outpost", "A square no enemy pawn can attack is an outpost. Plant the knight on d5 where it attacks and cannot be chased by pawns.", "r3k3/8/8/8/8/2N5/8/4K3 w - - 0 1", "c3d5"),
            Lesson("Piece Activity", "Rooks belong on open files. Bring the rook to the d-file where it pressures the centre and is ready for the seventh rank.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1d1")
        )),
        Course("Endgames", "Lucena, Philidor, opposition, rook endgames", listOf(
            Lesson("Lucena Position", "The winning method in rook and pawn vs rook: build a bridge. Rook to the fourth rank shields the king from checks while the pawn promotes.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4"),
            Lesson("Philidor Defense", "The drawing method: keep your rook on the sixth rank to stop the enemy king advancing. Only when the pawn reaches the sixth do you drop behind and check.", "8/8/3rk3/8/8/3K4/3P4/8 b - - 0 1", "d6a6"),
            Lesson("Opposition", "Kings facing each other with one square between: the side not to move holds the opposition and gains ground. Step forward and take it.", "8/8/8/4k3/8/8/4K3/8 w - - 0 1", "e2e3"),
            Lesson("Queen Mate Pattern", "King and queen mate: cut off escape squares, bring your king close, then mate on the edge. Finish it now.", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7"),
            Lesson("Rook Endgame Activity", "Active rook beats passive rook. Check the king and attack the pawn from the side. Give the check that keeps your rook active.", "8/8/8/8/8/8/k1P5/2K4R w - - 0 1", "h1h2")
        )),
        Course("Grandmaster Habits", "Calculation, candidate moves, blunder check", listOf(
            Lesson("Candidate Moves", "Grandmasters list 2-3 candidate moves before calculating. Checks first: find the checking fork among all candidates.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7"),
            Lesson("Blunder Check", "Before every move ask: what changed, what is attacked, what checks exist? Your queen is attacked. The blunder check saves it by capturing.", "4k3/8/8/8/8/8/4r3/4QK2 w - - 0 1", "e1e2"),
            Lesson("Calculation", "Calculate forcing lines to the end: checks, captures, threats. Morphy's queen sacrifice works because every reply is forced. Play it.", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8"),
            Lesson("The Squeeze", "Carlsen style: improve your worst piece, restrict counterplay, repeat. Bring the rook to the open file and increase pressure step by step.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1d1")
        )),
        Course("Famous Games", "Morphy, Fischer, Carlsen lessons", listOf(
            Lesson("Morphy Opera Game", "Paris 1858. Morphy sacrificed piece after piece for development and open lines. Final blow: Qb8+!! Nxb8, Rd8 mate. Development and open lines beat material.", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8"),
            Lesson("Fischer Attack", "Fischer punished weak squares ruthlessly, especially f7 and dark squares around the king. Find the mate on f7.", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "h5f7"),
            Lesson("Carlsen Endgame", "Carlsen wins drawn-looking endgames by activity and patience. The Lucena bridge is the technique behind countless rook endgame wins. Build it.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4")
        )),
        Course("Famous Players Tactics", "Morphy, Fischer, Kasparov, Carlsen, Tal, Capablanca patterns", listOf(
            Lesson("Morphy Attack", "Morphy pattern: develop fast, open lines, sacrifice to keep the king in the centre. Opera Game finish: queen sacrifice forces mate next move. Play Qb8+.", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8"),
            Lesson("Fischer Endgame", "Fischer pattern: precise rook endgame technique, active king, no wasted moves. Build the Lucena bridge and promote.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4"),
            Lesson("Kasparov Dynamic", "Kasparov pattern: dynamic initiative over material, central break at the right moment. In the Italian, strike with d4 and open the centre while Black is undeveloped.", "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "d2d4"),
            Lesson("Carlsen Squeeze", "Carlsen pattern: improve the worst piece, restrict counterplay, squeeze slowly. Rook to the open d-file increases pressure with no risk.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1d1"),
            Lesson("Tal Sacrifice", "Tal pattern: sacrifice on f7 to drag the king out and attack with every piece. Calculation first: check every king move before sacrificing. Play Bxf7+.", "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "c4f7"),
            Lesson("Capablanca Simplicity", "Capablanca pattern: simple clear moves, trade into a winning endgame, king activity decides. Take the opposition and gain ground.", "8/8/8/4k3/8/8/4K3/8 w - - 0 1", "e2e3")
        ))
,
        Course("GM Student Path", "Daily pro routine, mistake puzzles, 90-day plan, milestones", listOf(
            Lesson("Daily Pro Routine", "60-90 min daily: 20 min tactics puzzles, 1 game vs AI with full review, 15 min endgame, 10 min opening lines, note every mistake type. Consistency beats weekend marathons. Start with the blunder check: save your queen.", "4k3/8/8/8/8/8/4r3/4QK2 w - - 0 1", "e1e2"),
            Lesson("Mistake Puzzle Plan", "Your recorded mistakes become puzzles first. Train weakest type most: if forks beat you, solve fork puzzles until the pattern is instant. Find the fork.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7"),
            Lesson("90-Day Plan Weeks 1-4", "Weeks 1-4: blunder check every move, back-rank and fork/pin patterns, one opening as White and Black. Finish the back-rank mate pattern.", "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8"),
            Lesson("90-Day Plan Weeks 5-8", "Weeks 5-8: calculation depth, candidate moves, rook endgames Lucena and Philidor, review every loss. Build the Lucena bridge.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4"),
            Lesson("90-Day Plan Weeks 9-12", "Weeks 9-12: famous player patterns, squeeze technique, tournament-style long games vs Expert AI, mistake count must fall. Promote and finish cleanly.", "8/P7/8/8/8/8/k6K/8 w - - 0 1", "a7a8q"),
            Lesson("Rating Milestones", "Honest ladder: 800 stop hanging pieces, 1200 tactics patterns, 1600 calculation and endgames, 2000 deep preparation, 2200+ master level. GM title needs 2500 FIDE plus norms and takes years. No shortcut, daily work wins. Mate with the queen.", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7")
        ))

    )
}
