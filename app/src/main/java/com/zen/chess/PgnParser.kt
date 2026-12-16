package com.zen.chess

data class ImportedGame(
    val title: String,
    val states: List<ChessState>,
    val moves: List<Move>,
    val sans: List<String>,
    val finalState: ChessState,
    val resultText: String
)


object PgnParser {
    fun parsePgn(pgnRaw: String): ImportedGame? {
        val headers = mutableMapOf<String, String>()
        val headerRegex = Regex("""\[(\w+)\s+"([^"]*)"\]""")
        for (m in headerRegex.findAll(pgnRaw)) headers[m.groupValues[1]] = m.groupValues[2]
        var movetext = headerRegex.replace(pgnRaw, " ")
        // Remove comments and variations (nested).
        movetext = Regex("""\{[^}]*\}""").replace(movetext, " ")
        val noVariations = StringBuilder()
        var depth = 0
        for (ch in movetext) {
            when {
                ch == '(' -> depth++
                ch == ')' -> if (depth > 0) depth--
                depth == 0 -> noVariations.append(ch)
            }
        }
        movetext = noVariations.toString()
        movetext = Regex("""\$\d+""").replace(movetext, " ")
        movetext = Regex(""";\s*[^\n]*""").replace(movetext, " ")
        val startFen = headers["FEN"]
        var state = if (startFen != null) {
            if (!isValidFen(startFen)) return null
            ChessEngine.fromFen(startFen)
        } else ChessEngine.startPosition()
        val states = mutableListOf<ChessState>()
        val moves = mutableListOf<Move>()
        val sans = mutableListOf<String>()
        val results = setOf("1-0", "0-1", "1/2-1/2", "*")
        for (rawToken in movetext.split(Regex("""\s+"""))) {
            var token = rawToken.trim()
            if (token.isEmpty()) continue
            // Strip move numbers like 12. or 12... possibly attached: 12.e4
            token = token.replace(Regex("""^\d+\.(\.\.)?"""), "")
            if (token.isEmpty() || token in results) continue
            val move = sanToMove(state, token) ?: return null
            states.add(state.copy())
            sans.add(ChessEngine.san(state, move))
            moves.add(move)
            state = ChessEngine.makeMove(state, move)
        }
        if (moves.isEmpty()) return null
        val white = headers["White"] ?: "White"
        val black = headers["Black"] ?: "Black"
        val result = headers["Result"] ?: "*"
        val date = headers["Date"] ?: headers["UTCDate"] ?: ""
        val title = "$white vs $black" + if (date.isNotEmpty()) "  ($date)" else ""
        return ImportedGame(title, states, moves, sans, state, "Result: $result")
    }

    fun sanToMove(state: ChessState, tokenRaw: String): Move? {
        val legal = ChessEngine.legalMoves(state)
        fun norm(s: String): String = s.replace("+", "").replace("#", "")
            .replace("!", "").replace("?", "").replace("=", "")
            .replace("0-0-0", "O-O-O").replace("0-0", "O-O")
        val token = norm(tokenRaw.trim())
        // UCI fallback, e.g. e2e4 or e7e8q
        legal.firstOrNull { it.uci() == token.lowercase() }?.let { return it }
        legal.firstOrNull { norm(ChessEngine.san(state, it)) == token }?.let { return it }
        // Manual SAN fallback for full disambiguation, e.g. Qh4e1, R1a3, exd8Q.
        val m = Regex("""^([KQRBN])?([a-h]?[1-8]?)(x)?([a-h][1-8])([QRBN])?$""")
            .matchEntire(token) ?: return null
        val pieceType = when (m.groupValues[1]) {
            "K" -> 6; "Q" -> 5; "R" -> 4; "B" -> 3; "N" -> 2; else -> 1
        }
        val disambig = m.groupValues[2]
        val isCapture = m.groupValues[3] == "x"
        val dest = ChessEngine.parseSquare(m.groupValues[4])
        val promoType = when (m.groupValues[5]) {
            "Q" -> 5; "R" -> 4; "B" -> 3; "N" -> 2; else -> 0
        }
        val candidates = legal.filter { mv ->
            kotlin.math.abs(state.board[mv.from]) == pieceType && mv.to == dest &&
                mv.promo == promoType &&
                ((state.board[mv.to] != 0 || mv.flags and 2 != 0) == isCapture) &&
                disambig.all { ch ->
                    if (ch in 'a'..'h') mv.from % 8 == ch - 'a' else mv.from / 8 == ch - '1'
                }
        }
        return candidates.singleOrNull()
    }

    fun isValidFen(fen: String): Boolean {
        val parts = fen.trim().split(Regex("""\s+"""))
        if (parts.size < 2) return false
        val rows = parts[0].split("/")
        if (rows.size != 8) return false
        var whiteKings = 0
        var blackKings = 0
        for (row in rows) {
            var count = 0
            for (ch in row) {
                when {
                    ch.isDigit() -> count += ch - '0'
                    ch in "pnbrqkPNBRQK" -> {
                        count++
                        if (ch == 'K') whiteKings++
                        if (ch == 'k') blackKings++
                    }
                    else -> return false
                }
            }
            if (count != 8) return false
        }
        if (whiteKings != 1 || blackKings != 1) return false
        if (parts[1] != "w" && parts[1] != "b") return false
        val state = ChessEngine.fromFen(fen.trim())
        // No pawns on first/last rank, kings not adjacent,
        // and the side not to move must not be in check.
        for (f in 0..7) {
            if (kotlin.math.abs(state.board[f]) == 1) return false
            if (kotlin.math.abs(state.board[56 + f]) == 1) return false
        }
        val wk = ChessEngine.kingSquare(state, true)
        val bk = ChessEngine.kingSquare(state, false)
        if (kotlin.math.abs(wk % 8 - bk % 8) <= 1 &&
            kotlin.math.abs(wk / 8 - bk / 8) <= 1) return false
        if (ChessEngine.inCheck(state, !state.whiteToMove)) return false
        return true
    }

}
