package com.zen.chess

data class Puzzle(
    val title: String,
    val fen: String,
    val solutionUci: String,
    val type: String,
    val hint: String,
    val explanation: String = "",
    // v8: tough, long, important puzzles
    val rating: Int = 1600,
    val targetMoves: Int = 3
)

data class Lesson(
    val title: String,
    val text: String,
    val fen: String,
    val expectedUci: String,
    val overview: String = "",
    val keyIdeas: String = "",
    val plan: String = "",
    val mistakes: String = "",
    val example: String = ""
)

data class Course(
    val title: String,
    val subtitle: String,
    val lessons: List<Lesson>,
    val overview: String = ""
)

object Content {
    val puzzles = listOf(
        Puzzle("Back Rank Mate", "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8", "Tactics", "The king has no escape square. Use the rook.", "The black king is trapped behind its own pawns on f7, g7 and h7. It has no escape square, so a rook check on the back rank is checkmate. Lesson: before you push your king pawns, and before every move, check whether your king has a flight square. A small pawn move like h6 (luft) prevents this mate."),
        Puzzle("Scholar's Mate", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "h5f7", "Opening", "f7 is defended only by the king.", "f7 is the weakest square in the starting position because only the king defends it. The bishop on c4 and queen on h5 both attack f7, so Qxf7 is checkmate. Lesson: defend f7 early with Nf6 or Qe7, and when you attack, aim two pieces at one weak square."),
        Puzzle("Fool's Mate", "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 1", "d8h4", "Opening", "The diagonal to the king is open.", "White weakened the diagonal from h4 to e1 by pushing the f-pawn and g-pawn. Qh4 is checkmate because the king cannot move and nothing can block. Lesson: never push the f-pawn and g-pawn carelessly in the opening. The king diagonal must stay closed."),
        Puzzle("Knight Fork", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7", "Tactics", "Attack king and rook at the same time.", "Nc7+ is a royal fork: the knight checks the king on e8 and attacks the rook on a8 at the same time. The king must move, so the rook falls next move. Lesson: knights fork best because they jump over pieces. Always check knight checks that land near two valuable pieces."),
        Puzzle("Smothered Pattern", "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "g5f7", "Tactics", "The king is trapped by its own pieces.", "The black king on h8 is surrounded by its own rook and pawns, so it cannot move at all. Nf7 is checkmate because a knight check cannot be blocked and no piece can capture the knight. Lesson: a king trapped by its own pieces is weak, not safe."),
        Puzzle("Queen Mate", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7", "Endgame", "Cover every escape square.", "Qg7 is checkmate because the queen covers g8 and h7, and the white king on g6 protects the queen. Lesson: queen and king mate works by cutting off escape squares first, bringing your king close, and only then delivering mate on the edge. Avoid stalemate by always leaving the enemy king one square until the final mate."),
        Puzzle("Pin Win", "4k3/8/8/4q3/8/8/8/4R1K1 w - - 0 1", "e1e5", "Tactics", "The queen stands in front of the king.", "The black queen on e5 stands directly in front of its king on e8, so it is pinned: if it moves, the rook check wins the king. Rxe5 simply captures the pinned queen. Lesson: when a valuable piece stands in front of the king on a file, rank or diagonal, attack it with a rook, bishop or queen."),
        Puzzle("Discovered Attack", "r3k3/8/8/3N4/8/8/8/3QK3 w - - 0 1", "d5c7", "Tactics", "Move the knight with check and open the queen line.", "The knight on d5 blocks the queen on d1. Moving the knight with check (Nc7+) uncovers the queen attack on the rook, and Black must answer the check first. Lesson: when your piece blocks your own rook, bishop or queen, moving it can create two threats at once."),
        Puzzle("Promotion", "8/P7/8/8/8/8/k6K/8 w - - 0 1", "a7a8q", "Endgame", "Make a new queen.", "The a-pawn is one step from becoming a queen, and the black king is too far away to stop it. a8=Q gives White a queen against a bare king, which is a simple win. Lesson: a passed pawn must be pushed. In endgames, count the race: can the enemy king reach the promotion square in time?"),
        Puzzle("Opera Mate", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8", "Tactics", "Morphy's famous finish. Sacrifice the queen.", "Morphy's famous finish from Paris 1858. Qb8+!! sacrifices the queen: the knight must capture, then Rd8 is checkmate because the bishop covers the escape. Lesson: a sacrifice works when every reply is forced. Calculate checks first, and do not fear giving material for mate."),
        Puzzle("Lucena Bridge", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4", "Endgame", "Build a bridge with the rook to shield your king.", "Rc4 builds a bridge. The white king will step out from behind the pawn, and when the black rook checks, the white rook blocks the check on the fourth rank. Then the pawn promotes. Lesson: rook and pawn against rook is won with the Lucena bridge when your pawn is on the seventh rank and your king is in front of it."),
        Puzzle("Save The Queen", "4k3/8/8/8/8/8/4r3/4QK2 w - - 0 1", "e1e2", "Blunder", "Your queen is attacked. Capture the attacker.", "The black rook attacks your queen, but the rook itself is undefended. Qxe2 captures the attacker and ends the threat. Lesson: run a blunder check before every move: what is attacked, what changed, and can I capture the attacker instead of running away?")
    )

    val courses = listOf(
        Course("Famous Openings", "Italian, Sicilian, London, Queen's Gambit, King's Indian", listOf(
            Lesson("Italian Game", "After 1.e4 e5 2.Nf3 Nc6, play Bc4. The bishop targets f7, the weakest square. Plan: c3 and d4 to build a strong centre.", "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 0 1", "f1c4",
                "The Italian Game is one of the oldest and best openings for a learner. After 1.e4 e5 2.Nf3 Nc6, White plays Bc4 and aims the bishop at f7, the weakest square in Black's camp because only the king defends it. You get fast development, a safe king after castling, and a clear central plan instead of random moves.",
                "• Bc4 attacks f7, the square defended only by the black king.\n• Develop knights and bishops before moving the queen or rook pawns.\n• Castle kingside early, then fight for the centre with c3 and d4.\n• If Black mirrors you, the game becomes a slow manoeuvring battle: improve pieces, do not rush.",
                "1. Play e4 and Nf3, attacking the e5 pawn.\n2. Play Bc4, aiming at f7.\n3. Castle kingside and play d3 or c3 to support the centre.\n4. Prepare d4 to open lines when your pieces are ready.",
                "• Playing Qh5 too early and chasing Scholar's Mate against a prepared opponent.\n• Moving the same piece again and again while other pieces sleep.\n• Pushing d4 before castling, opening lines against your own king.",
                "Main line: 1.e4 e5 2.Nf3 Nc6 3.Bc4 Bc5 4.c3 Nf6 5.d3 d6 6.O-O O-O. White next plays Re1, Nbd2-f1-g3 and prepares d4. Your task move is Bc4."),
            Lesson("Sicilian Defense", "Black answers 1.e4 with c5, fighting for d4 without mirroring White. White develops with Nf3 and prepares d4. Sharp, unbalanced games follow.", "rnbqkbnr/pp1ppppp/8/2p5/4P3/8/PPPP1PPP/RNBQKBNR w KQkq c6 0 1", "g1f3",
                "The Sicilian is Black's fighting answer to 1.e4. Instead of mirroring with e5, Black plays c5 and fights for the d4 square with a flank pawn. The position becomes unbalanced: White gets central space and attacking chances, Black gets counterplay on the c-file and a pawn majority in the centre after exchanges.",
                "• c5 challenges White's control of d4 without copying White.\n• White usually answers Nf3 and prepares d4 to open the centre.\n• After exd4 exchanges, Black gets open lines for the rooks and queen.\n• Both sides must develop fast: the Sicilian punishes slow, careless play.",
                "1. As Black, answer e4 with c5.\n2. As White, develop Nf3 and prepare d4.\n3. Open the centre with d4 only when your pieces can use the open lines.\n4. Castle, connect rooks, then attack on the side where you are stronger.",
                "• Opening the centre before developing, giving the opponent free targets.\n• Forgetting that the d6 and e6 pawns can become weak in many Sicilian lines.\n• Playing on autopilot: every Sicilian structure needs its own plan.",
                "Open Sicilian: 1.e4 c5 2.Nf3 d6 3.d4 cxd4 4.Nxd4 Nf6 5.Nc3 a6 (Najdorf). Your task move is Nf3, developing with tempo toward d4."),
            Lesson("London System", "Play d4, then Bf4 before e3 locks the bishop in. Solid structure: pawns d4-e3-c3, bishop outside the chain, knight to f3, castle kingside.", "rnbqkbnr/ppp1pppp/8/3p4/3P4/8/PPP1PPPP/RNBQKBNR w KQkq - 0 1", "c1f4",
                "The London System is a solid, easy-to-learn opening for White. The key idea is to play Bf4 before e3, so the bishop develops outside the pawn chain instead of being trapped behind it. You get the same healthy structure in almost every game, which makes it perfect for a student who wants plans, not memorization.",
                "• Play d4, then Bf4 before e3 locks the bishop in.\n• Pawn triangle d4-e3-c3 gives a rock-solid centre.\n• Knight goes to f3, bishop to d3, then castle kingside.\n• Attack plan: Ne5, h4-h5, and pressure on h7 in many lines.",
                "1. Start with d4 and answer d5 with Bf4.\n2. Play e3, Nf3, Bd3 and c3 in some order.\n3. Castle kingside and connect the rooks with Qe2 or Nbd2.\n4. Look for Ne5 and a kingside pawn push when Black is passive.",
                "• Playing e3 first and burying the c1 bishop for the whole game.\n• Trading the London bishop for a knight without a reason.\n• Pushing pawns on both wings and creating weaknesses everywhere.",
                "Typical London: 1.d4 d5 2.Bf4 Nf6 3.e3 e6 4.Nf3 c5 5.c3 Nc6 6.Nbd2 Bd6 7.Bg3 O-O 8.Bd3. Your task move is Bf4."),
            Lesson("Queen's Gambit", "After 1.d4 d5, offer the c-pawn with c4. It is not a real sacrifice: if Black takes, White gains the centre with e3 and Bxc4.", "rnbqkbnr/ppp1pppp/8/3p4/3P4/8/PPP1PPPP/RNBQKBNR w KQkq - 0 1", "c2c4",
                "The Queen's Gambit offers a pawn to gain the centre. After 1.d4 d5, White plays c4 and attacks the d5 pawn. It is not a real sacrifice: if Black captures on c4, White plays e3 and Bxc4 and gets the pawn back with a strong centre and fast development. You learn the most important opening lesson: the centre is worth more than a wing pawn.",
                "• c4 attacks d5 and asks Black to defend, capture, or give up the centre.\n• If Black takes, e3 and Bxc4 regain the pawn with development.\n• White aims for e4 later, building the ideal pawn centre d4-e4.\n• Black counterplays with c5 or e5 pawn breaks against the centre.",
                "1. Play d4, then c4 to challenge the d5 pawn.\n2. Develop Nc3 and Nf3, pinning or pressuring d5.\n3. Castle and prepare the e4 break when pieces support it.\n4. Use the c-file and central majority in the middlegame.",
                "• Grabbing the c4 pawn as Black and trying to keep it while White develops for free.\n• Playing c4 without developing pieces behind it.\n• Forgetting to castle because the centre looks safe.",
                "Queen's Gambit Declined: 1.d4 d5 2.c4 e6 3.Nc3 Nf6 4.Bg5 Be7 5.e3 O-O 6.Nf3. Accepted: 2...dxc4 3.Nf3 Nf6 4.e3 e6 5.Bxc4. Your task move is c4."),
            Lesson("King's Indian Defense", "Black lets White build a big centre, then attacks it with e5 or c5. White develops Nc3, the most natural move, supporting e4 and d5 breaks.", "rnbqkb1r/pppppp1p/5np1/8/2PP4/8/PP2PPPP/RNBQKBNR w KQkq - 0 1", "b1c3",
                "In the King's Indian, Black allows White to build a big pawn centre, then attacks it with pawn breaks like e5 and c5. It teaches a deep idea: a big centre is strong only if it can be defended. White's most natural move here is Nc3, developing a piece, supporting e4, and preparing the d5 advance that gains space.",
                "• Black fianchettoes the bishop to g7 and castles before striking the centre.\n• White builds with d4, c4, Nc3 and e4, then often pushes d5 for space.\n• Black counterattacks with e5 or c5 and kingside pawn storms with f5.\n• Both sides attack on opposite wings: speed and calculation decide.",
                "1. As White, build the centre with d4, c4, Nc3 and e4.\n2. Develop Nf3, Be2 and castle before pushing further.\n3. Push d5 to gain space when Black plays e5, closing the centre.\n4. Attack on the queenside while Black attacks your king: race with a plan.",
                "• Building the centre and then doing nothing while Black's attack arrives.\n• Pushing d5 without checking what squares and diagonals open for Black.\n• Forgetting king safety when the f-pawn storm starts.",
                "Main line: 1.d4 Nf6 2.c4 g6 3.Nc3 Bg7 4.e4 d6 5.Nf3 O-O 6.Be2 e5 7.O-O Nc6 8.d5 Ne7. Your task move is Nc3.")
        ), "Learn five openings you will meet again and again. The goal is not to memorize long lines. The goal is to understand the first moves, the pawn centre, where each piece belongs, and the plan after development. Finish this course and you will stop guessing in the opening: develop, castle, connect the rooks, then play the plan of your opening."),
        Course("Tactics Mastery", "Fork, pin, skewer, discovered attack, smothered mate", listOf(
            Lesson("Knight Fork", "A fork attacks two targets at once. Knights fork best because they jump. Find the check that also attacks the rook.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7",
                "A fork is one piece attacking two targets at the same time. The opponent can save only one. Knights are the best forking pieces because they jump over other pieces and attack in an L-shape that is hard to block. The strongest fork is a royal fork: check the king and attack the queen or rook together, because the king must move first.",
                "• A fork attacks two targets; only one can be saved.\n• Knight forks cannot be blocked, only prevented or captured.\n• Checks make forks deadly: the king move is forced.\n• Look for knight landing squares that hit king plus queen or rook.",
                "1. List every knight check you can give.\n2. For each check, ask what else the knight attacks from that square.\n3. If it attacks a rook or queen too, play it and collect the piece.\n4. Before your own moves, check if your king and queen stand on fork squares.",
                "• Placing king and queen where one knight check attacks both.\n• Seeing the check but missing the second target.\n• Forking two defended pieces and losing the knight for nothing.",
                "Here Nc7+ checks the king on e8 and attacks the rook on a8. The king moves, then Nxa8 wins the rook. Your task move is Nc7+."),
            Lesson("The Pin", "A pinned piece cannot move without exposing something bigger behind it. The queen is pinned to the king. Capture it.", "4k3/8/8/4q3/8/8/8/4R1K1 w - - 0 1", "e1e5",
                "A pin freezes a piece in place because moving it would expose something more valuable behind it. When the piece behind is the king, the pin is absolute: the pinned piece cannot move at all. Here the black queen stands in front of its king on the e-file, so the rook simply captures it.",
                "• A pin needs a line piece: rook, bishop or queen.\n• Absolute pin: king behind, the pinned piece cannot move.\n• Relative pin: moving loses something valuable, but is legal.\n• Attack a pinned piece again to win it: it cannot run away.",
                "1. Find enemy pieces standing in front of their king or queen.\n2. Line up your rook, bishop or queen on that file, rank or diagonal.\n3. Add a second attacker if the pinned piece is defended.\n4. Capture when you have more attackers than defenders.",
                "• Pinning a piece that is defended more times than you attack it.\n• Forgetting the opponent can break the pin by blocking or attacking your piece.\n• Leaving your own queen in front of your king on an open file.",
                "Here Rxe5 wins the queen because Qxe5 is impossible: the queen is pinned to the king on e8. Your task move is Rxe5."),
            Lesson("Skewer Idea", "A skewer is a reverse pin: the valuable piece is in front and must move, exposing the piece behind. Here the rook check on the back rank wins because the king has no flight.", "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8",
                "A skewer is a pin in reverse. The valuable piece stands in front and is attacked, so it must move, and the piece behind it is captured. A rook or queen check along the back rank is the classic skewer shape: the king steps aside and the piece behind falls, or, as here, there is no escape and it is checkmate.",
                "• Skewer: valuable piece in front, second piece behind it.\n• The front piece must move because it is worth more or it is the king.\n• Back-rank checks are skewers when the king has no flight square.\n• Give your king luft (h6 or g6) to escape back-rank tactics.",
                "1. Look for king and rook or queen on the same rank or file.\n2. Check the king along that line so it must step away.\n3. Capture the piece behind on the next move.\n4. Defend your own back rank before starting your attack.",
                "• Leaving the back rank weak with pawns on f7, g7, h7 and no flight square.\n• Checking without calculating where the king goes and what it attacks.\n• Missing that a skewer check can also be checkmate.",
                "Here Ra8 is checkmate: the king on g8 is trapped by its own pawns. In a skewer version, the king would move and the rook behind would fall. Your task move is Ra8#."),
            Lesson("Discovered Attack", "Move one piece to unleash another behind it. Move the knight with check; the queen line opens and the rook falls next.", "r3k3/8/8/3N4/8/8/8/3QK3 w - - 0 1", "d5c7",
                "A discovered attack happens when you move one piece and uncover the attack of the piece behind it. The moving piece can give check or create its own threat, so the opponent faces two problems at once and can solve only one. Discovered checks are the most forcing moves in chess.",
                "• The front piece moves, the back piece attacks: two threats at once.\n• Discovered check: the opponent must answer the check first.\n• Best when the moving piece also attacks something valuable.\n• Set it up by placing a rook, bishop or queen behind your own knight or pawn.",
                "1. Find your line pieces blocked by your own knight or pawn.\n2. Ask where the front piece can move with check or a threat.\n3. Play it: the uncovered attack wins material while the check is answered.\n4. Watch for the same pattern against your own king and queen.",
                "• Moving the front piece to a square where it is simply captured for free.\n• Forgetting the uncovered line might be blocked by another piece.\n• Standing your queen behind your king on an open line.",
                "Here Nc7+ moves the knight with check and opens the queen line from d1. Black answers the check, then the rook on a8 falls. Your task move is Nc7+."),
            Lesson("Smothered Mate", "A knight mates a king surrounded by its own pieces. Classic pattern: Qg8+ Rxg8, then Nf7#. Here one knight move finishes it.", "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", "g5f7",
                "Smothered mate is a knight checkmate where the king is surrounded by its own pieces and cannot move. The classic pattern is Qg8+ Rxg8 followed by Nf7 mate: the rook is forced to block the king's last escape square. It looks impossible until you see it once, then you will spot it forever.",
                "• Knight check cannot be blocked; the king must move or capture.\n• If the king's own pieces fill every escape square, it is mate.\n• The queen sacrifice on g8 forces the rook to smother its own king.\n• Look for it when a knight can reach f7 or h7 near a cornered king.",
                "1. Check if the enemy king has any flight square.\n2. See if a knight check lands where nothing can capture it.\n3. If a defender guards the mate square, deflect or sacrifice first.\n4. Play the knight check and finish the game.",
                "• Giving the king an escape square by capturing its own defenders carelessly.\n• Missing the pattern because a queen sacrifice feels too expensive.\n• Trapping your own king in the corner with rook and pawns.",
                "Here Nf7 is checkmate: the king on h8 is smothered by the rook on g8 and pawns on g7 and h7. Your task move is Nf7#.")
        ), "Tactics win material and finish games. Forks, pins, skewers, discovered attacks and smothered mate are the five patterns behind most beginner and club-level wins. In each lesson, first look for checks, captures and threats, then name the pattern out loud. When you can spot the pattern in two seconds, your rating jumps."),
        Course("Strategy", "Prophylaxis, pawn structure, weak squares, piece activity", listOf(
            Lesson("Prophylaxis", "Ask what your opponent wants, then stop it. In the Italian, d3 supports e4, opens the bishop, and prevents central breaks before they happen.", "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "d2d3",
                "Prophylaxis means asking what your opponent wants to do, and stopping it before it happens. It is the habit that separates grandmasters from attackers who only think about their own plans. In this Italian position, d3 supports the e4 pawn, opens the c1 bishop, and prevents central breaks before Black can play them.",
                "• Before your move, ask: what is my opponent threatening?\n• A prophylactic move stops the plan and improves your position at the same time.\n• d3 supports e4, frees the bishop, and keeps the centre stable.\n• Preventing a break is often stronger than reacting to it.",
                "1. Name the opponent's best next move or plan.\n2. Find a move that stops it while developing or improving a piece.\n3. Play it before starting your own attack.\n4. Repeat this question every move, especially in quiet positions.",
                "• Only thinking about your own attack and walking into counterplay.\n• Playing waiting moves that stop nothing and improve nothing.\n• Pushing d4 early and opening lines before your pieces are ready.",
                "Italian prophylaxis: 3.Bc4 Bc5 4.d3 Nf6 5.c3 d6 6.O-O. White stops ...d5 breaks and prepares d4 later. Your task move is d3."),
            Lesson("Pawn Break", "Pawn structure decides plans. Against a d5 pawn, the f4 break challenges the centre and opens lines for your pieces.", "4k3/8/8/3p4/3P4/8/5P2/4K3 w - - 0 1", "f2f4",
                "Pawn structure decides the plans in a position. A pawn break is a pawn move that challenges the enemy pawn chain, opens lines for your pieces, and changes the structure in your favour. Without a break, pieces have no open files or diagonals to work with, and the position stays locked forever.",
                "• Pawns decide where pieces can go: break the chain to open lines.\n• A break attacks the base or head of the enemy pawn chain.\n• Prepare the break with pieces first, then push the pawn.\n• After the break, use the newly opened file or diagonal immediately.",
                "1. Identify the enemy pawn chain and its weakest pawn.\n2. Bring pieces behind your breaking pawn.\n3. Push the break and calculate captures carefully.\n4. Occupy the open line with a rook or bishop at once.",
                "• Breaking before your pieces are ready, opening lines for the opponent.\n• Pushing pawns that create weak squares behind them.\n• Never breaking at all and suffocating in a locked position.",
                "Here f4 challenges the centre, gains space, and prepares to open lines for the king and rook. Your task move is f4."),
            Lesson("Weak Square Outpost", "A square no enemy pawn can attack is an outpost. Plant the knight on d5 where it attacks and cannot be chased by pawns.", "r3k3/8/8/8/8/2N5/8/4K3 w - - 0 1", "c3d5",
                "An outpost is a square in enemy territory that no enemy pawn can attack. A knight planted on an outpost is a monster: it attacks pawns and pieces, cannot be chased away by pawns, and often decides the game by itself. Weak squares are created when pawns advance and leave holes behind them.",
                "• A weak square is one no pawn can defend.\n• Knights love outposts on the fifth and sixth ranks.\n• Support the outpost knight with a pawn so pieces cannot chase it.\n• Create outposts by provoking pawn moves that leave holes.",
                "1. Find squares the enemy pawns can no longer attack.\n2. Route your knight toward the best outpost square.\n3. Support it with a pawn and bring other pieces behind it.\n4. Use the outpost to attack pawns and restrict enemy pieces.",
                "• Placing a knight where a pawn can simply kick it away.\n• Advancing your own pawns and creating weak squares for the opponent.\n• Trading your outpost knight for a passive bishop without a reason.",
                "Here Nd5 plants the knight in the centre where no pawn can chase it. From d5 it attacks f4, f6, e7, c7, b6, b4, c3 and e3. Your task move is Nd5."),
            Lesson("Piece Activity", "Rooks belong on open files. Bring the rook to the d-file where it pressures the centre and is ready for the seventh rank.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1d1",
                "Active pieces win games. A rook on an open file attacks pawns, restricts the enemy king, and is ready to invade the seventh rank. A rook stuck behind its own pawns does nothing. The simplest strategic rule is: put rooks on open files, bishops on open diagonals, and knights on outposts.",
                "• Rooks belong on open and half-open files.\n• Improve your worst piece before starting an attack.\n• An active piece is worth more than a passive piece of the same value.\n• The seventh rank is the rook's favourite invasion square.",
                "1. Find the open file or the file most likely to open.\n2. Bring the rook to that file and double rooks if needed.\n3. Challenge the enemy rook or invade when it moves.\n4. Repeat with bishops and knights: every piece needs a job.",
                "• Leaving rooks on their starting squares all game.\n• Trading active pieces for passive ones.\n• Attacking with two pieces while the rest watch.",
                "Here Rd1 centralizes the rook on the d-file, ready to support a pawn break or invade. Your task move is Rd1.")
        ), "Strategy is what you do when there is no tactic. Stop the opponent plan, improve your worst piece, create a weak square, occupy it, and break the pawn centre at the right moment. These four lessons teach you to make good moves even in quiet positions, instead of waiting and drifting."),
        Course("Endgames", "Lucena, Philidor, opposition, rook endgames", listOf(
            Lesson("Lucena Position", "The winning method in rook and pawn vs rook: build a bridge. Rook to the fourth rank shields the king from checks while the pawn promotes.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4",
                "The Lucena position is the most important winning technique in rook endgames. White has a rook and a pawn on the seventh rank, the king in front of the pawn, and Black checks from behind. The solution is building a bridge: the rook goes to the fourth rank, the king steps out, and when the checks come, the rook blocks them so the pawn can promote.",
                "• Pawn on the seventh, king in front of it, rook ready: this is winning.\n• The bridge: rook on the fourth rank shields the king from checks.\n• King steps out to the side, rook blocks the check, pawn promotes.\n• If the defending rook is passive, you may not even need the full bridge.",
                "1. Play the rook to the fourth rank, building the bridge.\n2. Step the king out from in front of the pawn.\n3. When the enemy rook checks, block with your rook.\n4. Promote the pawn and win with queen against rook.",
                "• Pushing the pawn before building the bridge and losing it to checks.\n• Keeping the king trapped in front of its own pawn.\n• Trading rooks into a drawn king and pawn ending.",
                "Lucena method: 1.Rc4 Ra1 2.Kb7 Rb1+ 3.Ka6 Ra1+ 4.Kb6 Rb1+ 5.Rb4! and the pawn promotes. Your task move is Rc4, building the bridge."),
            Lesson("Philidor Defense", "The drawing method: keep your rook on the sixth rank to stop the enemy king advancing. Only when the pawn reaches the sixth do you drop behind and check.", "8/8/3rk3/8/8/3K4/3P4/8 b - - 0 1", "d6a6",
                "The Philidor position is the drawing technique every defender must know. The defending rook stays on the sixth rank, forming a barrier that stops the enemy king from advancing in front of the pawn. Only when the pawn pushes to the sixth rank does the rook drop behind and give checks from the rear.",
                "• Rook on the sixth rank stops the enemy king crossing.\n• Wait with rook moves along the sixth rank; do not chase the pawn.\n• When the pawn reaches the sixth, go behind and check forever.\n• The attacking king has no shelter from rear checks.",
                "1. Place the rook on the sixth rank, in front of the pawn.\n2. Shuffle along the rank and wait for the pawn push.\n3. When the pawn advances to the sixth, drop the rook behind it.\n4. Check from behind until the game is drawn.",
                "• Leaving the sixth rank too early and letting the king through.\n• Checking from the side where the king can hide behind the pawn.\n• Trading rooks into a lost king and pawn ending.",
                "Philidor idea: rook stays on the sixth rank as a wall. Here Ra6 keeps the barrier and waits. Your task move is Ra6."),
            Lesson("Opposition", "Kings facing each other with one square between: the side not to move holds the opposition and gains ground. Step forward and take it.", "8/8/8/4k3/8/8/4K3/8 w - - 0 1", "e2e3",
                "Opposition is the key to king and pawn endgames. When kings face each other with one square between them, the player who does NOT have to move holds the opposition and gains ground, because the other king must step aside. In endgames the king is a fighting piece: activate it, take the opposition, and escort your pawn.",
                "• Kings one square apart: the side not to move wins the stand-off.\n• The king who must move gives way and loses ground.\n• Use opposition to push the enemy king back and promote your pawn.\n• In the endgame, bring your king to the centre immediately.",
                "1. Bring your king toward the enemy king and pawn.\n2. Step forward to take the opposition when it is offered.\n3. Force the enemy king sideways, then advance your pawn.\n4. Repeat: king first, pawn second, never rush the pawn alone.",
                "• Pushing the pawn without king support and losing it.\n• Leaving your king passive on the back rank in the endgame.\n• Giving the opposition away by moving into it at the wrong time.",
                "Here Ke3 steps forward and takes ground: Black must give way. Your task move is Ke3."),
            Lesson("Queen Mate Pattern", "King and queen mate: cut off escape squares, bring your king close, then mate on the edge. Finish it now.", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7",
                "King and queen against king is the first mate every player must master. The method is simple: use the queen to cut off the enemy king, bring your own king close, push the enemy king to the edge, then mate. The only danger is stalemate, so always leave the enemy king one legal square until the final checkmate.",
                "• Queen cuts off ranks and files like a fence.\n• Your king must help: queen alone cannot mate safely.\n• Push the enemy king to the edge or corner.\n• Beware stalemate: leave one escape square until mate.",
                "1. Place the queen a knight-move away to restrict the king.\n2. Bring your king up to support the queen.\n3. Shrink the box move by move toward the edge.\n4. Deliver mate protected by your king.",
                "• Stalemating the king by covering every square without check.\n• Checking endlessly without bringing your king closer.\n• Letting the queen be captured by moving next to the enemy king unprotected.",
                "Here Qg7 is checkmate, protected by the king on g6, covering g8 and h7. Your task move is Qg7#."),
            Lesson("Rook Endgame Activity", "Active rook beats passive rook. Check the king and attack the pawn from the side. Give the check that keeps your rook active.", "8/8/8/8/8/8/k1P5/2K4R w - - 0 1", "h1h2",
                "Rook endgames are drawn or won by activity. An active rook checks the enemy king, attacks pawns from the side and behind, and restricts counterplay. A passive rook defending a pawn loses slowly. The golden rule: rooks belong behind passed pawns, yours or the opponent's, and checks are your best friend.",
                "• Active rook beats passive rook, even a pawn down sometimes.\n• Check the king to gain time and improve your rook.\n• Attack pawns from the side; defend your pawn from the side too.\n• Cut the enemy king off from the action with rook checks.",
                "1. Give check to drive the enemy king away from your pawn.\n2. Place the rook where it protects your pawn and attacks theirs.\n3. Keep checking and improving; do not settle for passivity.\n4. Push your passed pawn when the enemy king is cut off.",
                "• Defending a pawn passively from the front.\n• Trading into a lost king and pawn ending.\n• Letting the enemy rook get behind your passed pawn.",
                "Here Rh2+ checks the king on a2 and protects the c2 pawn from the side. Activity plus protection in one move. Your task move is Rh2+.")
        ), "Endgames reward technique, not hope. Lucena wins rook and pawn against rook, Philidor draws it, opposition wins king and pawn endings, and active rooks beat passive rooks. Learn these five positions and you will convert wins that other players throw away, and save draws that look lost."),
        Course("Grandmaster Habits", "Calculation, candidate moves, blunder check", listOf(
            Lesson("Candidate Moves", "Grandmasters list 2-3 candidate moves before calculating. Checks first: find the checking fork among all candidates.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7",
                "Grandmasters do not calculate every move. They first list two or three candidate moves: the checks, captures and threats that look promising. Then they calculate each candidate deeply. This system stops you missing the winning move and stops you wasting time on moves that do nothing.",
                "• Candidates first: checks, captures, threats.\n• Usually two or three candidates are enough.\n• Calculate each candidate to a quiet position, not just one move.\n• Compare candidates and play the best, not the first you saw.",
                "1. List all checks you can give.\n2. List all captures and direct threats.\n3. Pick the two or three most promising candidates.\n4. Calculate each one and choose the strongest.",
                "• Playing the first move that looks good without checking alternatives.\n• Calculating random quiet moves while a check wins material.\n• Stopping calculation after one move in a forcing line.",
                "Candidates here: knight checks. Nc7+ is the winner because it also attacks the rook. Your task move is Nc7+."),
            Lesson("Blunder Check", "Before every move ask: what changed, what is attacked, what checks exist? Your queen is attacked. The blunder check saves it by capturing.", "4k3/8/8/8/8/8/4r3/4QK2 w - - 0 1", "e1e2",
                "Most games below master level are decided by blunders, not brilliance. The blunder check is a ten-second routine before every move: what changed, what is attacked, what checks and captures does my opponent have? Run it every move and you will stop giving away pieces for free.",
                "• Ask three questions: what changed, what is attacked, what checks exist?\n• Check if your piece can be captured after your move.\n• Check if your opponent has a check, capture or threat you missed.\n• If your piece is attacked, capture the attacker or move with a threat.",
                "1. Before moving, scan opponent checks, captures and threats.\n2. See which of your pieces are attacked and undefended.\n3. Choose a move that answers the threat or creates a bigger one.\n4. After choosing, run the check once more before touching the piece.",
                "• Moving fast in a winning position and hanging a piece.\n• Only looking at your own plan, never the opponent reply.\n• Running away from an attacker you could simply capture.",
                "Here your queen is attacked by the rook, but Qxe2 captures the attacker. The blunder check finds it. Your task move is Qxe2."),
            Lesson("Calculation", "Calculate forcing lines to the end: checks, captures, threats. Morphy's queen sacrifice works because every reply is forced. Play it.", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8",
                "Calculation means following forcing lines to the end: checks, captures and threats, for both sides, until the position is quiet. Morphy's queen sacrifice works because every Black reply is forced. You do not need to see everything, only the forcing moves, and you must be honest about the opponent's best defence.",
                "• Forcing moves first: checks, captures, threats.\n• Calculate the opponent's best reply, not the reply you hope for.\n• Stop at a quiet position and evaluate material and king safety.\n• A sacrifice is sound only if every defence fails.",
                "1. Find the forcing candidate: check, capture or threat.\n2. List every legal reply your opponent has.\n3. Follow each reply until the position is quiet.\n4. Play the sacrifice only when all lines win.",
                "• Sacrificing on hope and praying the opponent cooperates.\n• Stopping one move before the refutation.\n• Forgetting a quiet defensive move in the middle of the line.",
                "Morphy calculated Qb8+!! Nxb8 Rd8 mate, and every alternative also loses. Your task move is Qb8+."),
            Lesson("The Squeeze", "Carlsen style: improve your worst piece, restrict counterplay, repeat. Bring the rook to the open file and increase pressure step by step.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1d1",
                "The squeeze is Carlsen's method: improve your worst piece, restrict the opponent's counterplay, and repeat until the position collapses. No risks, no fireworks, just pressure that grows move by move. It works because most opponents eventually make a mistake when they have no good moves.",
                "• Improve the worst-placed piece first.\n• Restrict counterplay before grabbing material.\n• Small advantages grow when the opponent has no active plan.\n• Patience is a weapon: make the opponent solve problems every move.",
                "1. Find your worst piece and give it a better square.\n2. Take away the opponent's best counterplay idea.\n3. Increase pressure on a weak pawn or square.\n4. Convert when the opponent cracks: then calculate tactics.",
                "• Rushing and giving counterplay in a better position.\n• Trading into a drawn endgame when pressure was winning.\n• Playing without a plan and letting the advantage evaporate.",
                "Here Rd1 improves the rook to the open file with zero risk. Pressure first, tactics later. Your task move is Rd1.")
        ), "Grandmasters are not magic. They list candidate moves, calculate forcing lines to the end, run a blunder check before every move, and squeeze small advantages without risk. Copy these four habits in every game and your blunders will fall before your rating rises."),
        Course("Famous Games", "Morphy, Fischer, Carlsen lessons", listOf(
            Lesson("Morphy Opera Game", "Paris 1858. Morphy sacrificed piece after piece for development and open lines. Final blow: Qb8+!! Nxb8, Rd8 mate. Development and open lines beat material.", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8",
                "Paris, 1858. Paul Morphy, playing against two consultants at the opera, gave a masterclass that is still taught today. He developed every piece, opened lines against the uncastled king, sacrificed a bishop, both rooks and finally his queen, and checkmated with his last two pieces. The lesson: development and open lines beat material.",
                "• Develop every piece before attacking.\n• Open lines against a king stuck in the centre.\n• Sacrifices work when your pieces are active and theirs are asleep.\n• The final queen sacrifice forces mate because every reply is forced.",
                "1. Develop knights and bishops with tempo, attacking pawns.\n2. Castle and bring rooks to open files.\n3. Sacrifice to drag the king out and open more lines.\n4. Finish with the queen sacrifice and rook mate.",
                "• Attacking with one piece while the rest are undeveloped.\n• Grabbing pawns while your king stays in the centre.\n• Refusing a winning sacrifice because material feels safer.",
                "Opera Game finish: 16.Qb8+!! Nxb8 17.Rd8#. Earlier: 10.Nxb5 cxb5 11.Bxb5+ and 14.Rd1. Your task move is Qb8+."),
            Lesson("Fischer Attack", "Fischer punished weak squares ruthlessly, especially f7 and dark squares around the king. Find the mate on f7.", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 1", "h5f7",
                "Bobby Fischer punished weak squares with ruthless precision, especially f7 and the dark squares around the king. When the bishop on c4 and queen on h5 both aim at f7, the square defended only by the king, mate follows. Fischer's lesson: find the weakest square, attack it with everything, and calculate the finish exactly.",
                "• f7 and f2 are the weakest squares in the opening.\n• Attack one weak square with two or more pieces.\n• Precision matters: calculate every king escape before sacrificing.\n• Weak dark squares around the king invite bishop and queen mates.",
                "1. Identify the weakest square near the enemy king.\n2. Aim bishop and queen at it together.\n3. Calculate checks and captures on that square to the end.\n4. Deliver mate or win decisive material.",
                "• Attacking a square defended as many times as you attack it.\n• Sacrificing without checking king escape squares.\n• Ignoring your own weak f2 square while attacking.",
                "Here Qxf7 is checkmate: bishop and queen both hit f7, defended only by the king. Your task move is Qxf7#."),
            Lesson("Carlsen Endgame", "Carlsen wins drawn-looking endgames by activity and patience. The Lucena bridge is the technique behind countless rook endgame wins. Build it.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4",
                "Magnus Carlsen wins endgames that look drawn. His secret is technique plus patience: active king, active rook, no weaknesses, and pressure until the opponent errs. The Lucena bridge is the core technique behind countless rook endgame wins, including Carlsen's. Master it and your endgame results will transform.",
                "• Technique first: Lucena, Philidor, opposition, active rook.\n• Keep your king and rook active; passivity loses.\n• Create a passed pawn, then escort it with king and rook.\n• Patience: squeeze, do not rush, let the opponent crack.",
                "1. Reach a rook endgame with a passed pawn.\n2. Build the Lucena bridge when the pawn reaches the seventh.\n3. Block checks with the rook and promote.\n4. Convert queen against rook calmly, avoiding stalemate tricks.",
                "• Trading into a drawn ending when rook activity was winning.\n• Pushing the pawn before the bridge is built.\n• Relaxing in a winning endgame and allowing counterplay.",
                "Here Rc4 builds the bridge, exactly as in the Lucena lesson. Technique wins games. Your task move is Rc4.")
        ), "Study how great players actually won. Morphy used development and open lines, Fischer punished weak squares, and Carlsen converts tiny endgame edges with perfect technique. Each lesson puts you in the famous position: find the move they played, then read why it worked."),
        Course("Famous Players Tactics", "Morphy, Fischer, Kasparov, Carlsen, Tal, Capablanca patterns", listOf(
            Lesson("Morphy Attack", "Morphy pattern: develop fast, open lines, sacrifice to keep the king in the centre. Opera Game finish: queen sacrifice forces mate next move. Play Qb8+.", "4kb1r/p2n1ppp/4q3/4p1B1/4P3/1Q6/PPP2PPP/2KR4 w - - 0 1", "b3b8",
                "Morphy's pattern is development, open lines, and sacrifice. He never attacked with one piece: every sacrifice brought another attacker into the game while the enemy king stayed in the centre. Copy the order: develop, castle, open lines, then sacrifice. Attacking before development is just giving away pieces.",
                "• Development lead plus open lines equals attack.\n• Each sacrifice should bring a new attacker or open a new line.\n• A king in the centre is a target; keep it there.\n• Calculate forced replies: checks first, always.",
                "1. Develop all pieces and castle.\n2. Open a file or diagonal toward the enemy king.\n3. Sacrifice to remove defenders and drag the king out.\n4. Finish with checks until mate or decisive material.",
                "• Sacrificing before your pieces are developed.\n• Letting the enemy king castle to safety while you grab pawns.\n• Attacking on one wing while your own king is exposed.",
                "Opera Game finish again: Qb8+!! Nxb8 Rd8#. Every Morphy piece joined the attack. Your task move is Qb8+."),
            Lesson("Fischer Endgame", "Fischer pattern: precise rook endgame technique, active king, no wasted moves. Build the Lucena bridge and promote.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4",
                "Fischer's endgame pattern is precision. Active king, rook behind the passed pawn, no wasted moves, and exact calculation of pawn races. He treated endgames as a science: every tempo counted. The Lucena bridge is the first technique to master, because rook endgames are the most common endgames in chess.",
                "• Rook behind the passed pawn, yours or the opponent's.\n• King activity decides pawn endings: centralize immediately.\n• Count tempos in pawn races exactly, never guess.\n• Lucena wins, Philidor draws: know both by heart.",
                "1. Activate king and rook before pushing pawns.\n2. Build the bridge in Lucena positions.\n3. Cut off the enemy king with rook checks.\n4. Promote and convert with clean technique.",
                "• Passive rook defence in front of the pawn.\n• Wasting tempos with pointless checks.\n• Trading rooks into a lost pawn ending.",
                "Here Rc4 builds the Lucena bridge with Fischer-like precision. Your task move is Rc4."),
            Lesson("Kasparov Dynamic", "Kasparov pattern: dynamic initiative over material, central break at the right moment. In the Italian, strike with d4 and open the centre while Black is undeveloped.", "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "d2d4",
                "Kasparov's pattern is dynamic initiative: he valued activity, central breaks and piece play over material. In this Italian position, the central break d4 opens lines while Black is still undeveloped. The lesson: when your pieces are ready and the opponent's are not, strike in the centre immediately, before the moment passes.",
                "• Initiative and activity can be worth a pawn or more.\n• Central breaks open lines for your developed pieces.\n• Strike before the opponent finishes development.\n• Dynamic play needs calculation: verify the tactics first.",
                "1. Develop pieces and castle.\n2. Prepare the central break d4 with c3 and piece support.\n3. Play d4 when Black cannot respond comfortably.\n4. Use the open lines: rooks to files, bishops to diagonals, attack.",
                "• Breaking in the centre with undeveloped pieces.\n• Playing slowly and letting the initiative die.\n• Sacrificing for activity you cannot maintain.",
                "Here d4 strikes the centre while Black is undeveloped. Kasparov would not wait. Your task move is d4."),
            Lesson("Carlsen Squeeze", "Carlsen pattern: improve the worst piece, restrict counterplay, squeeze slowly. Rook to the open d-file increases pressure with no risk.", "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1d1",
                "Carlsen's squeeze pattern: improve the worst piece, restrict counterplay, take no risks, and let the pressure build. Opponents do not lose to one brilliant move; they lose because every move is a problem and eventually they crack. This is the most practical winning method at every level.",
                "• Worst piece first: give it a job.\n• Restrict the opponent's active ideas.\n• No risk, no counterplay, just growing pressure.\n• When the opponent cracks, switch to exact calculation.",
                "1. Identify your worst piece and improve it.\n2. Take open files and weak squares step by step.\n3. Prevent pawn breaks that would free the opponent.\n4. Convert the mistake when it comes.",
                "• Forcing matters and giving counterplay in a better position.\n• Trading active pieces and releasing the pressure.\n• Playing impatiently and blundering the advantage.",
                "Here Rd1 improves the rook to the open d-file. Squeeze, do not rush. Your task move is Rd1."),
            Lesson("Tal Sacrifice", "Tal pattern: sacrifice on f7 to drag the king out and attack with every piece. Calculation first: check every king move before sacrificing. Play Bxf7+.", "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 0 1", "c4f7",
                "Mikhail Tal, the Magician from Riga, sacrificed pieces to drag kings into the open and attack with everything. His secret was calculation: before Bxf7+, he checked every king move and every capture. Sacrifices are not magic; they are forcing lines you have calculated to the end.",
                "• Sacrifice on f7 drags the king out or wins material.\n• Calculate every king move before sacrificing.\n• Attack with all pieces after the sacrifice, not one.\n• If the attack fails, you are just down material: be sure.",
                "1. Check the f7 sacrifice: what if king takes, what if knight takes?\n2. Follow each line until the position is quiet.\n3. Play Bxf7+ only when every line favours you.\n4. Bring queen, knights and rooks into the attack immediately.",
                "• Sacrificing on hope without calculating king escapes.\n• Attacking with one piece after the sacrifice.\n• Forgetting the opponent can give material back to stop the attack.",
                "Here Bxf7+ is the Tal sacrifice: king takes and faces Ng5+ and Qh5 ideas, or loses material. Your task move is Bxf7+."),
            Lesson("Capablanca Simplicity", "Capablanca pattern: simple clear moves, trade into a winning endgame, king activity decides. Take the opposition and gain ground.", "8/8/8/4k3/8/8/4K3/8 w - - 0 1", "e2e3",
                "Jose Raul Capablanca, the chess machine, won with simplicity: clear moves, good endgames, active kings. He avoided complications when a simple path won. In king and pawn endings, opposition is his weapon: step forward, force the enemy king back, and escort the pawn home.",
                "• Simple clear moves beat fancy complications.\n• Trade into endgames where your technique wins.\n• King activity and opposition decide pawn endings.\n• Avoid weaknesses; a clean position is a strong position.",
                "1. Simplify when you are better: trade pieces, keep pawns healthy.\n2. Centralize the king in the endgame.\n3. Take the opposition to gain ground.\n4. Escort the passed pawn with the king in front.",
                "• Complicating a winning position and giving counterplay.\n• Creating pawn weaknesses without a reason.\n• Passive king in the endgame.",
                "Here Ke3 takes the opposition ground, Capablanca style: simple and winning. Your task move is Ke3.")
        ), "Six champions, six weapons. Morphy attacks with development, Fischer wins with endgame precision, Kasparov breaks the centre dynamically, Carlsen squeezes, Tal sacrifices with calculation, and Capablanca wins with simplicity. Learn one pattern from each and add it to your own games."),
        Course("GM Student Path", "Daily pro routine, mistake puzzles, 90-day plan, milestones", listOf(
            Lesson("Daily Pro Routine", "60-90 min daily: 20 min tactics puzzles, 1 game vs AI with full review, 15 min endgame, 10 min opening lines, note every mistake type. Consistency beats weekend marathons. Start with the blunder check: save your queen.", "4k3/8/8/8/8/8/4r3/4QK2 w - - 0 1", "e1e2",
                "Professionals train daily in short focused sessions, not weekend marathons. Sixty to ninety minutes: tactics puzzles, one game with full review, endgame technique, opening lines, and a note of every mistake type. The review is the most important part: your recorded mistakes become your personal puzzle set in this app.",
                "• 20 minutes tactics: forks, pins, mates, calculation.\n• 1 game vs AI, then full review of every mistake.\n• 15 minutes endgame: Lucena, Philidor, opposition, queen mate.\n• 10 minutes openings: your lines as White and Black.",
                "1. Solve puzzles and name the pattern out loud.\n2. Play one serious game, no rushing.\n3. Review it in the app and read every mistake explanation.\n4. Train the weakest type first tomorrow.",
                "• Playing blitz for hours with no review and repeating blunders.\n• Only solving puzzles and never playing full games.\n• Skipping endgames because they feel boring.",
                "Start the routine with the blunder check: save your queen by capturing the attacker. Your task move is Qxe2."),
            Lesson("Mistake Puzzle Plan", "Your recorded mistakes become puzzles first. Train weakest type most: if forks beat you, solve fork puzzles until the pattern is instant. Find the fork.", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", "d5c7",
                "Your mistakes are your best teacher. This app records every mistake from your reviewed games and turns them into puzzles, weakest type first. Train in this ratio: most time on your weakest pattern, then spaced review of old mistakes, then new patterns. When a pattern becomes instant, it stops beating you in games.",
                "• Mistake puzzles come before built-in puzzles.\n• Weakest type gets the most training time.\n• Repeat solved mistake puzzles after a few days: spaced review.\n• Track which type falls: that is your real progress chart.",
                "1. Review every game so mistakes are recorded.\n2. Open Puzzles: your own mistakes appear first.\n3. Solve slowly and explain the pattern before moving.\n4. Repeat until the pattern is instant.",
                "• Solving random puzzles while your own blunders repeat.\n• Guessing moves in puzzles without calculating.\n• Never reviewing losses because they hurt.",
                "Forks are a classic weakness. Find the royal fork here. Your task move is Nc7+."),
            Lesson("90-Day Plan Weeks 1-4", "Weeks 1-4: blunder check every move, back-rank and fork/pin patterns, one opening as White and Black. Finish the back-rank mate pattern.", "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1", "a1a8",
                "Weeks 1 to 4 build the foundation: blunder check on every move, back-rank mate, forks and pins, and one opening as White and one as Black. Exit test: you stop hanging pieces, you spot back-rank and fork patterns instantly, and you can play your opening's first ten moves with a plan.",
                "• Blunder check every move, no exceptions.\n• Patterns: back-rank mate, fork, pin, skewer.\n• One White opening, one Black defence, learned by plan not memorization.\n• Review every game in the app.",
                "1. Daily routine: puzzles, one game, review, endgame basics.\n2. Learn the Italian or London as White.\n3. Learn one defence against e4 and one against d4.\n4. Finish the Tactics Mastery course.",
                "• Learning five openings badly instead of one well.\n• Skipping the blunder check when winning.\n• Playing only blitz and learning nothing.",
                "Back-rank mate is week one material. Finish it. Your task move is Ra8#."),
            Lesson("90-Day Plan Weeks 5-8", "Weeks 5-8: calculation depth, candidate moves, rook endgames Lucena and Philidor, review every loss. Build the Lucena bridge.", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", "c1c4",
                "Weeks 5 to 8 build calculation and technique: candidate moves, deeper calculation, rook endgames Lucena and Philidor, and reviewing every loss. Exit test: you calculate forcing lines three moves deep, you win Lucena and draw Philidor without thinking, and your blunder count per game falls.",
                "• Candidate moves: checks, captures, threats, then calculate.\n• Rook endgames: Lucena bridge and Philidor wall by heart.\n• Review every loss and train the mistake type.\n• Play longer games against Club and Expert AI.",
                "1. Daily calculation puzzles, solving slowly and completely.\n2. Drill Lucena and Philidor until automatic.\n3. Analyse losses: name the mistake type each time.\n4. Raise AI level when you win two games in a row.",
                "• Calculating only your own moves, ignoring best defence.\n• Avoiding endgame study and throwing away won games.\n• Repeating the same mistake type without training it.",
                "Lucena bridge, the weeks 5-8 technique. Build it. Your task move is Rc4."),
            Lesson("90-Day Plan Weeks 9-12", "Weeks 9-12: famous player patterns, squeeze technique, tournament-style long games vs Expert AI, mistake count must fall. Promote and finish cleanly.", "8/P7/8/8/8/8/k6K/8 w - - 0 1", "a7a8q",
                "Weeks 9 to 12 build the player: famous player patterns, squeeze technique, tournament-style long games against Expert AI, and a falling mistake count. Exit test: you hold your own against Expert, your review accuracy rises, and your weakest mistake type is no longer your most common one.",
                "• Famous patterns: Morphy, Tal, Kasparov, Carlsen, Capablanca, Fischer.\n• Squeeze technique: pressure without risk.\n• Long games with full review, tournament discipline.\n• Mistake count must fall week by week.",
                "1. Finish Famous Players Tactics course.\n2. Play Expert AI with serious time per move.\n3. Review and compare accuracy with week one.\n4. Set the next 90-day target from your weakest type.",
                "• Chasing rating instead of fixing weaknesses.\n• Stopping daily training after the plan ends.\n• Ignoring the review data the app gives you.",
                "Clean conversion finishes games: promote and win. Your task move is a8=Q."),
            Lesson("Rating Milestones", "Honest ladder: 800 stop hanging pieces, 1200 tactics patterns, 1600 calculation and endgames, 2000 deep preparation, 2200+ master level. GM title needs 2500 FIDE plus norms and takes years. No shortcut, daily work wins. Mate with the queen.", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7",
                "The honest ladder: 800 means stop hanging pieces, 1200 means tactics patterns, 1600 means calculation and endgames, 2000 means deep preparation, 2200 and above is master level. The Grandmaster title needs 2500 FIDE rating plus norms and takes years of daily work. No app can guarantee it, but daily training with review is exactly how real players climb.",
                "• 800: blunder check, basic mates, develop and castle.\n• 1200: forks, pins, back-rank, one opening each colour.\n• 1600: calculation, rook endgames, strategy basics.\n• 2000+: preparation, deep calculation, tournament experience.",
                "1. Train daily with the routine in this course.\n2. Review every game and train your weakest type.\n3. Play stronger opponents and longer time controls.\n4. Measure progress by mistake count and accuracy, not only rating.",
                "• Expecting GM level in months: it takes years.\n• Only playing, never studying or reviewing.\n• Giving up after losses instead of mining them for lessons.",
                "Queen mate technique is an 800-level must. Finish it cleanly. Your task move is Qg7#.")
        ), "A practical training system: a daily routine, puzzles built from your own mistakes, a 90-day plan in three blocks, and an honest rating ladder. Grandmaster level takes years of daily work, but this path tells you exactly what to train each week so no practice time is wasted.")
    )
}

// ---------- Techniques / Knowledge (grandmaster course chapters, in-app readable pages) ----------

data class KnowledgeChapter(
    val icon: String,
    val title: String,
    val subtitle: String,
    val body: String,
    val courseIndex: Int
)

object Knowledge {
    val chapters = listOf(
        KnowledgeChapter("♚", "Grandmaster Mindset", "How strong players think before every move", """
THE 4 QUESTIONS
Before every move, a grandmaster asks:
1. What did my opponent's last move change?
2. What checks, captures and threats exist for both sides?
3. What are my 2-3 candidate moves?
4. After my move, what is my opponent's best reply?

BLUNDER CHECK (10 seconds, every move)
• What is attacked? What is undefended?
• Can my opponent give check, capture something, or create a threat?
• Is the piece I am moving going to a safe square?

CANDIDATE MOVES
Do not calculate everything. List checks first, then captures, then threats.
Pick the 2-3 most promising and calculate each to a quiet position.
Play the best candidate, not the first move you saw.

HONEST TRUTH
Grandmaster level (2500 FIDE + norms) takes years of daily work.
No app guarantees it. But this thinking system is exactly how strong
players avoid blunders and find winning moves at every level.
""".trim(), 4),
        KnowledgeChapter("♞", "Openings Made Simple", "Italian, Sicilian, London, Queen's Gambit, King's Indian", """
THE 4 OPENING RULES
1. Control the centre with pawns (e4/d4).
2. Develop knights and bishops before the queen.
3. Castle early. King safety first.
4. Connect the rooks. Then start your plan.

FAMOUS OPENINGS IN THIS APP
• Italian Game (1.e4 e5 2.Nf3 Nc6 3.Bc4): bishop aims at f7, the weakest square. Plan c3 + d4.
• Sicilian Defense (1.e4 c5): Black fights for d4 without mirroring. Sharp, unbalanced games.
• London System (1.d4, Bf4 before e3): same solid structure every game. Perfect for students.
• Queen's Gambit (1.d4 d5 2.c4): offer a wing pawn to win the centre. Not a real sacrifice.
• King's Indian: Black lets White build a centre, then attacks it with e5/c5 and f5.

COMMON OPENING MISTAKES
• Moving the same piece again and again while others sleep.
• Bringing the queen out early and getting chased.
• Pushing rook pawns (a4/h4) with no reason.
• Forgetting to castle because "the centre looks safe".
""".trim(), 0),
        KnowledgeChapter("♝", "Tactics: The 5 Patterns", "Fork, pin, skewer, discovered attack, smothered mate", """
TACTICS WIN MATERIAL. LOOK IN THIS ORDER: CHECKS, CAPTURES, THREATS.

1. FORK - one piece attacks two targets. Knights fork best because they jump.
   Royal fork = check the king + attack queen/rook together. King must move, piece falls.
2. PIN - a piece cannot move because something bigger is behind it.
   Absolute pin: king behind, piece cannot move at all. Attack it again and win it.
3. SKEWER - reverse pin. Valuable piece in front must move, piece behind is captured.
   Back-rank checks are skewers when the king has no flight square.
4. DISCOVERED ATTACK - move one piece, unleash the piece behind it.
   Two threats at once. Discovered check is the most forcing move in chess.
5. SMOTHERED MATE - knight mates a king surrounded by its own pieces.
   Classic: Qg8+ Rxg8, Nf7#. Looks impossible until you see it once.

DEFENCE
Before your move, check if YOUR king and queen stand on fork squares,
if your queen stands in front of your king (pin), and if your back rank is weak.
Give your king luft (h6/g6) to escape back-rank mates.
""".trim(), 1),
        KnowledgeChapter("♜", "Strategy: Quiet Positions", "Prophylaxis, pawn breaks, weak squares, piece activity", """
When there is no tactic, strategy decides. Four tools:

1. PROPHYLAXIS - ask what your opponent wants, stop it first.
   A move that stops their plan AND improves your position is gold.
2. PAWN BREAK - challenge the enemy pawn chain to open lines.
   Prepare with pieces first, then push. Use the open line immediately.
3. WEAK SQUARE / OUTPOST - a square no enemy pawn can attack.
   Plant a knight there. It cannot be chased by pawns and dominates.
4. PIECE ACTIVITY - rooks on open files, bishops on open diagonals,
   knights on outposts. Improve your WORST piece before attacking.

THE SQUEEZE (Carlsen method)
Improve worst piece. Restrict counterplay. Repeat. No risk.
Opponents crack because every move is a problem.
""".trim(), 2),
        KnowledgeChapter("♟", "Endgames You Must Know", "Lucena, Philidor, opposition, queen mate, active rook", """
ENDGAMES REWARD TECHNIQUE, NOT HOPE.

LUCENA (win rook + pawn vs rook)
Pawn on 7th, king in front, rook builds a BRIDGE on the 4th rank.
King steps out, rook blocks the checks, pawn promotes.

PHILIDOR (draw rook vs rook + pawn)
Defending rook stays on the 6TH RANK as a wall. Wait.
When the pawn reaches the 6th, drop behind and check forever.

OPPOSITION (king + pawn endings)
Kings face each other, one square between: side NOT to move wins ground.
King first, pawn second. Never rush the pawn alone.

QUEEN MATE
Queen cuts off escape squares like a fence. Bring your king close.
Push enemy king to the edge, mate protected. Beware stalemate.

ACTIVE ROOK
Rooks behind passed pawns. Check the king to gain time.
Active rook beats passive rook, even a pawn down sometimes.
""".trim(), 3),
        KnowledgeChapter("♛", "Famous Players, Famous Weapons", "Morphy, Fischer, Kasparov, Carlsen, Tal, Capablanca", """
• MORPHY - development + open lines + sacrifice. Opera Game: Qb8+!! Nxb8 Rd8#.
  Attack only after every piece is developed.
• FISCHER - precision. Weak squares punished, endgames exact, no wasted moves.
• KASPAROV - dynamic initiative. Central break the moment pieces are ready.
  Activity can be worth a pawn.
• CARLSEN - the squeeze. Improve, restrict, repeat, convert the mistake.
• TAL - calculated sacrifices. Bxf7+ only after checking EVERY king move.
  Sacrifice is calculation, not magic.
• CAPABLANCA - simplicity. Clear moves, trade into winning endgames,
  active king, no weaknesses.

STUDY METHOD
Play the famous position in the lesson. Find their move yourself.
Then read why it worked. One pattern from each champion.
""".trim(), 6),
        KnowledgeChapter("♔", "Daily Training System", "60-90 minute routine and the 90-day plan", """
DAILY ROUTINE (60-90 MINUTES)
• 20 min tactics puzzles. Name the pattern out loud.
• 1 serious game vs AI. Then FULL review in this app.
• 15 min endgame technique: Lucena, Philidor, opposition.
• 10 min your opening lines as White and Black.
• Note every mistake type. Train the weakest type tomorrow.

90-DAY PLAN
Weeks 1-4: blunder check every move, back-rank/fork/pin patterns,
one opening as White, one defence as Black.
Weeks 5-8: candidate moves, deeper calculation, rook endgames,
review every loss.
Weeks 9-12: famous player patterns, squeeze technique,
long games vs Expert AI, mistake count must fall.

HONEST MILESTONES
800 stop hanging pieces. 1200 tactics patterns. 1600 calculation + endgames.
2000 deep preparation. 2200+ master level. GM = 2500 + norms, years of work.
Measure progress by accuracy and mistake count, not only rating.
""".trim(), 7),
        KnowledgeChapter("♙", "Learn From Your Mistakes", "Common mistakes, batch analysis, improvement plan", """
YOUR MISTAKES ARE YOUR BEST TEACHER.

COMMON MISTAKE TYPES THIS APP TRACKS
• Hanging piece - material left undefended. Fix: blunder check.
• Missed tactic - fork/pin/skewer was available. Fix: checks-captures-threats scan.
• Opening principle - slow development, king in centre. Fix: develop, castle, connect.
• Endgame technique - passive king/rook. Fix: Lucena, Philidor, opposition drills.
• Positional / calculation - wrong plan or shallow calculation. Fix: candidate moves.

HOW TO USE CHESS.COM BATCH ANALYSIS
1. Enter username once. App analyses ALL your latest games automatically.
2. Read common mistakes: the type that repeats most is your real weakness.
3. Check weakest phase: opening, middlegame or endgame.
4. Follow the improvement plan: linked lessons + your mistake puzzles.
5. Re-analyse after 2 weeks. The common mistake must fall.

RULE: train the weakest type most, not random puzzles.
""".trim(), 7)
    )
}
