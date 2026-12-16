package com.zen.chess

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

class MainActivity : Activity() {

    private enum class Mode { PLAY, PUZZLE, LESSON }
    private enum class Tab { PLAY, REVIEW, PUZZLES, COURSES }

    private val prefs by lazy { getSharedPreferences("zen_chess", Context.MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    // Game state
    private var gameState: ChessState = ChessEngine.startPosition()
    private var displayState: ChessState = gameState
    private val historyStates = mutableListOf<ChessState>()
    private val historySans = mutableListOf<String>()
    private val historyMoves = mutableListOf<Move>()
    private var lastMove: Move? = null
    private var hintMove: Move? = null
    private var selectedSquare: Int = -1
    private var gameOver: Boolean = false
    private var gameResult: String = ""
    private var reviewedHash: Int = 0

    // Settings
    private var vsAi: Boolean = true
    private var level: Int = 3
    private var userWhite: Boolean = true
    private var whiteBottom: Boolean = true
    private var thinking: Boolean = false
    private var manualOverride: Boolean = false

    private var mode: Mode = Mode.PLAY
    private var tab: Tab = Tab.PLAY

    // Puzzle / lesson
    private var currentPuzzle: Puzzle? = null
    private var puzzleFromMistake: Boolean = false
    private var currentLesson: Lesson? = null
    private var currentLessonKey: String = ""

    // Views
    private lateinit var boardView: BoardView
    private lateinit var evalBar: EvalBarView
    private lateinit var statusView: TextView
    private lateinit var turnView: TextView
    private lateinit var moveListView: TextView
    private lateinit var reviewView: TextView
    private lateinit var puzzleView: TextView
    private lateinit var coursesLayout: LinearLayout
    private lateinit var playPanel: LinearLayout
    private lateinit var reviewPanel: LinearLayout
    private lateinit var puzzlePanel: LinearLayout
    private lateinit var coursesPanel: LinearLayout
    private lateinit var modeButton: Button
    private lateinit var levelButton: Button
    private lateinit var colorButton: Button

    private val levelNames = arrayOf("Beginner 500", "Casual 1000", "Club 1500", "Expert 2000", "Grandmaster 2400+")
    // Engine v2: iterative deepening time budget per level (ms). Top level thinks 2.5s.
    private val levelTimeMs = longArrayOf(150, 350, 700, 1300, 2500)
    private val levelSlackCp = intArrayOf(300, 150, 70, 25, 0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        level = prefs.getInt("level", 3)
        vsAi = prefs.getBoolean("vs_ai", true)
        userWhite = prefs.getBoolean("user_white", true)
        whiteBottom = userWhite
        buildUi()
        newGame()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    // ---------- UI construction ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun glass(fill: Int, stroke: Int, radius: Float = 18f): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(radius.toInt()).toFloat()
        d.setColor(fill)
        d.setStroke(dp(1), stroke)
        return d
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        return t
    }

    private fun actionButton(text: String, accent: Boolean = false, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = text
        b.textSize = 13f
        b.isAllCaps = false
        b.setTextColor(if (accent) Color.parseColor("#0A0F1A") else Color.parseColor("#E8F0FF"))
        b.background = if (accent) {
            val d = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#C6FF00"), Color.parseColor("#00E5FF"))
            )
            d.cornerRadius = dp(14).toFloat()
            d
        } else glass(Color.parseColor("#141B2E"), Color.parseColor("#2E4A6B"), 14f)
        b.setPadding(dp(10), dp(8), dp(10), dp(8))
        b.setOnClickListener { onClick() }
        return b
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#05070D"))
        root.setPadding(dp(12), dp(10), dp(12), dp(12))

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val title = label("ZEN CHESS", 26f, Color.WHITE, true)
        title.letterSpacing = 0.12f
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sub = label("Play - Review - Puzzles - Courses", 11f, Color.parseColor("#8FE388"))
        header.addView(sub)
        root.addView(header)

        turnView = label("", 15f, Color.parseColor("#C6FF00"), true)
        turnView.setPadding(0, dp(6), 0, dp(2))
        root.addView(turnView)

        statusView = label("", 13f, Color.parseColor("#B9C7E6"))
        root.addView(statusView)

        evalBar = EvalBarView(this)
        val evalParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14))
        evalParams.topMargin = dp(8)
        evalParams.bottomMargin = dp(8)
        root.addView(evalBar, evalParams)

        boardView = BoardView(this)
        val screenW = resources.displayMetrics.widthPixels
        val boardSize = screenW - dp(24)
        boardView.layoutParams = LinearLayout.LayoutParams(boardSize, boardSize)
        root.addView(boardView)

        // Controls row 1
        val row1 = LinearLayout(this)
        row1.orientation = LinearLayout.HORIZONTAL
        row1.setPadding(0, dp(10), 0, 0)
        modeButton = actionButton("") { toggleMode() }
        levelButton = actionButton("") { cycleLevel() }
        colorButton = actionButton("") { toggleColor() }
        row1.addView(modeButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))
        row1.addView(levelButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f))
        row1.addView(colorButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(row1)

        // Controls row 2
        val row2 = LinearLayout(this)
        row2.orientation = LinearLayout.HORIZONTAL
        row2.setPadding(0, dp(8), 0, 0)
        row2.addView(actionButton("New Game", true) { newGame() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))
        row2.addView(actionButton("Hint") { showHint() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row2.addView(actionButton("Undo") { undo() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row2.addView(actionButton("Resign") { resign() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row2.addView(actionButton("Flip") {
            whiteBottom = !whiteBottom
            boardView.invalidate()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(row2)

        // Tabs
        val tabRow = LinearLayout(this)
        tabRow.orientation = LinearLayout.HORIZONTAL
        tabRow.setPadding(0, dp(10), 0, dp(6))
        tabRow.addView(actionButton("Moves") { showTab(Tab.PLAY) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tabRow.addView(actionButton("Review") { showTab(Tab.REVIEW) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tabRow.addView(actionButton("Puzzles") { showTab(Tab.PUZZLES) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        tabRow.addView(actionButton("Courses") { showTab(Tab.COURSES) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(tabRow)

        // Panels
        playPanel = panel()
        moveListView = label("No moves yet.", 14f, Color.parseColor("#E8F0FF"))
        moveListView.typeface = Typeface.MONOSPACE
        playPanel.addView(moveListView)
        root.addView(playPanel)

        reviewPanel = panel()
        val reviewButtons = LinearLayout(this)
        reviewButtons.orientation = LinearLayout.HORIZONTAL
        reviewButtons.addView(actionButton("Analyse Game", true) { analyseGame() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reviewButtons.addView(actionButton("Take Back AI Move") {
            showTab(Tab.PLAY)
            undo()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reviewPanel.addView(reviewButtons)
        reviewView = label("Finish or resign a game, then analyse. Every move is classified Best, Mistake or Blunder with the engine best move. Mistakes are saved and become your puzzles.", 14f, Color.parseColor("#E8F0FF"))
        reviewView.setPadding(0, dp(8), 0, 0)
        reviewPanel.addView(reviewView)
        root.addView(reviewPanel)

        puzzlePanel = panel()
        val puzzleButtons = LinearLayout(this)
        puzzleButtons.orientation = LinearLayout.HORIZONTAL
        puzzleButtons.addView(actionButton("Next Puzzle", true) { nextPuzzle() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        puzzleButtons.addView(actionButton("Puzzle Hint") { puzzleHint() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        puzzleButtons.addView(actionButton("Back To Game") { backToGame() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        puzzlePanel.addView(puzzleButtons)
        puzzleView = label("Puzzles come first from your own recorded mistakes, then from your weakest type.", 14f, Color.parseColor("#E8F0FF"))
        puzzleView.setPadding(0, dp(8), 0, 0)
        puzzlePanel.addView(puzzleView)
        root.addView(puzzlePanel)

        coursesPanel = panel()
        coursesLayout = LinearLayout(this)
        coursesLayout.orientation = LinearLayout.VERTICAL
        coursesPanel.addView(coursesLayout)
        root.addView(coursesPanel)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        updateSettingButtons()
        buildCourses()
        showTab(Tab.PLAY)
    }

    private fun panel(): LinearLayout {
        val p = LinearLayout(this)
        p.orientation = LinearLayout.VERTICAL
        p.background = glass(Color.parseColor("#0D1322"), Color.parseColor("#22365A"))
        p.setPadding(dp(12), dp(12), dp(12), dp(12))
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(16)
        p.layoutParams = lp
        return p
    }

    private fun showTab(t: Tab) {
        tab = t
        playPanel.visibility = if (t == Tab.PLAY) View.VISIBLE else View.GONE
        reviewPanel.visibility = if (t == Tab.REVIEW) View.VISIBLE else View.GONE
        puzzlePanel.visibility = if (t == Tab.PUZZLES) View.VISIBLE else View.GONE
        coursesPanel.visibility = if (t == Tab.COURSES) View.VISIBLE else View.GONE
        if (t == Tab.PUZZLES && mode != Mode.PUZZLE) nextPuzzle()
    }

    private fun updateSettingButtons() {
        modeButton.text = if (vsAi) "Mode: vs AI" else "Mode: 2 Players"
        levelButton.text = "AI: " + levelNames[level - 1]
        levelButton.isEnabled = vsAi
        levelButton.alpha = if (vsAi) 1f else 0.4f
        colorButton.text = if (userWhite) "You: White" else "You: Black"
        colorButton.isEnabled = vsAi
        colorButton.alpha = if (vsAi) 1f else 0.4f
    }

    private fun toggleMode() {
        vsAi = !vsAi
        prefs.edit().putBoolean("vs_ai", vsAi).apply()
        updateSettingButtons()
        newGame()
    }

    private fun cycleLevel() {
        level = if (level >= 5) 1 else level + 1
        prefs.edit().putInt("level", level).apply()
        updateSettingButtons()
        setStatus("AI level: " + levelNames[level - 1] + ". Applies from the next AI move.")
    }

    private fun toggleColor() {
        userWhite = !userWhite
        whiteBottom = userWhite
        prefs.edit().putBoolean("user_white", userWhite).apply()
        updateSettingButtons()
        newGame()
    }

    // ---------- Game flow ----------

    private fun newGame() {
        mode = Mode.PLAY
        gameState = ChessEngine.startPosition()
        displayState = gameState
        historyStates.clear()
        historySans.clear()
        historyMoves.clear()
        lastMove = null
        hintMove = null
        selectedSquare = -1
        gameOver = false
        gameResult = ""
        reviewedHash = 0
        thinking = false
        manualOverride = false
        if (vsAi) whiteBottom = userWhite
        refresh()
        setStatus(
            if (vsAi) "New game vs " + levelNames[level - 1] + " AI. You play " +
                (if (userWhite) "White." else "Black.")
            else "Pass and play: two players on this phone. White moves first."
        )
        maybeAiMove()
    }

    private fun isUserTurn(): Boolean {
        if (gameOver || thinking) return false
        if (!vsAi) return true
        if (manualOverride) return true
        return gameState.whiteToMove == userWhite
    }

    private fun maybeAiMove() {
        if (!vsAi || gameOver || mode != Mode.PLAY || manualOverride) return
        if (gameState.whiteToMove == userWhite) return
        thinking = true
        refresh()
        val stateSnapshot = gameState.copy()
        val lvl = level
        executor.execute {
            val move = pickAiMove(stateSnapshot, lvl)
            handler.post {
                thinking = false
                if (mode == Mode.PLAY && move != null && !gameOver) {
                    applyGameMove(move, byAi = true)
                } else {
                    refresh()
                }
            }
        }
    }

    /**
     * AI move. Engine v2: opening book at Club+, iterative deepening with
     * time budget, contempt at top levels so it fights for the win and avoids
     * easy draws. Lower levels pick among near-best moves (slack) but never
     * randomly hang material. Hint/review never use this weakening.
     */
    private fun pickAiMove(state: ChessState, lvl: Int): Move? {
        val legal = ChessEngine.legalMoves(state)
        if (legal.isEmpty()) return null
        if (lvl >= 3) {
            val book = ChessEngine.bookMove(state)
            if (book != null) return book
        }
        val timeMs = levelTimeMs[lvl - 1]
        val contempt = when (lvl) { 5 -> 35; 4 -> 20; else -> 0 }
        if (lvl >= 5) {
            return ChessEngine.searchTimed(state, timeMs, 32, contempt).second ?: legal[0]
        }
        val ranked = ChessEngine.rankedMoves(state, timeMs, 32, contempt)
        if (ranked.isEmpty()) return legal[0]
        val bestScore = ranked[0].second
        val slack = levelSlackCp[lvl - 1]
        val candidates = ranked.filter { (_, sc) ->
            val loss = if (state.whiteToMove) bestScore - sc else sc - bestScore
            loss <= slack
        }.map { it.first }
        return candidates[Random.nextInt(candidates.size)]
    }

    private fun applyGameMove(move: Move, byAi: Boolean) {
        val wasOverride = manualOverride
        manualOverride = false
        val san = ChessEngine.san(gameState, move)
        historyStates.add(gameState.copy())
        historySans.add(san)
        historyMoves.add(move)
        gameState = ChessEngine.makeMove(gameState, move)
        displayState = gameState
        lastMove = move
        hintMove = null
        selectedSquare = -1
        checkGameEnd()
        refresh()
        if (!gameOver) {
            setStatus(
                (when {
                    byAi -> "Opponent played $san. "
                    wasOverride -> "You played the opponent move yourself: $san. AI continues from here. "
                    else -> "You played $san. "
                }) + turnText()
            )
            maybeAiMove()
        }
    }

    private fun checkGameEnd() {
        val legal = ChessEngine.legalMoves(gameState)
        when {
            legal.isEmpty() && ChessEngine.inCheck(gameState, gameState.whiteToMove) -> {
                gameOver = true
                val winnerWhite = !gameState.whiteToMove
                gameResult = "Checkmate. " + (if (winnerWhite) "White" else "Black") + " wins."
                recordResult(winnerWhite)
            }
            legal.isEmpty() -> {
                gameOver = true
                gameResult = "Stalemate. Draw."
                recordResult(null)
            }
            ChessEngine.insufficientMaterial(gameState) -> {
                gameOver = true
                gameResult = "Draw by insufficient material."
                recordResult(null)
            }
            gameState.halfmove >= 100 -> {
                gameOver = true
                gameResult = "Draw by fifty-move rule."
                recordResult(null)
            }
            isThreefold() -> {
                gameOver = true
                gameResult = "Draw by threefold repetition."
                recordResult(null)
            }
        }
        if (gameOver) {
            setStatus(gameResult + " Open Review to analyse every move.")
        }
    }

    private fun isThreefold(): Boolean {
        val current = ChessEngine.toFen(gameState).substringBeforeLast(" ").substringBeforeLast(" ")
        var count = 1
        for (s in historyStates) {
            val f = ChessEngine.toFen(s).substringBeforeLast(" ").substringBeforeLast(" ")
            if (f == current) count++
        }
        return count >= 3
    }

    private fun recordResult(winnerWhite: Boolean?) {
        if (!vsAi) return
        val key = when {
            winnerWhite == null -> "draws"
            winnerWhite == userWhite -> "wins"
            else -> "losses"
        }
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    private fun resign() {
        if (mode != Mode.PLAY || gameOver) return
        gameOver = true
        gameResult = if (vsAi) {
            recordResult(!userWhite)
            "You resigned. " + (if (userWhite) "Black" else "White") + " wins."
        } else {
            val loser = if (gameState.whiteToMove) "White" else "Black"
            "$loser resigned. " + (if (gameState.whiteToMove) "Black" else "White") + " wins."
        }
        refresh()
        setStatus(gameResult + " Open Review to analyse every move.")
    }

    /**
     * Undo semantics: takes back the AI's last move so the user can play that
     * move themselves instead. After the user plays it, the AI continues from
     * the new position. Pressing Undo again takes back the user's own move.
     * In 2-player mode it takes back one move.
     */
    private fun undo() {
        if (mode != Mode.PLAY || thinking || historyStates.isEmpty()) return
        val lastMoverWhite = !gameState.whiteToMove
        val lastWasAi = vsAi && lastMoverWhite != userWhite
        gameState = historyStates.removeAt(historyStates.lastIndex)
        val undoneSan = historySans.removeAt(historySans.lastIndex)
        historyMoves.removeAt(historyMoves.lastIndex)
        displayState = gameState
        lastMove = historyMoves.lastOrNull()
        hintMove = null
        selectedSquare = -1
        gameOver = false
        gameResult = ""
        manualOverride = lastWasAi
        refresh()
        setStatus(
            if (lastWasAi) {
                "AI move $undoneSan taken back. Play the " +
                    (if (gameState.whiteToMove) "White" else "Black") +
                    " move yourself. AI continues after your move."
            } else {
                "Move $undoneSan taken back. " + turnText()
            }
        )
    }

    private fun showHint() {
        if (mode != Mode.PLAY || thinking || gameOver) return
        if (vsAi && gameState.whiteToMove != userWhite && !manualOverride) return
        thinking = true
        refresh()
        val snapshot = gameState.copy()
        executor.execute {
            // Hint always uses deepest timed search, never the weakened AI picker.
            val hint = ChessEngine.hint(snapshot, 2500L)
            val score = hint.score
            val best = hint.best
            handler.post {
                thinking = false
                if (best != null && mode == Mode.PLAY) {
                    hintMove = best
                    val san = ChessEngine.san(snapshot, best)
                    val tacticText = if (hint.tactic != null) " " + hint.tactic + "!" else ""
                    setStatus(hint.label + " move: $san$tacticText  (eval " + formatEval(score) +
                        ", depth " + hint.depth + ") - " + explainHint(snapshot, best))
                }
                refresh()
            }
        }
    }

    private fun formatEval(cp: Int): String {
        if (abs(cp) > 90000) return if (cp > 0) "mate for White" else "mate for Black"
        val pawns = cp / 100.0
        return (if (pawns >= 0) "+" else "") + String.format("%.2f", pawns)
    }

    private fun turnText(): String {
        if (gameOver) return gameResult
        if (thinking) return "Opponent is thinking..."
        if (manualOverride) {
            return "Take back: play the " + (if (gameState.whiteToMove) "White" else "Black") +
                " move yourself. AI continues after it."
        }
        return if (vsAi) {
            if (gameState.whiteToMove == userWhite) "Your turn (" + (if (userWhite) "White" else "Black") + ")."
            else "Opponent turn (" + (if (userWhite) "Black" else "White") + ")."
        } else {
            (if (gameState.whiteToMove) "White" else "Black") + " to move."
        }
    }

    private fun setStatus(text: String) {
        statusView.text = text
    }

    private fun refresh() {
        turnView.text = when (mode) {
            Mode.PLAY -> turnText()
            Mode.PUZZLE -> "Puzzle: " + (if (displayState.whiteToMove) "White" else "Black") + " to move. Find the best move."
            Mode.LESSON -> "Lesson: play the move from the lesson."
        }
        turnView.setTextColor(
            if (thinking) Color.parseColor("#00E5FF") else Color.parseColor("#C6FF00")
        )
        evalBar.evalCp = ChessEngine.evaluate(displayState)
        evalBar.invalidate()
        boardView.invalidate()
        // Move list
        if (historySans.isEmpty()) {
            moveListView.text = "No moves yet."
        } else {
            val sb = StringBuilder()
            var i = 0
            while (i < historySans.size) {
                sb.append(i / 2 + 1).append(". ").append(historySans[i])
                if (i + 1 < historySans.size) sb.append("   ").append(historySans[i + 1])
                sb.append("\n")
                i += 2
            }
            val wins = prefs.getInt("wins", 0)
            val losses = prefs.getInt("losses", 0)
            val draws = prefs.getInt("draws", 0)
            sb.append("\nRecord vs AI: W $wins  L $losses  D $draws")
            moveListView.text = sb.toString()
        }
    }

    // ---------- Board input ----------

    private fun onSquareTapped(square: Int) {
        if (thinking) return
        when (mode) {
            Mode.PLAY -> {
                if (!isUserTurn()) return
                handleMoveInput(gameState, square) { move -> applyGameMove(move, byAi = false) }
            }
            Mode.PUZZLE -> {
                handleMoveInput(displayState, square) { move -> checkPuzzleMove(move) }
            }
            Mode.LESSON -> {
                handleMoveInput(displayState, square) { move -> checkLessonMove(move) }
            }
        }
    }

    private fun handleMoveInput(state: ChessState, square: Int, play: (Move) -> Unit) {
        val piece = state.board[square]
        if (selectedSquare >= 0) {
            val options = ChessEngine.legalMovesFrom(state, selectedSquare).filter { it.to == square }
            if (options.isNotEmpty()) {
                selectedSquare = -1
                if (options.size > 1) {
                    // Promotion choice
                    val names = options.map {
                        ChessEngine.pieceName(it.promo)
                    }.toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle("Promote to")
                        .setItems(names) { _, which -> play(options[which]) }
                        .show()
                } else {
                    play(options[0])
                }
                boardView.invalidate()
                return
            }
        }
        selectedSquare = if (piece != 0 && (piece > 0) == state.whiteToMove) square else -1
        boardView.invalidate()
    }

    // ---------- Review + mistakes ----------

    private data class MistakeRecord(
        val fen: String, val playedUci: String, val bestUci: String,
        val type: String, val cpLoss: Int
    )

    private fun loadMistakes(): MutableList<MistakeRecord> {
        val raw = prefs.getString("mistakes", "") ?: ""
        if (raw.isEmpty()) return mutableListOf()
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("|")
            if (p.size < 5) null
            else MistakeRecord(p[0], p[1], p[2], p[3], p[4].toIntOrNull() ?: 0)
        }.toMutableList()
    }

    private fun saveMistakes(list: List<MistakeRecord>) {
        val capped = list.takeLast(200)
        val raw = capped.joinToString("\n") {
            listOf(it.fen, it.playedUci, it.bestUci, it.type, it.cpLoss.toString()).joinToString("|")
        }
        prefs.edit().putString("mistakes", raw).apply()
    }

    private fun classifyMistake(state: ChessState, played: Move, moveNumber: Int): String {
        val next = ChessEngine.makeMove(state, played)
        // Hanging material: opponent can capture a piece worth >= 300 for free next move.
        val oppBestCapture = ChessEngine.legalMoves(next).maxOfOrNull { m ->
            val victim = abs(next.board[m.to])
            if (victim >= 2) intArrayOf(0, 100, 320, 330, 500, 900, 0)[victim] else 0
        } ?: 0
        val pieceCount = state.board.count { it != 0 }
        return when {
            oppBestCapture >= 300 -> "Blunder"
            moveNumber <= 10 -> "Opening"
            pieceCount <= 12 -> "Endgame"
            else -> "Tactics"
        }
    }

    private fun explainMistake(state: ChessState, played: Move, best: Move, moveNumber: Int): String {
        val type = classifyMistake(state, played, moveNumber)
        val bestSan = ChessEngine.san(state, best)
        return when (type) {
            "Blunder" -> "material is left hanging. Blunder check: scan checks, captures and threats before moving. $bestSan keeps the piece safe."
            "Opening" -> "opening principle missed: develop pieces, control the centre, castle early. $bestSan follows the principle."
            "Endgame" -> "endgame technique: activate the king and rook, push passed pawns, use opposition. $bestSan is the technical move."
            else -> "tactic missed: look for forks, pins, skewers and discovered attacks. $bestSan wins material or mate."
        }
    }

    private fun explainHint(state: ChessState, move: Move): String {
        val piece = ChessEngine.pieceName(kotlin.math.abs(state.board[move.from]))
        val next = ChessEngine.makeMove(state, move)
        return when {
            ChessEngine.isCheckmate(next) -> "checkmate."
            ChessEngine.inCheck(next, next.whiteToMove) -> "$piece gives check and keeps the initiative."
            state.board[move.to] != 0 -> "$piece captures and wins material by force."
            move.promo != 0 -> "promotion decides the game."
            move.flags and 4 != 0 || move.flags and 8 != 0 -> "castle: king safety plus rook activity."
            else -> "$piece improves activity and controls key squares. Deepest engine search."
        }
    }

    private fun analyseGame() {
        if (historyMoves.isEmpty()) {
            reviewView.text = "No moves to analyse yet. Play a game first."
            return
        }
        if (thinking) return
        thinking = true
        reviewView.text = "Analysing every move with deep engine search..."
        refresh()
        val states = historyStates.map { it.copy() }
        val moves = historyMoves.toList()
        val sans = historySans.toList()
        val analyseWhite = userWhite
        val analyseBoth = !vsAi
        executor.execute {
            val sb = StringBuilder()
            var totalLoss = 0
            var analysed = 0
            var bestCount = 0
            var mistakeCount = 0
            var blunderCount = 0
            val newMistakes = mutableListOf<MistakeRecord>()
            for (i in moves.indices) {
                val state = states[i]
                val played = moves[i]
                val isAnalysedSide = analyseBoth || state.whiteToMove == analyseWhite
                val (bestScore, bestMove, _) = ChessEngine.searchTimed(state, 250L, 32, contempt = 10)
                val playedScore = ChessEngine.moveScore(state, played, 4)
                val loss = if (state.whiteToMove) {
                    (bestScore - playedScore).coerceIn(0, 2000)
                } else {
                    (playedScore - bestScore).coerceIn(0, 2000)
                }
                val label = when {
                    loss <= 50 -> "Best"
                    loss <= 200 -> "Mistake"
                    else -> "Blunder"
                }
                val moveNo = i / 2 + 1
                val side = if (state.whiteToMove) "White" else "Black"
                sb.append(moveNo).append(if (state.whiteToMove) ". " else "... ")
                    .append(sans[i]).append("  [").append(side).append("]  ").append(label)
                if (label != "Best" && bestMove != null) {
                    sb.append("  best was ").append(ChessEngine.san(state, bestMove))
                    sb.append(" - ").append(explainMistake(state, played, bestMove, moveNo))
                }
                sb.append("  (loss ").append(loss).append("cp)\n")
                if (isAnalysedSide) {
                    analysed++
                    totalLoss += loss
                    when (label) {
                        "Best" -> bestCount++
                        "Mistake" -> mistakeCount++
                        else -> blunderCount++
                    }
                    if (loss > 100 && bestMove != null) {
                        newMistakes.add(
                            MistakeRecord(
                                ChessEngine.toFen(state), played.uci(), bestMove.uci(),
                                classifyMistake(state, played, moveNo), loss
                            )
                        )
                    }
                }
            }
            val accuracy = if (analysed == 0) 100
            else (100 - (totalLoss / analysed) / 4).coerceIn(0, 100)
            val header = "Accuracy: $accuracy%   Best: $bestCount   Mistakes: $mistakeCount   Blunders: $blunderCount\n" +
                "Mistakes saved: ${newMistakes.size}. Open Puzzles to train them.\n\n"
            handler.post {
                thinking = false
                val hash = sans.hashCode()
                if (hash != reviewedHash) {
                    reviewedHash = hash
                    val all = loadMistakes()
                    all.addAll(newMistakes)
                    saveMistakes(all)
                }
                reviewView.text = header + sb.toString()
                refresh()
            }
        }
    }

    // ---------- Puzzles ----------

    private fun weakestType(): String? {
        val mistakes = loadMistakes()
        if (mistakes.isEmpty()) return null
        return mistakes.groupBy { it.type }.maxByOrNull { it.value.size }?.key
    }

    private fun nextPuzzle() {
        val mistakes = loadMistakes()
        val solvedKeys = prefs.getStringSet("puzzle_solved", emptySet()) ?: emptySet()
        val unsolvedMistakes = mistakes.filter { it.fen !in solvedKeys }
        if (unsolvedMistakes.isNotEmpty()) {
            val m = unsolvedMistakes[Random.nextInt(unsolvedMistakes.size)]
            currentPuzzle = Puzzle(
                "Your Mistake - " + m.type, m.fen, m.bestUci, m.type,
                "You played " + m.playedUci + " and lost " + m.cpLoss + "cp. Find the best move now."
            )
            puzzleFromMistake = true
        } else {
            val weak = weakestType()
            val pool = if (weak != null) {
                Content.puzzles.filter { it.type == weak }.ifEmpty { Content.puzzles }
            } else Content.puzzles
            currentPuzzle = pool[Random.nextInt(pool.size)]
            puzzleFromMistake = false
        }
        val p = currentPuzzle ?: return
        mode = Mode.PUZZLE
        displayState = ChessEngine.fromFen(p.fen)
        whiteBottom = displayState.whiteToMove
        lastMove = null
        hintMove = null
        selectedSquare = -1
        puzzleView.text = p.title + "\nType: " + p.type +
            (if (puzzleFromMistake) "\nFrom your own game." else "") +
            "\n" + p.hint +
            "\nPuzzles solved: " + prefs.getInt("puzzles_solved_count", 0) +
            "   Mistakes recorded: " + mistakes.size +
            (weakestType()?.let { "\nWeakest area: $it" } ?: "")
        refresh()
    }

    private fun puzzleHint() {
        val p = currentPuzzle ?: return
        val move = ChessEngine.legalMoves(displayState).firstOrNull { it.uci() == p.solutionUci }
        if (move != null) {
            hintMove = move
            setStatus("Hint arrow shows the solution move.")
            boardView.invalidate()
        }
    }

    private fun checkPuzzleMove(move: Move) {
        val p = currentPuzzle ?: return
        val state = displayState
        thinking = true
        refresh()
        executor.execute {
            val (bestScore, _) = ChessEngine.search(state, 3)
            val playedScore = ChessEngine.moveScore(state, move, 3)
            val loss = if (state.whiteToMove) bestScore - playedScore else playedScore - bestScore
            val correct = move.uci() == p.solutionUci || loss <= 60
            handler.post {
                thinking = false
                if (correct) {
                    displayState = ChessEngine.makeMove(state, move)
                    lastMove = move
                    hintMove = null
                    val solved = (prefs.getStringSet("puzzle_solved", emptySet()) ?: emptySet()).toMutableSet()
                    solved.add(p.fen)
                    prefs.edit()
                        .putStringSet("puzzle_solved", solved)
                        .putInt("puzzles_solved_count", prefs.getInt("puzzles_solved_count", 0) + 1)
                        .apply()
                    puzzleView.text = "Correct. " + ChessEngine.san(state, move) +
                        " is the best move.\nTap Next Puzzle to continue."
                    setStatus("Puzzle solved.")
                } else {
                    setStatus("Not the best move. Try again. " + p.hint)
                    puzzleView.text = p.title + "\nWrong move. Think about checks, captures and threats, then try again."
                }
                selectedSquare = -1
                refresh()
            }
        }
    }

    private fun backToGame() {
        mode = Mode.PLAY
        displayState = gameState
        if (vsAi) whiteBottom = userWhite
        lastMove = historyMoves.lastOrNull()
        hintMove = null
        selectedSquare = -1
        showTab(Tab.PLAY)
        refresh()
        setStatus(turnText())
        maybeAiMove()
    }

    // ---------- Courses ----------

    private fun buildCourses() {
        coursesLayout.removeAllViews()
        val done = prefs.getStringSet("lessons_done", emptySet()) ?: emptySet()
        var total = 0
        var completed = 0
        Content.courses.forEach { total += it.lessons.size }
        completed = done.size
        val intro = label(
            "Free grandmaster courses. Progress: $completed / $total lessons.\nTap a lesson, read it, then play the move on the board.",
            14f, Color.parseColor("#E8F0FF")
        )
        intro.setPadding(0, 0, 0, dp(10))
        coursesLayout.addView(intro)
        Content.courses.forEachIndexed { ci, course ->
            val title = label(course.title, 17f, Color.parseColor("#C6FF00"), true)
            title.setPadding(0, dp(10), 0, dp(2))
            coursesLayout.addView(title)
            val sub = label(course.subtitle, 12f, Color.parseColor("#8FE388"))
            sub.setPadding(0, 0, 0, dp(6))
            coursesLayout.addView(sub)
            course.lessons.forEachIndexed { li, lesson ->
                val key = "$ci-$li"
                val mark = if (key in done) "DONE  " else ""
                val b = actionButton(mark + lesson.title) { openLesson(ci, li, lesson) }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
                lp.bottomMargin = dp(6)
                b.layoutParams = lp
                b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                coursesLayout.addView(b)
            }
        }
        val back = actionButton("Back To Game", true) { backToGame() }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(10)
        back.layoutParams = lp
        coursesLayout.addView(back)
    }

    private fun openLesson(courseIndex: Int, lessonIndex: Int, lesson: Lesson) {
        mode = Mode.LESSON
        currentLesson = lesson
        currentLessonKey = "$courseIndex-$lessonIndex"
        displayState = ChessEngine.fromFen(lesson.fen)
        whiteBottom = displayState.whiteToMove
        lastMove = null
        hintMove = null
        selectedSquare = -1
        setStatus(lesson.title + ": " + lesson.text)
        refresh()
    }

    private fun checkLessonMove(move: Move) {
        val lesson = currentLesson ?: return
        val state = displayState
        thinking = true
        refresh()
        executor.execute {
            val (bestScore, _) = ChessEngine.search(state, 3)
            val playedScore = ChessEngine.moveScore(state, move, 3)
            val loss = if (state.whiteToMove) bestScore - playedScore else playedScore - bestScore
            val correct = move.uci() == lesson.expectedUci || loss <= 60
            handler.post {
                thinking = false
                if (correct) {
                    displayState = ChessEngine.makeMove(state, move)
                    lastMove = move
                    val done = (prefs.getStringSet("lessons_done", emptySet()) ?: emptySet()).toMutableSet()
                    done.add(currentLessonKey)
                    prefs.edit().putStringSet("lessons_done", done).apply()
                    buildCourses()
                    setStatus("Correct. Lesson complete: " + lesson.title + ". Pick the next lesson below.")
                } else {
                    setStatus("Not the lesson move. " + lesson.text)
                }
                selectedSquare = -1
                refresh()
            }
        }
    }

    // ---------- Custom views ----------

    inner class EvalBarView(context: Context) : View(context) {
        var evalCp: Int = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val frac = (1.0 / (1.0 + exp(-evalCp / 300.0))).toFloat().coerceIn(0.02f, 0.98f)
            paint.color = Color.parseColor("#10131C")
            canvas.drawRoundRect(RectF(0f, 0f, w, h), h / 2, h / 2, paint)
            paint.color = Color.parseColor("#E8F0FF")
            canvas.drawRoundRect(RectF(0f, 0f, w * frac, h), h / 2, h / 2, paint)
            paint.color = Color.parseColor("#C6FF00")
            canvas.drawRect(w / 2 - 1f, 0f, w / 2 + 1f, h, paint)
        }
    }

    inner class BoardView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyphs = mapOf(
            1 to "♟", 2 to "♞", 3 to "♝", 4 to "♜", 5 to "♛", 6 to "♚"
        )

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action == MotionEvent.ACTION_DOWN) {
                val cell = width / 8f
                val col = (event.x / cell).toInt().coerceIn(0, 7)
                val row = (event.y / cell).toInt().coerceIn(0, 7)
                val file = if (whiteBottom) col else 7 - col
                val rank = if (whiteBottom) 7 - row else row
                onSquareTapped(rank * 8 + file)
                return true
            }
            return super.onTouchEvent(event)
        }

        private fun centerOf(square: Int, cell: Float): Pair<Float, Float> {
            val file = square % 8
            val rank = square / 8
            val col = if (whiteBottom) file else 7 - file
            val row = if (whiteBottom) 7 - rank else rank
            return (col + 0.5f) * cell to (row + 0.5f) * cell
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cell = width / 8f
            val state = displayState
            val legalTargets = if (selectedSquare >= 0) {
                ChessEngine.legalMovesFrom(state, selectedSquare).map { it.to }.toSet()
            } else emptySet()
            val checkSquare = if (ChessEngine.inCheck(state, state.whiteToMove)) {
                ChessEngine.kingSquare(state, state.whiteToMove)
            } else -1

            for (row in 0..7) {
                for (col in 0..7) {
                    val file = if (whiteBottom) col else 7 - col
                    val rank = if (whiteBottom) 7 - row else row
                    val square = rank * 8 + file
                    val light = (file + rank) % 2 == 1
                    paint.style = Paint.Style.FILL
                    paint.color = when {
                        square == checkSquare -> Color.parseColor("#E53935")
                        square == selectedSquare -> Color.parseColor("#C6FF00")
                        lastMove != null && (square == lastMove!!.from || square == lastMove!!.to) ->
                            if (light) Color.parseColor("#D8E98A") else Color.parseColor("#8FA84B")
                        light -> Color.parseColor("#C9D4EC")
                        else -> Color.parseColor("#3A4A73")
                    }
                    canvas.drawRect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell, paint)

                    // Coordinates
                    paint.textSize = cell * 0.18f
                    paint.typeface = Typeface.DEFAULT_BOLD
                    if (col == 0) {
                        paint.color = if (light) Color.parseColor("#3A4A73") else Color.parseColor("#C9D4EC")
                        canvas.drawText((rank + 1).toString(), col * cell + dp(3), row * cell + cell * 0.24f, paint)
                    }
                    if (row == 7) {
                        paint.color = if (light) Color.parseColor("#3A4A73") else Color.parseColor("#C9D4EC")
                        val letter = "abcdefgh"[file].toString()
                        canvas.drawText(letter, (col + 1) * cell - cell * 0.22f, (row + 1) * cell - dp(3), paint)
                    }

                    // Legal move dots
                    if (square in legalTargets) {
                        paint.color = Color.argb(170, 20, 90, 40)
                        if (state.board[square] != 0) {
                            paint.style = Paint.Style.STROKE
                            paint.strokeWidth = cell * 0.07f
                            canvas.drawCircle((col + 0.5f) * cell, (row + 0.5f) * cell, cell * 0.44f, paint)
                            paint.style = Paint.Style.FILL
                        } else {
                            canvas.drawCircle((col + 0.5f) * cell, (row + 0.5f) * cell, cell * 0.14f, paint)
                        }
                    }
                }
            }

            // Pieces
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = cell * 0.78f
            paint.typeface = Typeface.DEFAULT
            for (square in 0..63) {
                val piece = state.board[square]
                if (piece == 0) continue
                val (cx, cy) = centerOf(square, cell)
                val glyph = glyphs[abs(piece)] ?: continue
                val baseline = cy + cell * 0.28f
                // Outline
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = cell * 0.045f
                paint.color = if (piece > 0) Color.parseColor("#10131C") else Color.parseColor("#E8F0FF")
                canvas.drawText(glyph, cx, baseline, paint)
                // Fill
                paint.style = Paint.Style.FILL
                paint.color = if (piece > 0) Color.WHITE else Color.parseColor("#10131C")
                canvas.drawText(glyph, cx, baseline, paint)
            }
            paint.textAlign = Paint.Align.LEFT

            // Hint arrow
            val hint = hintMove
            if (hint != null) {
                val (x1, y1) = centerOf(hint.from, cell)
                val (x2, y2) = centerOf(hint.to, cell)
                paint.color = Color.argb(220, 0, 229, 255)
                paint.strokeWidth = cell * 0.13f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(x1, y1, x2, y2, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(x2, y2, cell * 0.17f, paint)
                canvas.drawCircle(x1, y1, cell * 0.11f, paint)
            }

            // Border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2).toFloat()
            paint.color = Color.parseColor("#00E5FF")
            canvas.drawRect(1f, 1f, width - 1f, height - 1f, paint)
            paint.style = Paint.Style.FILL
        }
    }
}
