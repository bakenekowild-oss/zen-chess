package com.zen.chess

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Zen Chess engine.
 * Board index = rank * 8 + file, rank 0 = rank 1, file 0 = a-file.
 * Pieces: 1 pawn, 2 knight, 3 bishop, 4 rook, 5 queen, 6 king.
 * Positive = White, negative = Black, 0 = empty.
 * Move flags: 1 double pawn push, 2 en passant, 4 castle king-side, 8 castle queen-side.
 * Logic validated with a Python mirror: perft startpos 20/400/8902, Kiwipete 48/2039.
 */
data class Move(val from: Int, val to: Int, val promo: Int = 0, val flags: Int = 0) {
    fun uci(): String {
        val p = when (promo) { 5 -> "q"; 4 -> "r"; 3 -> "b"; 2 -> "n"; else -> "" }
        return ChessEngine.squareName(from) + ChessEngine.squareName(to) + p
    }
}

class ChessState(
    val board: IntArray = IntArray(64),
    var whiteToMove: Boolean = true,
    var castling: Int = 15,
    var epSquare: Int = -1,
    var halfmove: Int = 0,
    var fullmove: Int = 1
) {
    fun copy(): ChessState = ChessState(board.copyOf(), whiteToMove, castling, epSquare, halfmove, fullmove)
}

object ChessEngine {
    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6
    private const val MATE = 100000
    private val VALUES = intArrayOf(0, 100, 320, 330, 500, 900, 0)

    // Piece-square tables from White perspective, index rank*8+file (rank0 = rank1).
    private val PST_PAWN = intArrayOf(
        0,0,0,0,0,0,0,0,
        5,10,10,-20,-20,10,10,5,
        5,-5,-10,0,0,-10,-5,5,
        0,0,0,20,20,0,0,0,
        5,5,10,25,25,10,5,5,
        10,10,20,30,30,20,10,10,
        50,50,50,50,50,50,50,50,
        0,0,0,0,0,0,0,0
    )
    private val PST_KNIGHT = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,0,5,5,0,-20,-40,
        -30,5,10,15,15,10,5,-30,
        -30,0,15,20,20,15,0,-30,
        -30,5,15,20,20,15,5,-30,
        -30,0,10,15,15,10,0,-30,
        -40,-20,0,0,0,0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )
    private val PST_BISHOP = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,5,0,0,0,0,5,-10,
        -10,10,10,10,10,10,10,-10,
        -10,0,10,10,10,10,0,-10,
        -10,5,5,10,10,5,5,-10,
        -10,0,5,10,10,5,0,-10,
        -10,0,0,0,0,0,0,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )
    private val PST_ROOK = intArrayOf(
        0,0,5,10,10,5,0,0,
        -5,0,0,0,0,0,0,-5,
        -5,0,0,0,0,0,0,-5,
        -5,0,0,0,0,0,0,-5,
        -5,0,0,0,0,0,0,-5,
        -5,0,0,0,0,0,0,-5,
        5,10,10,10,10,10,10,5,
        0,0,5,10,10,5,0,0
    )
    private val PST_QUEEN = intArrayOf(
        -20,-10,-10,-5,-5,-10,-10,-20,
        -10,0,5,0,0,5,0,-10,
        -10,5,5,5,5,5,5,-10,
        -5,0,5,5,5,5,0,-5,
        0,0,5,5,5,5,0,-5,
        -10,0,5,5,5,5,0,-10,
        -10,0,0,0,0,0,0,-10,
        -20,-10,-10,-5,-5,-10,-10,-20
    )
    private val PST_KING = intArrayOf(
        20,30,10,0,0,10,30,20,
        20,20,0,0,0,0,20,20,
        -10,-20,-20,-20,-20,-20,-20,-10,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30
    )

    fun squareName(i: Int): String = "abcdefgh"[i % 8].toString() + (i / 8 + 1).toString()
    fun parseSquare(t: String): Int = (t[1] - '1') * 8 + "abcdefgh".indexOf(t[0])

    fun startPosition(): ChessState {
        val s = ChessState()
        val back = intArrayOf(ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK)
        for (f in 0..7) {
            s.board[f] = back[f]
            s.board[8 + f] = PAWN
            s.board[48 + f] = -PAWN
            s.board[56 + f] = -back[f]
        }
        return s
    }

    fun fromFen(fen: String): ChessState {
        val parts = fen.trim().split(Regex("\\s+"))
        val rows = parts[0].split("/")
        val s = ChessState()
        val map = mapOf('p' to PAWN, 'n' to KNIGHT, 'b' to BISHOP, 'r' to ROOK, 'q' to QUEEN, 'k' to KING)
        for (ri in rows.indices) {
            val rank = 7 - ri
            var f = 0
            for (ch in rows[ri]) {
                if (ch.isDigit()) {
                    f += ch - '0'
                } else {
                    val v = map[ch.lowercaseChar()] ?: 0
                    s.board[rank * 8 + f] = if (ch.isUpperCase()) v else -v
                    f++
                }
            }
        }
        s.whiteToMove = parts.getOrNull(1) != "b"
        val c = parts.getOrNull(2) ?: "-"
        s.castling = (if ('K' in c) 1 else 0) or (if ('Q' in c) 2 else 0) or
            (if ('k' in c) 4 else 0) or (if ('q' in c) 8 else 0)
        val ep = parts.getOrNull(3) ?: "-"
        s.epSquare = if (ep == "-" || ep.length < 2) -1 else parseSquare(ep)
        s.halfmove = parts.getOrNull(4)?.toIntOrNull() ?: 0
        s.fullmove = parts.getOrNull(5)?.toIntOrNull() ?: 1
        return s
    }

    fun toFen(s: ChessState): String {
        val sb = StringBuilder()
        val letters = charArrayOf(' ', 'p', 'n', 'b', 'r', 'q', 'k')
        for (rank in 7 downTo 0) {
            var empty = 0
            for (f in 0..7) {
                val p = s.board[rank * 8 + f]
                if (p == 0) {
                    empty++
                } else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    val ch = letters[abs(p)]
                    sb.append(if (p > 0) ch.uppercaseChar() else ch)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 0) sb.append('/')
        }
        sb.append(if (s.whiteToMove) " w " else " b ")
        var c = ""
        if (s.castling and 1 != 0) c += "K"
        if (s.castling and 2 != 0) c += "Q"
        if (s.castling and 4 != 0) c += "k"
        if (s.castling and 8 != 0) c += "q"
        sb.append(if (c.isEmpty()) "-" else c)
        sb.append(' ').append(if (s.epSquare >= 0) squareName(s.epSquare) else "-")
        sb.append(' ').append(s.halfmove).append(' ').append(s.fullmove)
        return sb.toString()
    }

    fun isAttacked(s: ChessState, sq: Int, byWhite: Boolean): Boolean {
        val b = s.board
        val r = sq / 8
        val f = sq % 8
        val pr = if (byWhite) r - 1 else r + 1
        if (pr in 0..7) {
            for (df in intArrayOf(-1, 1)) {
                val pf = f + df
                if (pf in 0..7 && b[pr * 8 + pf] == if (byWhite) PAWN else -PAWN) return true
            }
        }
        val knightOff = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(-1, 2), intArrayOf(-2, 1),
            intArrayOf(1, -2), intArrayOf(2, -1), intArrayOf(-1, -2), intArrayOf(-2, -1)
        )
        for (o in knightOff) {
            val nr = r + o[0]; val nf = f + o[1]
            if (nr in 0..7 && nf in 0..7 && b[nr * 8 + nf] == if (byWhite) KNIGHT else -KNIGHT) return true
        }
        for (dr in -1..1) for (df in -1..1) {
            if (dr == 0 && df == 0) continue
            val nr = r + dr; val nf = f + df
            if (nr in 0..7 && nf in 0..7 && b[nr * 8 + nf] == if (byWhite) KING else -KING) return true
        }
        val straight = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))
        val diagonal = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1))
        for (o in straight) if (rayAttacked(b, r, f, o[0], o[1], byWhite, ROOK)) return true
        for (o in diagonal) if (rayAttacked(b, r, f, o[0], o[1], byWhite, BISHOP)) return true
        return false
    }

    private fun rayAttacked(b: IntArray, r: Int, f: Int, dr: Int, df: Int, byWhite: Boolean, slider: Int): Boolean {
        var nr = r + dr
        var nf = f + df
        while (nr in 0..7 && nf in 0..7) {
            val p = b[nr * 8 + nf]
            if (p != 0) {
                return (p > 0) == byWhite && (abs(p) == slider || abs(p) == QUEEN)
            }
            nr += dr; nf += df
        }
        return false
    }

    fun kingSquare(s: ChessState, white: Boolean): Int {
        val k = if (white) KING else -KING
        for (i in 0..63) if (s.board[i] == k) return i
        return -1
    }

    fun inCheck(s: ChessState, white: Boolean): Boolean {
        val k = kingSquare(s, white)
        return k >= 0 && isAttacked(s, k, !white)
    }

    private fun pseudoMoves(s: ChessState): MutableList<Move> {
        val b = s.board
        val white = s.whiteToMove
        val moves = mutableListOf<Move>()
        for (i in 0..63) {
            val p = b[i]
            if (p == 0 || (p > 0) != white) continue
            val t = abs(p)
            val r = i / 8
            val f = i % 8
            when (t) {
                PAWN -> {
                    val d = if (white) 1 else -1
                    val startRank = if (white) 1 else 6
                    val promoRank = if (white) 7 else 0
                    if (r + d in 0..7) {
                        val one = (r + d) * 8 + f
                        if (b[one] == 0) {
                            if (r + d == promoRank) {
                                for (pr in intArrayOf(QUEEN, ROOK, BISHOP, KNIGHT)) moves.add(Move(i, one, pr))
                            } else {
                                moves.add(Move(i, one))
                                val two = (r + 2 * d) * 8 + f
                                if (r == startRank && b[two] == 0) moves.add(Move(i, two, 0, 1))
                            }
                        }
                        for (df in intArrayOf(-1, 1)) {
                            val nf = f + df
                            val nr = r + d
                            if (nf !in 0..7) continue
                            val to = nr * 8 + nf
                            val q = b[to]
                            if (q != 0 && (q > 0) != white) {
                                if (nr == promoRank) {
                                    for (pr in intArrayOf(QUEEN, ROOK, BISHOP, KNIGHT)) moves.add(Move(i, to, pr))
                                } else moves.add(Move(i, to))
                            } else if (to == s.epSquare) {
                                moves.add(Move(i, to, 0, 2))
                            }
                        }
                    }
                }
                KNIGHT, KING -> {
                    val offs = if (t == KNIGHT) arrayOf(
                        intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(-1, 2), intArrayOf(-2, 1),
                        intArrayOf(1, -2), intArrayOf(2, -1), intArrayOf(-1, -2), intArrayOf(-2, -1)
                    ) else {
                        val list = mutableListOf<IntArray>()
                        for (dr in -1..1) for (df in -1..1) if (dr != 0 || df != 0) list.add(intArrayOf(dr, df))
                        list.toTypedArray()
                    }
                    for (o in offs) {
                        val nr = r + o[0]; val nf = f + o[1]
                        if (nr in 0..7 && nf in 0..7) {
                            val q = b[nr * 8 + nf]
                            if (q == 0 || (q > 0) != white) moves.add(Move(i, nr * 8 + nf))
                        }
                    }
                    if (t == KING) {
                        val home = if (white) 0 else 56
                        if (i == home + 4 && !inCheck(s, white)) {
                            val kb = if (white) 1 else 4
                            val qb = if (white) 2 else 8
                            val rook = if (white) ROOK else -ROOK
                            if (s.castling and kb != 0 && b[home + 7] == rook &&
                                b[home + 5] == 0 && b[home + 6] == 0 &&
                                !isAttacked(s, home + 5, !white) && !isAttacked(s, home + 6, !white)
                            ) moves.add(Move(i, home + 6, 0, 4))
                            if (s.castling and qb != 0 && b[home] == rook &&
                                b[home + 1] == 0 && b[home + 2] == 0 && b[home + 3] == 0 &&
                                !isAttacked(s, home + 3, !white) && !isAttacked(s, home + 2, !white)
                            ) moves.add(Move(i, home + 2, 0, 8))
                        }
                    }
                }
                else -> {
                    val dirs = mutableListOf<IntArray>()
                    if (t == BISHOP || t == QUEEN) {
                        dirs.add(intArrayOf(1, 1)); dirs.add(intArrayOf(1, -1))
                        dirs.add(intArrayOf(-1, 1)); dirs.add(intArrayOf(-1, -1))
                    }
                    if (t == ROOK || t == QUEEN) {
                        dirs.add(intArrayOf(1, 0)); dirs.add(intArrayOf(-1, 0))
                        dirs.add(intArrayOf(0, 1)); dirs.add(intArrayOf(0, -1))
                    }
                    for (o in dirs) {
                        var nr = r + o[0]
                        var nf = f + o[1]
                        while (nr in 0..7 && nf in 0..7) {
                            val q = b[nr * 8 + nf]
                            if (q == 0) {
                                moves.add(Move(i, nr * 8 + nf))
                            } else {
                                if ((q > 0) != white) moves.add(Move(i, nr * 8 + nf))
                                break
                            }
                            nr += o[0]; nf += o[1]
                        }
                    }
                }
            }
        }
        return moves
    }

    fun makeMove(s: ChessState, m: Move): ChessState {
        val n = s.copy()
        val b = n.board
        val p = b[m.from]
        val captured = b[m.to]
        n.epSquare = -1
        if (m.flags and 2 != 0) {
            val cap = if (p > 0) m.to - 8 else m.to + 8
            b[cap] = 0
        }
        b[m.to] = if (m.promo != 0) (if (p > 0) m.promo else -m.promo) else p
        b[m.from] = 0
        if (m.flags and 4 != 0) {
            val home = if (p > 0) 0 else 56
            b[home + 5] = b[home + 7]; b[home + 7] = 0
        }
        if (m.flags and 8 != 0) {
            val home = if (p > 0) 0 else 56
            b[home + 3] = b[home]; b[home] = 0
        }
        if (m.flags and 1 != 0) n.epSquare = (m.from + m.to) / 2
        if (abs(p) == KING) {
            n.castling = n.castling and if (p > 0) 12 else 3
        }
        val rookBits = arrayOf(intArrayOf(7, 1), intArrayOf(0, 2), intArrayOf(63, 4), intArrayOf(56, 8))
        for (rb in rookBits) {
            if (m.from == rb[0] || m.to == rb[0]) n.castling = n.castling and rb[1].inv()
        }
        n.halfmove = if (abs(p) == PAWN || captured != 0 || m.flags and 2 != 0) 0 else s.halfmove + 1
        if (!s.whiteToMove) n.fullmove = s.fullmove + 1
        n.whiteToMove = !s.whiteToMove
        return n
    }

    fun legalMoves(s: ChessState): List<Move> =
        pseudoMoves(s).filter { !inCheck(makeMove(s, it), s.whiteToMove) }

    fun legalMovesFrom(s: ChessState, from: Int): List<Move> = legalMoves(s).filter { it.from == from }

    fun isCheckmate(s: ChessState): Boolean = legalMoves(s).isEmpty() && inCheck(s, s.whiteToMove)
    fun isStalemate(s: ChessState): Boolean = legalMoves(s).isEmpty() && !inCheck(s, s.whiteToMove)

    fun insufficientMaterial(s: ChessState): Boolean {
        var minors = 0
        for (p in s.board) {
            when (abs(p)) {
                PAWN, ROOK, QUEEN -> return false
                KNIGHT, BISHOP -> minors++
            }
        }
        return minors <= 1
    }

    private val PST_KING_END = intArrayOf(
        -50,-30,-30,-30,-30,-30,-30,-50,
        -30,-30,0,0,0,0,-30,-30,
        -30,-10,20,30,30,20,-10,-30,
        -30,-10,30,40,40,30,-10,-30,
        -30,-10,30,40,40,30,-10,-30,
        -30,-10,20,30,30,20,-10,-30,
        -30,-20,-10,0,0,-10,-20,-30,
        -50,-40,-30,-20,-20,-30,-40,-50
    )

    fun evaluate(s: ChessState): Int {
        var score = 0
        var nonPawnMaterial = 0
        var queens = 0
        for (p in s.board) {
            val t = abs(p)
            if (t != PAWN && t != KING && p != 0) nonPawnMaterial += VALUES[t]
            if (t == QUEEN) queens++
        }
        val endgame = queens == 0 || nonPawnMaterial <= 2600
        for (i in 0..63) {
            val p = s.board[i]
            if (p == 0) continue
            val t = abs(p)
            val pst = when (t) {
                PAWN -> PST_PAWN; KNIGHT -> PST_KNIGHT; BISHOP -> PST_BISHOP
                ROOK -> PST_ROOK; QUEEN -> PST_QUEEN
                else -> if (endgame) PST_KING_END else PST_KING
            }
            val idx = if (p > 0) i else (7 - i / 8) * 8 + i % 8
            var v = VALUES[t] + pst[idx]
            // Passed pawn bonus: no enemy pawn ahead on same/adjacent files.
            if (t == PAWN) {
                val file = i % 8
                val rank = i / 8
                var passed = true
                for (j in 0..63) {
                    val q = s.board[j]
                    if (abs(q) == PAWN && (q > 0) != (p > 0)) {
                        val qf = j % 8
                        val qr = j / 8
                        if (abs(qf - file) <= 1 && ((p > 0 && qr > rank) || (p < 0 && qr < rank))) {
                            passed = false
                            break
                        }
                    }
                }
                if (passed) v += if (p > 0) rank * 12 else (7 - rank) * 12
            }
            // Bishop pair
            score += if (p > 0) v else -v
        }
        score += positionalEval(s, endgame)
        val whiteBishops = s.board.count { it == BISHOP }
        val blackBishops = s.board.count { it == -BISHOP }
        if (whiteBishops >= 2) score += 30
        if (blackBishops >= 2) score -= 30
        // Mop-up: when clearly winning in endgame, drive enemy king to edge, bring own king close.
        if (endgame && abs(score) > 300) {
            val wk = kingSquare(s, true)
            val bk = kingSquare(s, false)
            if (wk >= 0 && bk >= 0) {
                val loserKing = if (score > 0) bk else wk
                val winnerKing = if (score > 0) wk else bk
                val edgeDist = minOf(
                    loserKing % 8, 7 - loserKing % 8, loserKing / 8, 7 - loserKing / 8
                )
                val kingDist = abs(winnerKing % 8 - loserKing % 8) + abs(winnerKing / 8 - loserKing / 8)
                val mop = (3 - edgeDist) * 12 + (14 - kingDist) * 4
                score += if (score > 0) mop else -mop
            }
        }
        // Endgame knowledge: KQ/KR vs K mate drive, rook behind passed pawn,
        // Lucena/Philidor patterns, king opposition.
        if (endgame) {
            score += endgameKnowledge(s)
        }
        return score
    }

    /**
     * v6 positional evaluation (White perspective): mobility, king safety,
     * pawn structure, rook files, knight outposts, centre control.
     * Hand-crafted terms in the Stockfish classical-eval spirit; not NNUE.
     */
    private fun positionalEval(s: ChessState, endgame: Boolean): Int {
        var score = 0
        val b = s.board
        // Pawn file counts for structure + rook files.
        val whitePawnsOnFile = IntArray(8)
        val blackPawnsOnFile = IntArray(8)
        for (i in 0..63) {
            if (b[i] == PAWN) whitePawnsOnFile[i % 8]++
            if (b[i] == -PAWN) blackPawnsOnFile[i % 8]++
        }
        for (i in 0..63) {
            val piece = b[i]
            if (piece == 0) continue
            val white = piece > 0
            val sign = if (white) 1 else -1
            val t = abs(piece)
            val file = i % 8
            val rank = i / 8
            when (t) {
                PAWN -> {
                    val own = if (white) whitePawnsOnFile else blackPawnsOnFile
                    val enemy = if (white) blackPawnsOnFile else whitePawnsOnFile
                    if (own[file] > 1) score -= sign * 12 // doubled
                    val left = if (file > 0) own[file - 1] else 0
                    val right = if (file < 7) own[file + 1] else 0
                    if (left + right == 0) score -= sign * 14 // isolated
                    // Supported pawn (defended by another pawn).
                    val backRank = if (white) rank - 1 else rank + 1
                    if (backRank in 0..7) {
                        for (df in intArrayOf(-1, 1)) {
                            val nf = file + df
                            if (nf in 0..7 && b[backRank * 8 + nf] == piece) score += sign * 8
                        }
                    }
                    // Centre pawns.
                    if (file in 3..4 && rank in 3..4) score += sign * 10
                    if (enemy[file] == 0 && left + right > 0) score += sign * 5 // half-open lever
                }
                KNIGHT, BISHOP -> {
                    // Mobility: attacked squares, small weight.
                    val mob = attacksFrom(s, i).size
                    score += sign * mob * if (t == KNIGHT) 4 else 3
                    // Knight outpost: advanced, pawn-supported, no enemy pawn can chase it.
                    if (t == KNIGHT) {
                        val advance = if (white) rank else 7 - rank
                        if (advance >= 3) {
                            val backRank = if (white) rank - 1 else rank + 1
                            var supported = false
                            if (backRank in 0..7) for (df in intArrayOf(-1, 1)) {
                                val nf = file + df
                                if (nf in 0..7 && b[backRank * 8 + nf] == (if (white) PAWN else -PAWN)) supported = true
                            }
                            var chaseable = false
                            for (df in intArrayOf(-1, 1)) {
                                val nf = file + df
                                if (nf !in 0..7) continue
                                for (r in 0..7) {
                                    if (b[r * 8 + nf] == (if (white) -PAWN else PAWN) &&
                                        (if (white) r > rank else r < rank)) chaseable = true
                                }
                            }
                            if (supported && !chaseable) score += sign * 28
                        }
                    }
                }
                ROOK -> {
                    val own = if (white) whitePawnsOnFile[file] else blackPawnsOnFile[file]
                    val enemy = if (white) blackPawnsOnFile[file] else whitePawnsOnFile[file]
                    if (own == 0 && enemy == 0) score += sign * 22 // open file
                    else if (own == 0) score += sign * 12 // semi-open file
                    val seventh = if (white) rank == 6 else rank == 1
                    if (seventh) score += sign * 24 // rook on 7th
                }
                QUEEN -> {
                    if (!endgame) {
                        val advance = if (white) rank else 7 - rank
                        if (advance >= 4) score -= sign * 8 // early queen raid penalty
                    }
                }
                KING -> {
                    if (!endgame) {
                        // Pawn shield in front of king.
                        val shieldRank = if (white) rank + 1 else rank - 1
                        var shield = 0
                        if (shieldRank in 0..7) for (df in -1..1) {
                            val nf = file + df
                            if (nf in 0..7 && b[shieldRank * 8 + nf] == (if (white) PAWN else -PAWN)) shield++
                        }
                        score += sign * shield * 14
                        // Open file next to king is dangerous.
                        val own = if (white) whitePawnsOnFile[file] else blackPawnsOnFile[file]
                        if (own == 0) score -= sign * 18
                        // Enemy attackers near king zone.
                        var attackers = 0
                        for (j in 0..63) {
                            val q = b[j]
                            if (q == 0 || (q > 0) == white || abs(q) == PAWN || abs(q) == KING) continue
                            val df = abs(j % 8 - file); val dr = abs(j / 8 - rank)
                            if (df <= 2 && dr <= 2) attackers++
                        }
                        score -= sign * attackers * attackers * 6
                    }
                }
            }
        }
        return score
    }

    private fun endgameKnowledge(s: ChessState): Int {
        var bonus = 0
        val wk = kingSquare(s, true)
        val bk = kingSquare(s, false)
        if (wk < 0 || bk < 0) return 0
        val whitePieces = s.board.filter { it > 0 && abs(it) != KING }
        val blackPieces = s.board.filter { it < 0 && abs(it) != KING }
        // KQ vs K / KR vs K: extra drive-to-edge and king approach so mate is found fast.
        fun mateDrive(winnerWhite: Boolean): Int {
            val loser = if (winnerWhite) bk else wk
            val winner = if (winnerWhite) wk else bk
            val edge = minOf(loser % 8, 7 - loser % 8, loser / 8, 7 - loser / 8)
            val dist = abs(winner % 8 - loser % 8) + abs(winner / 8 - loser / 8)
            return (3 - edge) * 25 + (14 - dist) * 8
        }
        if (blackPieces.isEmpty() && whitePieces.any { abs(it) == QUEEN || abs(it) == ROOK }) bonus += mateDrive(true)
        if (whitePieces.isEmpty() && blackPieces.any { abs(it) == QUEEN || abs(it) == ROOK }) bonus -= mateDrive(false)
        // Rook behind passed pawn (own or enemy) and rook on 7th; Lucena bridge idea:
        // passed pawn on 7th with rook support is near-winning; Philidor: defending
        // rook on its 6th rank against pawn on 6th holds, small defensive bonus.
        for (i in 0..63) {
            val piece = s.board[i]
            if (abs(piece) != PAWN) continue
            val white = piece > 0
            val file = i % 8
            val rank = i / 8
            var passed = true
            for (j in 0..63) {
                val q = s.board[j]
                if (abs(q) == PAWN && (q > 0) != white) {
                    if (abs(j % 8 - file) <= 1 && ((white && j / 8 > rank) || (!white && j / 8 < rank))) {
                        passed = false; break
                    }
                }
            }
            if (!passed) continue
            val sign = if (white) 1 else -1
            val advance = if (white) rank else 7 - rank
            if (advance >= 5) bonus += sign * (advance - 4) * 35 // 6th/7th rank passed pawn
            for (j in 0..63) {
                val q = s.board[j]
                if (abs(q) != ROOK) continue
                val rookWhite = q > 0
                if (j % 8 != file) continue
                val behind = if (white) j / 8 < rank else j / 8 > rank
                if (rookWhite == white && behind) bonus += sign * 30 // rook behind own passed pawn
                if (rookWhite != white && !behind) bonus -= sign * 20 // enemy rook in front (blockade/Philidor style)
            }
            // Philidor defence: defending rook on 6th rank (from defender side) vs pawn not yet on 7th.
            val defendRank = if (white) 5 else 2
            if (advance == 5) {
                for (j in 0..63) {
                    val q = s.board[j]
                    if (abs(q) == ROOK && (q > 0) != white && j / 8 == defendRank) bonus -= sign * 25
                }
            }
        }
        // King opposition in pawn endgames.
        val onlyPawns = s.board.all { it == 0 || abs(it) == PAWN || abs(it) == KING }
        if (onlyPawns) {
            val df = abs(wk % 8 - bk % 8)
            val dr = abs(wk / 8 - bk / 8)
            if (df == 0 && dr == 2) bonus += if (s.whiteToMove) -15 else 15
            if (dr == 0 && df == 2) bonus += if (s.whiteToMove) -15 else 15
        }
        return bonus
    }

    // ================= Engine v2: iterative deepening search =================
    // Negamax alpha-beta with transposition table, null-move pruning, late move
    // reductions, killer/history ordering, aspiration windows, deeper quiescence,
    // opening book, endgame knowledge and contempt (draw avoidance) at top level.

    data class HintResult(
        val score: Int, val best: Move?, val label: String,
        val tactic: String?, val depth: Int, val nodes: Long
    )

    private class SearchAbort : Exception()

    private class TTEntry(val depth: Int, val score: Int, val flag: Int, val best: Move?)
    // flag: 0 exact, 1 lower bound, 2 upper bound

    private val tt = HashMap<Long, TTEntry>(1 shl 16)
    private val killers = Array(128) { arrayOfNulls<Move>(2) }
    private val history = Array(64) { IntArray(64) }
    private val counterMoves = Array(64) { arrayOfNulls<Move>(64) }
    private var nodes: Long = 0
    private var deadlineMs: Long = Long.MAX_VALUE
    private var contemptCp: Int = 0

    // Zobrist keys, deterministic seed so behaviour is stable between runs.
    private val zobristPiece = Array(13) { LongArray(64) }
    private val zobristSide: Long
    private val zobristCastle = LongArray(16)
    private val zobristEp = LongArray(9)

    init {
        var seed = 0x5DEECE66DL
        fun nextLong(): Long {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            return seed xor (seed ushr 33)
        }
        for (p in 0..12) for (i in 0..63) zobristPiece[p][i] = nextLong()
        zobristSide = nextLong()
        for (i in 0..15) zobristCastle[i] = nextLong()
        for (i in 0..8) zobristEp[i] = nextLong()
    }

    private fun hash(s: ChessState): Long {
        var h = 0L
        for (i in 0..63) {
            val p = s.board[i]
            if (p != 0) h = h xor zobristPiece[p + 6][i]
        }
        if (!s.whiteToMove) h = h xor zobristSide
        h = h xor zobristCastle[s.castling and 15]
        h = h xor zobristEp[if (s.epSquare >= 0) s.epSquare % 8 else 8]
        return h
    }

    private fun checkTime() {
        if (nodes and 1023L == 0L && System.currentTimeMillis() >= deadlineMs) throw SearchAbort()
    }

    private fun drawScore(): Int = -contemptCp

    private fun hasNonPawnMaterial(s: ChessState, white: Boolean): Boolean {
        for (p in s.board) {
            if (p != 0 && (p > 0) == white && abs(p) != PAWN && abs(p) != KING) return true
        }
        return false
    }

    private fun ordered(s: ChessState, moves: List<Move>, ttMove: Move?, ply: Int, prevMove: Move? = null): List<Move> =
        moves.sortedByDescending { m ->
            var sc = 0
            if (ttMove != null && m.from == ttMove.from && m.to == ttMove.to && m.promo == ttMove.promo) sc += 1_000_000
            val victim = abs(s.board[m.to])
            if (victim != 0) sc += 100_000 + 10 * VALUES[victim] - VALUES[abs(s.board[m.from])] / 10
            if (m.promo != 0) sc += 90_000 + VALUES[m.promo]
            if (ply < 128) {
                val k = killers[ply]
                if (k[0] != null && m.from == k[0]!!.from && m.to == k[0]!!.to) sc += 80_000
                else if (k[1] != null && m.from == k[1]!!.from && m.to == k[1]!!.to) sc += 70_000
            }
            if (prevMove != null) {
                val cm = counterMoves[prevMove.from][prevMove.to]
                if (cm != null && m.from == cm.from && m.to == cm.to) sc += 65_000
            }
            sc += min(history[m.from][m.to], 60_000)
            sc
        }

    /** Static exchange evaluation: net material outcome of captures on m.to. */
    private fun see(s: ChessState, m: Move): Int {
        val target = abs(s.board[m.to])
        if (target == 0 && m.flags and 2 == 0) return 0
        var gain = if (m.flags and 2 != 0) VALUES[PAWN] else VALUES[target]
        var state = makeMove(s, m)
        var attackerValue = VALUES[abs(state.board[m.to])]
        var sideWhite = state.whiteToMove
        var sign = -1
        while (true) {
            // Least valuable attacker of side to move on m.to.
            var bestFrom = -1
            var bestVal = Int.MAX_VALUE
            for (lm in legalMoves(state)) {
                if (lm.to == m.to && VALUES[abs(state.board[lm.from])] < bestVal) {
                    bestVal = VALUES[abs(state.board[lm.from])]
                    bestFrom = lm.from
                }
            }
            if (bestFrom < 0) break
            val recapture = legalMoves(state).first { it.from == bestFrom && it.to == m.to }
            gain += sign * attackerValue
            if (sign < 0 && gain < 0) break
            attackerValue = bestVal
            state = makeMove(state, recapture)
            sideWhite = state.whiteToMove
            sign = -sign
            if (abs(gain) > 2000) break
        }
        return gain
    }

    /** Quiescence: captures/promotions (all evasions in check), delta pruning. Side-relative score. */
    private fun qsearch(s: ChessState, alphaIn: Int, beta: Int, ply: Int): Int {
        nodes++
        checkTime()
        val standPatWhite = evaluate(s)
        val standPat = if (s.whiteToMove) standPatWhite else -standPatWhite
        if (ply >= 32) return standPat
        val inChk = inCheck(s, s.whiteToMove)
        var alpha = alphaIn
        if (!inChk) {
            if (standPat >= beta) return standPat
            alpha = max(alpha, standPat)
        }
        val all = legalMoves(s)
        if (all.isEmpty()) return if (inChk) -MATE + ply else drawScore()
        val moves = if (inChk) all else all.filter {
            s.board[it.to] != 0 || it.promo != 0 || it.flags and 2 != 0
        }
        var best = if (inChk) -MATE - 1000 else standPat
        for (m in ordered(s, moves, null, ply)) {
            if (!inChk) {
                // SEE pruning: a capture that loses material by force rarely helps.
                if (s.board[m.to] != 0 && m.promo == 0 && VALUES[abs(s.board[m.from])] > VALUES[abs(s.board[m.to])] + 60 && see(s, m) < -60) continue
                // Delta pruning: even winning the piece cannot raise alpha.
                val gain = VALUES[abs(s.board[m.to])] + if (m.promo != 0) VALUES[m.promo] else 0
                if (standPat + gain + 200 < alpha) continue
            }
            val v = -qsearch(makeMove(s, m), -beta, -alpha, ply + 1)
            if (v > best) best = v
            if (v > alpha) alpha = v
            if (alpha >= beta) break
        }
        return best
    }

    /** Negamax alpha-beta. Returns score relative to side to move. */
    private fun negamax(s: ChessState, depthIn: Int, alphaIn: Int, betaIn: Int, ply: Int, allowNull: Boolean, prevMove: Move? = null): Int {
        nodes++
        checkTime()
        if (ply > 0 && (s.halfmove >= 100 || insufficientMaterial(s))) return drawScore()
        if (depthIn <= 0) return qsearch(s, alphaIn, betaIn, ply)
        var depth = depthIn
        var alpha = alphaIn
        var beta = betaIn
        val inChk = inCheck(s, s.whiteToMove)
        if (inChk && ply < 64) depth++ // check extension

        val key = hash(s)
        val ttEntry = tt[key]
        var ttMove: Move? = null
        if (ttEntry != null) {
            ttMove = ttEntry.best
            if (ply > 0 && ttEntry.depth >= depth) {
                when (ttEntry.flag) {
                    0 -> return ttEntry.score
                    1 -> alpha = max(alpha, ttEntry.score)
                    else -> beta = min(beta, ttEntry.score)
                }
                if (alpha >= beta) return ttEntry.score
            }
        }

        // Null-move pruning: if passing still beats beta, position is too good.
        if (allowNull && depth >= 3 && !inChk && ply > 0 &&
            hasNonPawnMaterial(s, s.whiteToMove)
        ) {
            val nullState = s.copy()
            nullState.whiteToMove = !s.whiteToMove
            nullState.epSquare = -1
            val r = 2 + depth / 4
            val nullScore = -negamax(nullState, depth - 1 - r, -beta, -beta + 1, ply + 1, false, null)
            if (nullScore >= beta && abs(nullScore) < MATE - 1000) return beta
        }

        val moves = legalMoves(s)
        if (moves.isEmpty()) return if (inChk) -MATE + ply else drawScore()

        var best = -MATE - 1000
        var bestMove: Move? = null
        var flag = 2 // upper bound until proven otherwise
        var moveIndex = 0
        for (m in ordered(s, moves, ttMove, ply, prevMove)) {
            val next = makeMove(s, m)
            val isCapture = s.board[m.to] != 0 || m.flags and 2 != 0
            val givesCheck = inCheck(next, next.whiteToMove)
            // Futility pruning: quiet move at shallow depth cannot raise alpha.
            if (depth <= 2 && moveIndex > 0 && !isCapture && m.promo == 0 && !inChk && !givesCheck &&
                abs(alpha) < MATE - 1000) {
                val staticEval = if (s.whiteToMove) evaluate(s) else -evaluate(s)
                if (staticEval + 120 * depth <= alpha) { moveIndex++; continue }
            }
            var v: Int
            // Late move reductions for quiet late moves, with re-search.
            if (moveIndex >= 3 && depth >= 3 && !isCapture && m.promo == 0 && !inChk && !givesCheck) {
                val reduction = (1 + kotlin.math.ln(depth.toDouble()) *
                    kotlin.math.ln(moveIndex.toDouble()) / 2.2).toInt().coerceIn(1, depth - 1)
                v = -negamax(next, depth - 1 - reduction, -alpha - 1, -alpha, ply + 1, true, m)
                if (v > alpha) v = -negamax(next, depth - 1, -beta, -alpha, ply + 1, true, m)
            } else if (moveIndex == 0) {
                v = -negamax(next, depth - 1, -beta, -alpha, ply + 1, true, m)
            } else {
                // Principal variation search: null window first.
                v = -negamax(next, depth - 1, -alpha - 1, -alpha, ply + 1, true, m)
                if (v > alpha && v < beta) v = -negamax(next, depth - 1, -beta, -alpha, ply + 1, true, m)
            }
            if (v > best) { best = v; bestMove = m }
            if (v > alpha) {
                alpha = v
                flag = 0
            }
            if (alpha >= beta) {
                flag = 1
                if (!isCapture && ply < 128) {
                    val k = killers[ply]
                    if (k[0] == null || k[0]!!.from != m.from || k[0]!!.to != m.to) {
                        k[1] = k[0]
                        k[0] = m
                    }
                    // History with gravity so old bonuses decay.
                    val bonus = depth * depth
                    history[m.from][m.to] += bonus - history[m.from][m.to] * bonus / 16384
                    if (prevMove != null) counterMoves[prevMove.from][prevMove.to] = m
                }
                break
            }
            moveIndex++
        }
        if (tt.size > 700_000) tt.clear()
        val old = tt[key]
        if (old == null || depth >= old.depth - 1) tt[key] = TTEntry(depth, best, flag, bestMove)
        return best
    }

    /** Root search at fixed depth. Returns (side-relative score, best move, all root scores). */
    private fun rootSearch(s: ChessState, depth: Int, alphaIn: Int, betaIn: Int, exactScores: Boolean = false): Triple<Int, Move?, List<Pair<Move, Int>>> {
        val moves = legalMoves(s)
        if (moves.isEmpty()) {
            val sc = if (inCheck(s, s.whiteToMove)) -MATE else drawScore()
            return Triple(sc, null, emptyList())
        }
        val ttMove = tt[hash(s)]?.best
        var alpha = alphaIn
        val beta = betaIn
        var best = -MATE - 1000
        var bestMove: Move? = null
        val scores = mutableListOf<Pair<Move, Int>>()
        var idx = 0
        for (m in ordered(s, moves, ttMove, 0)) {
            val next = makeMove(s, m)
            var v: Int
            if (exactScores) {
                // Full window per move: comparable exact scores for level slack picks.
                v = -negamax(next, depth - 1, -MATE - 1000, MATE + 1000, 1, true)
            } else if (idx == 0) {
                v = -negamax(next, depth - 1, -beta, -alpha, 1, true)
            } else {
                v = -negamax(next, depth - 1, -alpha - 1, -alpha, 1, true)
                if (v > alpha && v < beta) v = -negamax(next, depth - 1, -beta, -alpha, 1, true)
            }
            scores.add(m to v)
            if (v > best) { best = v; bestMove = m }
            if (v > alpha) alpha = v
            idx++
        }
        tt[hash(s)] = TTEntry(depth, best, 0, bestMove)
        return Triple(best, bestMove, scores)
    }

    /**
     * Iterative deepening with time budget and aspiration windows.
     * Returns (score White perspective, best move, completed depth).
     */
    fun searchTimed(s: ChessState, timeMs: Long, maxDepth: Int = 32, contempt: Int = 0): Triple<Int, Move?, Int> {
        val legal = legalMoves(s)
        if (legal.isEmpty()) {
            val sc = if (inCheck(s, s.whiteToMove)) {
                if (s.whiteToMove) -MATE else MATE
            } else 0
            return Triple(sc, null, 0)
        }
        if (legal.size == 1) {
            val only = legal[0]
            return Triple(moveScore(s, only, 3), only, 1)
        }
        contemptCp = contempt
        nodes = 0
        deadlineMs = System.currentTimeMillis() + max(30L, timeMs)
        var bestMove: Move? = legal[0]
        var bestScoreRel = 0
        var completedDepth = 0
        try {
            var depth = 1
            while (depth <= maxDepth) {
                var alpha = -MATE - 1000
                var beta = MATE + 1000
                if (depth >= 4) {
                    alpha = bestScoreRel - 35
                    beta = bestScoreRel + 35
                }
                var result = rootSearch(s, depth, alpha, beta)
                // Aspiration fail: widen and re-search same depth.
                var widen = 0
                while ((result.first <= alpha || result.first >= beta) && widen < 3) {
                    widen++
                    val window = 35 * (1 shl widen) + 80
                    alpha = if (result.first <= alpha) result.first - window else alpha
                    beta = if (result.first >= beta) result.first + window else beta
                    if (widen == 3) { alpha = -MATE - 1000; beta = MATE + 1000 }
                    result = rootSearch(s, depth, alpha, beta)
                }
                bestScoreRel = result.first
                if (result.second != null) bestMove = result.second
                completedDepth = depth
                if (abs(bestScoreRel) > MATE - 1000) break // mate found
                if (System.currentTimeMillis() >= deadlineMs) break
                depth++
            }
        } catch (e: SearchAbort) {
            // Keep result of last completed depth.
        } finally {
            deadlineMs = Long.MAX_VALUE
            contemptCp = 0
        }
        val whiteScore = if (s.whiteToMove) bestScoreRel else -bestScoreRel
        return Triple(whiteScore, bestMove, completedDepth)
    }

    /** All root moves scored at iterative-deepening depth within time budget (White perspective scores). */
    fun rankedMoves(s: ChessState, timeMs: Long, maxDepth: Int = 32, contempt: Int = 0): List<Pair<Move, Int>> {
        val legal = legalMoves(s)
        if (legal.isEmpty()) return emptyList()
        contemptCp = contempt
        nodes = 0
        deadlineMs = System.currentTimeMillis() + max(30L, timeMs)
        var lastScores: List<Pair<Move, Int>> = legal.map { it to evaluate(makeMove(s, it)) }
        try {
            var depth = 1
            while (depth <= maxDepth) {
                // Full window at root so every move gets a comparable score.
                val result = rootSearch(s, depth, -MATE - 1000, MATE + 1000, exactScores = true)
                if (result.third.isNotEmpty()) {
                    lastScores = result.third.map { (m, rel) ->
                        m to if (s.whiteToMove) rel else -rel
                    }
                }
                if (System.currentTimeMillis() >= deadlineMs) break
                depth++
            }
        } catch (e: SearchAbort) {
            // keep last completed
        } finally {
            deadlineMs = Long.MAX_VALUE
            contemptCp = 0
        }
        return lastScores.sortedByDescending { if (s.whiteToMove) it.second else -it.second }
    }

    /** Fixed-depth search (review/puzzles). Score White perspective. */
    fun search(s: ChessState, depth: Int): Pair<Int, Move?> {
        val (score, best, _) = searchTimed(s, 60_000L, max(1, depth))
        return score to best
    }

    /** Score of a specific move at given depth, White perspective. */
    fun moveScore(s: ChessState, m: Move, depth: Int): Int {
        val next = makeMove(s, m)
        if (legalMoves(next).isEmpty()) {
            return if (inCheck(next, next.whiteToMove)) {
                if (s.whiteToMove) MATE - 1 else -MATE + 1
            } else 0
        }
        if (depth <= 1) {
            contemptCp = 0
            nodes = 0
            deadlineMs = Long.MAX_VALUE
            val rel = -qsearch(next, -MATE - 1000, MATE + 1000, 1)
            return if (s.whiteToMove) rel else -rel
        }
        return search(next, depth - 1).first
    }

    // ================= Opening book =================
    private val bookLines = listOf(
        // Italian Game
        "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 c2c3 g8f6 d2d3 a7a6 c1g5 h7h6",
        "e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 d2d3 f8c5 c2c3 a7a6 b1d2 b7b5",
        // Ruy Lopez
        "e2e4 e7e5 g1f3 b8c6 f1b5 a7a6 b5a4 g8f6 e1g1 f8e7 f1e1 b7b5",
        // Sicilian Najdorf / general
        "e2e4 c7c5 g1f3 d7d6 d2d4 c5d4 f3d4 g8f6 b1c3 a7a6 c1e3 e7e5",
        "e2e4 c7c5 g1f3 b8c6 d2d4 c5d4 f3d4 g8f6 b1c3 d7d6 c1g5 e7e6",
        // French / Caro-Kann defences
        "e2e4 e7e6 d2d4 d7d5 b1c3 g8f6 e4e5 f6d7 f2f4 c7c5",
        "e2e4 c7c6 d2d4 d7d5 b1c3 d5e4 c3e4 c8f5 e4g3 f5g6",
        // London System
        "d2d4 d7d5 c1f4 g8f6 e2e3 e7e6 g1f3 c7c5 c2c3 b8c6 b1d2 f8d6",
        "d2d4 g8f6 c1f4 e7e6 e2e3 d7d5 g1f3 c7c5 c2c3 b8c6",
        // Queen's Gambit Declined / Accepted
        "d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 e2e3 e8g8 g1f3 h7h6",
        "d2d4 d7d5 c2c4 d5c4 g1f3 g8f6 e2e3 e7e6 f1c4 c7c5 e1g1 a7a6",
        // King's Indian Defence
        "d2d4 g8f6 c2c4 g7g6 b1c3 f8g7 e2e4 d7d6 g1f3 e8g8 f1e2 e7e5",
        // English / Catalan flavour
        "c2c4 e7e5 b1c3 g8f6 g1f3 b8c6 g2g3 d7d5 c4d5 f6d5",
        "d2d4 g8f6 c2c4 e7e6 g2g3 d7d5 f1g2 f8e7 g1f3 e8g8",
        // Scotch / Vienna / Petrov / Scandinavian
        "e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 g8f6 b1c3 f8b4 d4c6 b7c6",
        "e2e4 e7e5 b1c3 g8f6 f2f4 d7d5 f4e5 f6e4 g1f3 f8e7",
        "e2e4 e7e5 g1f3 g8f6 f3e5 d7d6 e5f3 f6e4 d2d4 d6d5",
        "e2e4 d7d5 e4d5 d8d5 b1c3 d5a5 d2d4 g8f6 g1f3 c7c6",
        // Pirc / Modern / Dutch
        "e2e4 d7d6 d2d4 g8f6 b1c3 g7g6 f2f4 f8g7 g1f3 e8g8",
        "e2e4 g7g6 d2d4 f8g7 b1c3 d7d6 f2f4 g8f6 g1f3 e8g8",
        "d2d4 f7f5 g2g3 g8f6 f1g2 e7e6 c2c4 d7d5 g1f3 c7c6",
        // Slav / Nimzo-Indian / Grunfeld / Benoni
        "d2d4 d7d5 c2c4 c7c6 g1f3 g8f6 b1c3 d5c4 a2a4 c8f5",
        "d2d4 g8f6 c2c4 e7e6 b1c3 f8b4 e2e3 e8g8 f1d3 d7d5",
        "d2d4 g8f6 c2c4 g7g6 b1c3 d7d5 c4d5 f6d5 e2e4 d5c3",
        "d2d4 g8f6 c2c4 c7c5 d4d5 e7e6 b1c3 e6d5 c4d5 d7d6",
        // Reti / Colle / Trompowsky / English reversed
        "g1f3 d7d5 c2c4 e7e6 g2g3 g8f6 f1g2 f8e7 e1g1 e8g8",
        "d2d4 d7d5 g1f3 g8f6 e2e3 e7e6 f1d3 c7c5 c2c3 b8c6",
        "d2d4 g8f6 c1g5 e7e6 e2e4 h7h6 g5f6 d8f6 b1c3 d7d6",
        "c2c4 c7c5 g1f3 g8f6 b1c3 d7d5 c4d5 f6d5 g2g3 b8c6",
        // Italian Evans / Fried Liver avoidance, Sicilian Alapin, French Advance
        "e2e4 e7e5 g1f3 b8c6 f1c4 f8c5 b2b4 c5b4 c2c3 b4a5 d2d4 e5d4",
        "e2e4 c7c5 c2c3 g8f6 e4e5 f6d5 d2d4 c5d4 g1f3 b8c6",
        "e2e4 e7e6 d2d4 d7d5 e4e5 c7c5 c2c3 b8c6 g1f3 d8b6"
    )

    private val book: Map<Long, List<String>> by lazy {
        val map = HashMap<Long, MutableList<String>>()
        for (line in bookLines) {
            var state = startPosition()
            for (uci in line.split(" ")) {
                val key = hash(state)
                val list = map.getOrPut(key) { mutableListOf() }
                if (uci !in list) list.add(uci)
                val move = legalMoves(state).firstOrNull { it.uci() == uci } ?: break
                state = makeMove(state, move)
            }
        }
        map
    }

    /** Opening book move for this position, or null when out of book. */
    fun bookMove(s: ChessState): Move? {
        val options = book[hash(s)] ?: return null
        val legal = legalMoves(s)
        val candidates = options.mapNotNull { uci -> legal.firstOrNull { it.uci() == uci } }
        if (candidates.isEmpty()) return null
        // Prefer first main line, slight variety among book moves.
        return candidates[(System.nanoTime() % candidates.size).toInt().let { if (it < 0) -it else it }]
    }

    // ================= Tactic detection + hint =================

    private fun attacksFrom(s: ChessState, sq: Int): List<Int> {
        // Squares attacked by piece on sq (pseudo-legal attack map).
        val p = s.board[sq]
        if (p == 0) return emptyList()
        val white = p > 0
        val t = abs(p)
        val r = sq / 8
        val f = sq % 8
        val out = mutableListOf<Int>()
        when (t) {
            PAWN -> {
                val d = if (white) 1 else -1
                for (df in intArrayOf(-1, 1)) {
                    val nr = r + d; val nf = f + df
                    if (nr in 0..7 && nf in 0..7) out.add(nr * 8 + nf)
                }
            }
            KNIGHT, KING -> {
                val offs = if (t == KNIGHT) arrayOf(
                    intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(-1, 2), intArrayOf(-2, 1),
                    intArrayOf(1, -2), intArrayOf(2, -1), intArrayOf(-1, -2), intArrayOf(-2, -1)
                ) else {
                    val list = mutableListOf<IntArray>()
                    for (dr in -1..1) for (df in -1..1) if (dr != 0 || df != 0) list.add(intArrayOf(dr, df))
                    list.toTypedArray()
                }
                for (o in offs) {
                    val nr = r + o[0]; val nf = f + o[1]
                    if (nr in 0..7 && nf in 0..7) out.add(nr * 8 + nf)
                }
            }
            else -> {
                val dirs = mutableListOf<IntArray>()
                if (t == BISHOP || t == QUEEN) {
                    dirs.add(intArrayOf(1, 1)); dirs.add(intArrayOf(1, -1))
                    dirs.add(intArrayOf(-1, 1)); dirs.add(intArrayOf(-1, -1))
                }
                if (t == ROOK || t == QUEEN) {
                    dirs.add(intArrayOf(1, 0)); dirs.add(intArrayOf(-1, 0))
                    dirs.add(intArrayOf(0, 1)); dirs.add(intArrayOf(0, -1))
                }
                for (o in dirs) {
                    var nr = r + o[0]; var nf = f + o[1]
                    while (nr in 0..7 && nf in 0..7) {
                        out.add(nr * 8 + nf)
                        if (s.board[nr * 8 + nf] != 0) break
                        nr += o[0]; nf += o[1]
                    }
                }
            }
        }
        return out
    }

    /** Name the tactic a move creates, or null for a quiet positional move. */
    fun detectTactic(s: ChessState, m: Move): String? {
        val next = makeMove(s, m)
        val moverWhite = s.whiteToMove
        if (legalMoves(next).isEmpty() && inCheck(next, next.whiteToMove)) return "Checkmate"
        val movedPiece = abs(next.board[m.to])
        // Fork: moved piece attacks two or more valuable enemy pieces (or king + piece).
        val attacked = attacksFrom(next, m.to).map { next.board[it] }
            .filter { it != 0 && (it > 0) != moverWhite }
        val valuable = attacked.filter { abs(it) >= KNIGHT }
        if (valuable.size >= 2 && valuable.any { abs(it) >= ROOK || abs(it) == KING }) return "Fork"
        if (attacked.any { abs(it) == KING } && valuable.size >= 2) return "Fork"
        // Pin / skewer: moved slider ray hits enemy piece with king/queen behind it.
        if (movedPiece == BISHOP || movedPiece == ROOK || movedPiece == QUEEN) {
            val dirs = mutableListOf<IntArray>()
            if (movedPiece == BISHOP || movedPiece == QUEEN) {
                dirs.add(intArrayOf(1, 1)); dirs.add(intArrayOf(1, -1))
                dirs.add(intArrayOf(-1, 1)); dirs.add(intArrayOf(-1, -1))
            }
            if (movedPiece == ROOK || movedPiece == QUEEN) {
                dirs.add(intArrayOf(1, 0)); dirs.add(intArrayOf(-1, 0))
                dirs.add(intArrayOf(0, 1)); dirs.add(intArrayOf(0, -1))
            }
            val r = m.to / 8; val f = m.to % 8
            for (o in dirs) {
                var nr = r + o[0]; var nf = f + o[1]
                var first: Int? = null
                while (nr in 0..7 && nf in 0..7) {
                    val q = next.board[nr * 8 + nf]
                    if (q != 0) {
                        if (first == null) {
                            if ((q > 0) == moverWhite) break
                            first = q
                        } else {
                            if ((q > 0) != moverWhite && (abs(q) == KING || abs(q) == QUEEN)) {
                                return if (abs(first) == KING || VALUES[abs(first!!)] > VALUES[abs(q)]) "Skewer" else "Pin"
                            }
                            break
                        }
                    }
                    nr += o[0]; nf += o[1]
                }
            }
        }
        // Discovered attack: another friendly slider now attacks king/queen through vacated square.
        if (inCheck(next, next.whiteToMove) && m.to != kingSquare(next, !moverWhite)) {
            val enemyKing = kingSquare(next, !moverWhite)
            if (enemyKing >= 0 && enemyKing !in attacksFrom(next, m.to)) return "Discovered check"
        }
        if (m.promo == QUEEN) return "Promotion"
        if (inCheck(next, next.whiteToMove)) return "Check"
        if (s.board[m.to] != 0 && VALUES[abs(s.board[m.to])] >= VALUES[abs(s.board[m.from])]) return "Winning capture"
        return null
    }

    /**
     * Deepest-search hint, labelled Brilliant when it is a mate, a tactic that
     * wins, or a sacrifice that still wins. Score White perspective.
     */
    fun hint(s: ChessState, timeMs: Long = 2500L): HintResult {
        val (score, best, depth) = searchTimed(s, timeMs, 32, contempt = 20)
        if (best == null) return HintResult(score, null, "Best", null, depth, nodes)
        val tactic = detectTactic(s, best)
        val moverScore = if (s.whiteToMove) score else -score
        val next = makeMove(s, best)
        val movedValue = VALUES[abs(next.board[best.to])]
        val capturedValue = VALUES[abs(s.board[best.to])]
        val sacrifice = movedValue >= 300 && capturedValue < movedValue - 150 &&
            isAttacked(next, best.to, !s.whiteToMove)
        val mate = abs(score) > MATE - 1000
        val label = when {
            mate -> "Brilliant"
            tactic != null && moverScore >= 150 -> "Brilliant"
            sacrifice && moverScore >= 50 -> "Brilliant"
            else -> "Best"
        }
        return HintResult(score, best, label, tactic, depth, nodes)
    }


    fun san(s: ChessState, m: Move): String {
        if (m.flags and 4 != 0) return "O-O" + suffix(s, m)
        if (m.flags and 8 != 0) return "O-O-O" + suffix(s, m)
        val p = s.board[m.from]
        val t = abs(p)
        val capture = s.board[m.to] != 0 || m.flags and 2 != 0
        val sb = StringBuilder()
        if (t == PAWN) {
            if (capture) sb.append("abcdefgh"[m.from % 8]).append('x')
            sb.append(squareName(m.to))
            if (m.promo != 0) sb.append('=').append(" PNBRQK"[m.promo])
        } else {
            sb.append(" PNBRQK"[t])
            // disambiguation
            val others = legalMoves(s).filter {
                it.to == m.to && it.from != m.from && abs(s.board[it.from]) == t
            }
            if (others.isNotEmpty()) {
                val sameFile = others.any { it.from % 8 == m.from % 8 }
                if (!sameFile) sb.append("abcdefgh"[m.from % 8])
                else sb.append(m.from / 8 + 1)
            }
            if (capture) sb.append('x')
            sb.append(squareName(m.to))
        }
        return sb.toString() + suffix(s, m)
    }

    private fun suffix(s: ChessState, m: Move): String {
        val next = makeMove(s, m)
        if (!inCheck(next, next.whiteToMove)) return ""
        return if (legalMoves(next).isEmpty()) "#" else "+"
    }

    fun pieceName(t: Int): String = when (t) {
        PAWN -> "Pawn"; KNIGHT -> "Knight"; BISHOP -> "Bishop"
        ROOK -> "Rook"; QUEEN -> "Queen"; KING -> "King"; else -> "Piece"
    }
}
