package com.zen.chess

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.graphics.pdf.PdfDocument
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

class MainActivity : Activity() {

    private enum class Mode { PLAY, PUZZLE, LESSON, ANALYSIS }
    private enum class Tab { PLAY, REVIEW, PUZZLES, COURSES }
    // v4: separate clear pages. Board is shown only on pages that need it.
    private enum class Page { HOME, TRAIN, PLAY, ANALYSE, LEARN, LESSON, TECHNIQUES, PUZZLES, REVIEW, CHESSCOM, STATS, PROFILE, PERFORMANCE }
    private enum class PuzzleKind { NORMAL, BLUNDER, ENDGAME, RUSH, ADVANTAGE }

    private val prefs by lazy { getSharedPreferences("zen_chess", Context.MODE_PRIVATE) }
    private val executor = Executors.newSingleThreadExecutor()
    // v6: puzzles run on their OWN thread so they stay playable while batch analysis uses the engine thread.
    private val puzzleExecutor = Executors.newSingleThreadExecutor()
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

    // Review replay
    private data class ReviewEntry(
        val moveNumber: Int,
        val whiteMoved: Boolean,
        val san: String,
        val bestSan: String,
        val label: String,
        val symbol: String,
        val loss: Int,
        val stateBefore: ChessState,
        val stateAfter: ChessState,
        val played: Move,
        val best: Move?,
        val explanation: String,
        var plan: String? = null
    )
    private var reviewEntries: List<ReviewEntry> = emptyList()
    private var reviewIndex: Int = -1
    private var reviewReplayActive: Boolean = false
    private var reviewAutoPlaying: Boolean = false
    private var reviewAutoToken: Int = 0
    private val reviewMoveButtons = mutableListOf<Button>()

    // Settings
    private var vsAi: Boolean = true
    private var level: Int = 3
    private var userWhite: Boolean = true
    private var whiteBottom: Boolean = true
    private var thinking: Boolean = false
    private var manualOverride: Boolean = false

    private var mode: Mode = Mode.PLAY
    private var tab: Tab = Tab.PLAY
    private var page: Page = Page.HOME
    @Volatile private var batchCancelled: Boolean = false
    private var batchRunning: Boolean = false
    @Volatile private var statsCancelled: Boolean = false
    private var statsRunning: Boolean = false
    private var lastReportText: String = ""
    // v10 Studies / Training Library state
    private var studySearch: String = ""
    private var studyCategory: String = "All"

    // Puzzle / lesson
    private var currentPuzzle: Puzzle? = null
    private var puzzleFromMistake: Boolean = false
    private var puzzleKind: PuzzleKind = PuzzleKind.NORMAL
    private var puzzleStage: Int = 0
    private var puzzleTargetMoves: Int = 3
    private var puzzleRating: Int = 1500
    private val puzzlePlayedSans = mutableListOf<String>()
    private var puzzleBusy: Boolean = false
    private var puzzleSolvedCurrent: Boolean = false
    private var rushEndAt: Long = 0L
    private var rushScore: Int = 0
    private val spotQueue = ArrayDeque<Puzzle>()
    private var currentLesson: Lesson? = null
    private var currentLessonKey: String = ""
    private var currentCourseIndex: Int = 0
    private var currentLessonIndex: Int = 0
    private val analysisHistory = mutableListOf<ChessState>()

    // Views
    private lateinit var boardView: BoardView
    private lateinit var evalBar: EvalBarView
    private lateinit var statusView: TextView
    private lateinit var turnView: TextView
    private lateinit var moveListView: TextView
    private lateinit var reviewView: TextView
    private lateinit var reviewDetailView: TextView
    private lateinit var replayRow: LinearLayout
    private lateinit var replayAutoRow: LinearLayout
    private lateinit var reviewPrevButton: Button
    private lateinit var reviewNextButton: Button
    private lateinit var reviewAutoButton: Button
    private lateinit var reviewMoveListLayout: LinearLayout
    private lateinit var puzzleView: TextView
    private lateinit var coursesLayout: LinearLayout
    private lateinit var playPanel: LinearLayout
    private lateinit var reviewPanel: LinearLayout
    private lateinit var puzzlePanel: LinearLayout
    private lateinit var coursesPanel: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var boardSection: LinearLayout
    private lateinit var controlsSection: LinearLayout
    private lateinit var pageTitleView: TextView
    private lateinit var pageHelpView: TextView
    private lateinit var homePanel: LinearLayout
    private lateinit var homeLayout: LinearLayout
    private lateinit var lessonPanel: LinearLayout
    private lateinit var lessonLayout: LinearLayout
    private lateinit var techniquesPanel: LinearLayout
    private lateinit var techniquesLayout: LinearLayout
    private lateinit var chessComPanel: LinearLayout
    private lateinit var chessComLayout: LinearLayout
    private lateinit var chessComUserEdit: EditText
    // v11: selectable latest-100 range (1 = most recent game)
    private lateinit var rangeStartBar: SeekBar
    private lateinit var rangeEndBar: SeekBar
    private lateinit var rangeLabel: TextView
    private lateinit var analyseRangeButton: Button
    private var mistakeAnimToken: Int = 0
    private lateinit var batchProgress: ProgressBar
    private lateinit var batchStatusView: TextView
    // v5.1: live progressive batch report (updated after every game)
    private var liveSummaryView: TextView? = null
    private var liveGamesLayout: LinearLayout? = null
    private lateinit var profilePanel: LinearLayout
    private lateinit var profileLayout: LinearLayout
    private lateinit var trainPanel: LinearLayout
    private lateinit var trainLayout: LinearLayout
    private lateinit var analysePanel: LinearLayout
    private lateinit var analyseLayout: LinearLayout
    private lateinit var performancePanel: LinearLayout
    private lateinit var performanceLayout: LinearLayout
    private lateinit var statsPanel: LinearLayout
    private lateinit var statsLayout: LinearLayout
    private lateinit var statsUserEdit: EditText
    private lateinit var statsStatusView: TextView
    private lateinit var statsProgress: ProgressBar
    private val navButtons = mutableMapOf<Page, Button>()
    private var pendingBottomNav: LinearLayout? = null
    private lateinit var modeButton: Button
    private lateinit var levelButton: Button
    private lateinit var colorButton: Button

    private val levelNames = arrayOf("Beginner 500", "Casual 1000", "Club 1500", "Expert 2000", "Grandmaster 2400+")
    // Engine v2: iterative deepening time budget per level (ms). Top level thinks 2.5s.
    private val levelTimeMs = longArrayOf(150, 400, 900, 1800, 4000)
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
        puzzleExecutor.shutdownNow()
        super.onDestroy()
    }

    // ---------- UI construction ----------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    // v9 glass: translucent gradient fill + soft translucent stroke over the
    // gradient backdrop = layered glass look (Android Views alpha, no blur API).
    // Alpha stays high enough for text readability.
    private fun glass(fill: Int, stroke: Int, radius: Float = 18f): GradientDrawable {
        fun withAlpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
        val d = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(withAlpha(fill, 205), withAlpha(fill, 165), withAlpha(fill, 190))
        )
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(radius.toInt()).toFloat()
        d.setStroke(dp(1), withAlpha(stroke, 190))
        return d
    }

    private fun backdrop(): GradientDrawable {
        val d = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#07111F"), Color.parseColor("#0A2A2E"),
                Color.parseColor("#0B1F3A"), Color.parseColor("#1A2A12")
            )
        )
        d.shape = GradientDrawable.RECTANGLE
        return d
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        t.setLineSpacing(0f, 1.18f)
        t.includeFontPadding = false
        return t
    }

    private fun actionButton(text: String, accent: Boolean = false, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = text
        b.textSize = 13.5f
        b.isAllCaps = false
        b.letterSpacing = 0.02f
        b.elevation = dp(3).toFloat()
        b.setTextColor(if (accent) Color.parseColor("#07111F") else Color.parseColor("#F3F6FB"))
        b.background = if (accent) {
            val d = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#E3B341"))
            )
            d.cornerRadius = dp(16).toFloat()
            d
        } else glass(Color.parseColor("#132A45"), Color.parseColor("#2A4E73"), 14f)
        b.setPadding(dp(12), dp(10), dp(12), dp(10))
        b.setOnClickListener {
            b.animate().scaleX(0.97f).scaleY(0.97f).setDuration(70).withEndAction {
                b.animate().scaleX(1f).scaleY(1f).setDuration(110).start()
            }.start()
            onClick()
        }
        return b
    }

    private fun buildUi() {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = backdrop()
        root.setPadding(dp(12), dp(10), dp(12), dp(12))

        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val title = label("ZEN CHESS", 26f, Color.WHITE, true)
        title.letterSpacing = 0.12f
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sub = label("♞ Learn • Play • Improve", 11f, Color.parseColor("#6EE7B7"))
        header.addView(sub)
        root.addView(header)
        val headerLine = View(this)
        headerLine.setBackgroundColor(Color.parseColor("#E3B341"))
        val hlLp = LinearLayout.LayoutParams(dp(56), dp(3))
        hlLp.topMargin = dp(6); hlLp.bottomMargin = dp(4)
        headerLine.layoutParams = hlLp
        root.addView(headerLine)

        // v6: modern coach layout. Bottom navigation is added after the scroll area below.
        // v9 unique pages: each bottom-nav page has ONE purpose and its own
        // options. Home=coach info, Train=puzzles only, Learn=courses only,
        // Play=game only, Analyse=review/batch/stats entry, Profile=record only.
        val navItems = listOf(
            Page.HOME to "⌂\nHome", Page.TRAIN to "♟\nTrain", Page.LEARN to "♝\nLearn",
            Page.PLAY to "♞\nPlay", Page.ANALYSE to "★\nAnalyse", Page.PROFILE to "♔\nProfile"
        )
        val bottomNav = LinearLayout(this)
        bottomNav.orientation = LinearLayout.HORIZONTAL
        bottomNav.background = glass(Color.parseColor("#0B1A2C"), Color.parseColor("#23405F"), 0f)
        bottomNav.setPadding(dp(6), dp(6), dp(6), dp(8))
        for ((pg, text) in navItems) {
            val b = actionButton(text) { showPage(pg) }
            b.textSize = 11f
            b.setPadding(dp(2), dp(8), dp(2), dp(8))
            navButtons[pg] = b
            bottomNav.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        // Stash for assembly at the end of buildUi (root is inside a ScrollView).
        pendingBottomNav = bottomNav

        pageTitleView = label("", 21f, Color.parseColor("#E3B341"), true)
        pageTitleView.setPadding(0, dp(6), 0, 0)
        root.addView(pageTitleView)
        pageHelpView = label("", 13f, Color.parseColor("#6EE7B7"))
        pageHelpView.setPadding(0, dp(2), 0, dp(8))
        root.addView(pageHelpView)

        boardSection = LinearLayout(this)
        boardSection.orientation = LinearLayout.VERTICAL
        turnView = label("", 15f, Color.parseColor("#E3B341"), true)
        turnView.setPadding(0, dp(6), 0, dp(2))
        boardSection.addView(turnView)

        statusView = label("", 13f, Color.parseColor("#A8B8CC"))
        boardSection.addView(statusView)

        evalBar = EvalBarView(this)
        val evalParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14))
        evalParams.topMargin = dp(8)
        evalParams.bottomMargin = dp(8)
        boardSection.addView(evalBar, evalParams)

        boardView = BoardView(this)
        val screenW = resources.displayMetrics.widthPixels
        val boardSize = screenW - dp(24)
        boardView.layoutParams = LinearLayout.LayoutParams(boardSize, boardSize)
        boardSection.addView(boardView)

        // Review replay controls, directly under the board
        replayRow = LinearLayout(this)
        replayRow.orientation = LinearLayout.HORIZONTAL
        replayRow.setPadding(0, dp(10), 0, 0)
        replayRow.visibility = View.GONE
        reviewPrevButton = actionButton("◀ Prev") { showReviewReplay(reviewIndex - 1) }
        replayRow.addView(reviewPrevButton,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reviewNextButton = actionButton("Next ▶") { showReviewReplay(reviewIndex + 1) }
        replayRow.addView(reviewNextButton,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        replayRow.addView(actionButton("10-Step Plan", true) { showReviewPlan() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f))
        replayRow.addView(actionButton("Exit Replay") { exitReviewReplay() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f))
        boardSection.addView(replayRow)
        // v8: full-review transport: start / auto-play / end
        replayAutoRow = LinearLayout(this)
        replayAutoRow.orientation = LinearLayout.HORIZONTAL
        replayAutoRow.setPadding(0, dp(8), 0, 0)
        replayAutoRow.visibility = View.GONE
        replayAutoRow.addView(actionButton("⏮ Start") { showReviewReplay(0) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reviewAutoButton = actionButton("▶ Auto-play") { toggleReviewAutoPlay() }
        replayAutoRow.addView(reviewAutoButton,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f))
        replayAutoRow.addView(actionButton("End ⏭") {
            if (reviewEntries.isNotEmpty()) showReviewReplay(reviewEntries.lastIndex)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        boardSection.addView(replayAutoRow)
        root.addView(boardSection)

        controlsSection = LinearLayout(this)
        controlsSection.orientation = LinearLayout.VERTICAL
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
        controlsSection.addView(row1)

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
        controlsSection.addView(row2)
        root.addView(controlsSection)

        // (v4: old tab row replaced by top page navigation)

        // Panels
        playPanel = panel()
        moveListView = label("No moves yet.", 14f, Color.parseColor("#F3F6FB"))
        moveListView.typeface = Typeface.MONOSPACE
        playPanel.addView(moveListView)
        root.addView(playPanel)

        reviewPanel = panel()
        val reviewButtons = LinearLayout(this)
        reviewButtons.orientation = LinearLayout.HORIZONTAL
        reviewButtons.addView(actionButton("Analyse Game", true) { analyseGame() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reviewPanel.addView(reviewButtons)
        val importButtons = LinearLayout(this)
        importButtons.orientation = LinearLayout.HORIZONTAL
        importButtons.setPadding(0, dp(8), 0, 0)
        importButtons.addView(actionButton("Import PGN") { importPgnPopup() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        importButtons.addView(actionButton("Import FEN") { importFenPopup() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        reviewPanel.addView(importButtons)
        reviewDetailView = label(
            "SELECT A GAME FIRST: tap Analyse Game for your finished game, or Import PGN / Import FEN. " +
                "After analysis this page automatically opens the full review: board, tappable move list and replay. " +
                "After analysis, replay the game move by move: Prev / Next under the board, " +
                "symbol on the played piece (Brilliant !!, Excellent !, Best ★, Good ✓, " +
                "Inaccuracy ?!, Mistake ?, Blunder ??), teal arrow shows the best move, " +
                "and 10-Step Plan shows the engine line up to 10 moves ahead.",
            14f, Color.parseColor("#E3B341")
        )
        reviewDetailView.setPadding(0, dp(10), 0, 0)
        reviewPanel.addView(reviewDetailView)
        val moveListTitle = label("Full move list — tap any move to jump there:", 14f,
            Color.parseColor("#E3B341"), true)
        moveListTitle.setPadding(0, dp(12), 0, dp(6))
        reviewPanel.addView(moveListTitle)
        reviewMoveListLayout = LinearLayout(this)
        reviewMoveListLayout.orientation = LinearLayout.VERTICAL
        reviewPanel.addView(reviewMoveListLayout)
        reviewView = label("Finish or resign a game, then analyse. Or import a game: paste PGN, load a FEN position, or fetch your Chess.com games with username only (password never needed). Every move is classified Best, Mistake or Blunder with the engine best move. Mistakes are saved and become your puzzles.", 14f, Color.parseColor("#F3F6FB"))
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
        puzzlePanel.addView(puzzleButtons)
        val puzzleButtons2 = LinearLayout(this)
        puzzleButtons2.orientation = LinearLayout.HORIZONTAL
        puzzleButtons2.setPadding(0, dp(8), 0, 0)
        puzzleButtons2.addView(actionButton("Retry Puzzle") { retryPuzzle() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        puzzlePanel.addView(puzzleButtons2)
        puzzleView = label("Puzzles come first from your own recorded mistakes, then from your weakest type.", 14f, Color.parseColor("#F3F6FB"))
        puzzleView.setPadding(0, dp(8), 0, 0)
        puzzlePanel.addView(puzzleView)
        root.addView(puzzlePanel)

        coursesPanel = panel()
        coursesLayout = LinearLayout(this)
        coursesLayout.orientation = LinearLayout.VERTICAL
        coursesPanel.addView(coursesLayout)
        root.addView(coursesPanel)

        homePanel = panel()
        homeLayout = LinearLayout(this); homeLayout.orientation = LinearLayout.VERTICAL
        homePanel.addView(homeLayout); root.addView(homePanel)

        lessonPanel = panel()
        lessonLayout = LinearLayout(this); lessonLayout.orientation = LinearLayout.VERTICAL
        lessonPanel.addView(lessonLayout); root.addView(lessonPanel)

        techniquesPanel = panel()
        techniquesLayout = LinearLayout(this); techniquesLayout.orientation = LinearLayout.VERTICAL
        techniquesPanel.addView(techniquesLayout); root.addView(techniquesPanel)

        chessComPanel = panel()
        val ccInfo = label(
            "Enter your Chess.com username once. Password is NEVER needed.\n" +
                "Select a range of your latest 100 games below (1 = most recent, e.g. 1-20 or 21-50), then tap Analyse: only that range is analysed automatically. Smaller range = much faster. Cancel gives a partial report. " +
                "Each game's report appears below as soon as that game finishes - game 1, then 2, then 3 - with a live running summary. " +
                "Tap any finished game to review it while the rest keep analysing in the background.",
            14f, Color.parseColor("#F3F6FB"))
        ccInfo.setPadding(0, 0, 0, dp(10)); chessComPanel.addView(ccInfo)
        chessComUserEdit = editBox("Chess.com username", prefs.getString("chesscom_username", "") ?: "", 1)
        chessComPanel.addView(chessComUserEdit)
        // v11: SELECT which games of latest 100 to analyse (1 = most recent).
        rangeLabel = label("", 15f, Color.parseColor("#E3B341"), true)
        rangeLabel.setPadding(0, dp(12), 0, dp(2)); chessComPanel.addView(rangeLabel)
        chessComPanel.addView(label("Game 1 = most recent. Drag sliders or tap a preset:", 13f, Color.parseColor("#A8B8CC")))
        rangeStartBar = SeekBar(this); rangeStartBar.max = 99
        rangeStartBar.progress = (prefs.getInt("analyse_range_start", 1) - 1).coerceIn(0, 99)
        chessComPanel.addView(label("From game:", 13f, Color.parseColor("#F3F6FB")))
        chessComPanel.addView(rangeStartBar)
        rangeEndBar = SeekBar(this); rangeEndBar.max = 99
        rangeEndBar.progress = (prefs.getInt("analyse_range_end", 100) - 1).coerceIn(0, 99)
        chessComPanel.addView(label("To game:", 13f, Color.parseColor("#F3F6FB")))
        chessComPanel.addView(rangeEndBar)
        val presetRow = LinearLayout(this); presetRow.orientation = LinearLayout.HORIZONTAL
        presetRow.setPadding(0, dp(6), 0, 0)
        for ((txt, a, b) in listOf(Triple("1-20",1,20), Triple("21-50",21,50), Triple("51-100",51,100), Triple("1-100",1,100))) {
            presetRow.addView(actionButton(txt) { setAnalyseRange(a, b) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        chessComPanel.addView(presetRow)
        val rangeListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) syncAnalyseRange(bar === rangeStartBar)
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        }
        rangeStartBar.setOnSeekBarChangeListener(rangeListener)
        rangeEndBar.setOnSeekBarChangeListener(rangeListener)
        val ccRow = LinearLayout(this); ccRow.orientation = LinearLayout.HORIZONTAL
        ccRow.setPadding(0, dp(10), 0, 0)
        analyseRangeButton = actionButton("Analyse Games", true) {
            fetchChessComGames(chessComUserEdit.text.toString().trim())
        }
        ccRow.addView(analyseRangeButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f))
        syncAnalyseRange(true)
        ccRow.addView(actionButton("Cancel") {
            batchCancelled = true
            batchStatusView.text = "Cancelling after current game... Finished game reports below are kept."
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        chessComPanel.addView(ccRow)
        batchProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        batchProgress.max = 100; batchProgress.progress = 0
        val bpLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(16))
        bpLp.topMargin = dp(12); batchProgress.layoutParams = bpLp
        chessComPanel.addView(batchProgress)
        batchStatusView = label("No batch analysis yet. Your report will appear here.", 14f, Color.parseColor("#E3B341"))
        batchStatusView.setPadding(0, dp(8), 0, dp(4)); chessComPanel.addView(batchStatusView)
        val pdfBtn = actionButton("Generate My Improvement PDF", true) { generatePersonalPdf() }
        val pdfLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        pdfLp.topMargin = dp(6); pdfLp.bottomMargin = dp(10); pdfBtn.layoutParams = pdfLp
        chessComPanel.addView(pdfBtn)
        chessComLayout = LinearLayout(this); chessComLayout.orientation = LinearLayout.VERTICAL
        chessComPanel.addView(chessComLayout); root.addView(chessComPanel)

        profilePanel = panel()
        profileLayout = LinearLayout(this); profileLayout.orientation = LinearLayout.VERTICAL
        profilePanel.addView(profileLayout); root.addView(profilePanel)

        statsPanel = panel()
        val statsInfo = label(
            "All-time stats from your FIRST Chess.com game to today. Username only, password is NEVER needed.\n" +
                "Refresh fetches every archive month (metadata only, fast) plus your ratings. " +
                "Accuracy, blunders and phase weakness come from the latest-100 engine batch analysis.",
            14f, Color.parseColor("#F3F6FB"))
        statsInfo.setPadding(0, 0, 0, dp(10)); statsPanel.addView(statsInfo)
        // v8: username is entered once, on the Chess.com batch page only.
        statsUserEdit = editBox("Chess.com username (saved)", prefs.getString("chesscom_username", "") ?: "", 1)
        statsUserEdit.isEnabled = false
        statsUserEdit.alpha = 0.75f
        statsPanel.addView(statsUserEdit)
        val statsRow = LinearLayout(this); statsRow.orientation = LinearLayout.HORIZONTAL
        statsRow.setPadding(0, dp(10), 0, 0)
        statsRow.addView(actionButton("Refresh All-Time Stats", true) {
            fetchAllStats(statsUserEdit.text.toString().trim())
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f))
        statsRow.addView(actionButton("Cancel") {
            statsCancelled = true
            statsStatusView.text = "Cancelling after current month..."
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        statsPanel.addView(statsRow)
        statsProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        statsProgress.max = 100; statsProgress.progress = 0
        val spLp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(16))
        spLp.topMargin = dp(12); statsProgress.layoutParams = spLp
        statsPanel.addView(statsProgress)
        statsStatusView = label("", 14f, Color.parseColor("#E3B341"))
        statsStatusView.setPadding(0, dp(8), 0, dp(4)); statsPanel.addView(statsStatusView)
        statsLayout = LinearLayout(this); statsLayout.orientation = LinearLayout.VERTICAL
        statsPanel.addView(statsLayout); root.addView(statsPanel)

        trainPanel = panel()
        trainLayout = LinearLayout(this); trainLayout.orientation = LinearLayout.VERTICAL
        trainPanel.addView(trainLayout); root.addView(trainPanel)

        analysePanel = panel()
        analyseLayout = LinearLayout(this); analyseLayout.orientation = LinearLayout.VERTICAL
        analysePanel.addView(analyseLayout); root.addView(analysePanel)

        performancePanel = panel()
        performanceLayout = LinearLayout(this); performanceLayout.orientation = LinearLayout.VERTICAL
        performancePanel.addView(performanceLayout); root.addView(performancePanel)

        scrollView = ScrollView(this)
        scrollView.addView(root)
        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.background = backdrop()
        outer.addView(scrollView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        pendingBottomNav?.let { outer.addView(it) }
        setContentView(outer)

        updateSettingButtons()
        buildCourses()
        buildTechniques()
        buildHome()
        buildProfile()
        showPage(Page.HOME)
    }

    private fun panel(): LinearLayout {
        val p = LinearLayout(this)
        p.orientation = LinearLayout.VERTICAL
        p.background = glass(Color.parseColor("#0B1A2C"), Color.parseColor("#23405F"))
        p.setPadding(dp(16), dp(16), dp(16), dp(16))
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(16)
        p.layoutParams = lp
        return p
    }

    private fun showTab(t: Tab) {
        tab = t
        showPage(when (t) {
            Tab.PLAY -> Page.PLAY
            Tab.REVIEW -> Page.REVIEW
            Tab.PUZZLES -> Page.PUZZLES
            Tab.COURSES -> Page.LEARN
        })
    }

    // ---------- v4 separate pages ----------
    private fun showPage(pg: Page) {
        page = pg
        // v9: Analyse/Review before analysis shows clear game selection only -
        // no confusing new-game board. Board appears on Review only when a
        // finished analysis replay is active.
        val boardPages = setOf(Page.PLAY, Page.LESSON, Page.PUZZLES)
        boardSection.visibility = if (pg in boardPages ||
            (pg == Page.REVIEW && reviewReplayActive)) View.VISIBLE else View.GONE
        controlsSection.visibility = if (pg == Page.PLAY) View.VISIBLE else View.GONE
        homePanel.visibility = if (pg == Page.HOME) View.VISIBLE else View.GONE
        playPanel.visibility = if (pg == Page.PLAY) View.VISIBLE else View.GONE
        lessonPanel.visibility = if (pg == Page.LESSON) View.VISIBLE else View.GONE
        coursesPanel.visibility = if (pg == Page.LEARN) View.VISIBLE else View.GONE
        techniquesPanel.visibility = if (pg == Page.TECHNIQUES) View.VISIBLE else View.GONE
        puzzlePanel.visibility = if (pg == Page.PUZZLES) View.VISIBLE else View.GONE
        reviewPanel.visibility = if (pg == Page.REVIEW) View.VISIBLE else View.GONE
        chessComPanel.visibility = if (pg == Page.CHESSCOM) View.VISIBLE else View.GONE
        profilePanel.visibility = if (pg == Page.PROFILE) View.VISIBLE else View.GONE
        statsPanel.visibility = if (pg == Page.STATS) View.VISIBLE else View.GONE
        trainPanel.visibility = if (pg == Page.TRAIN) View.VISIBLE else View.GONE
        analysePanel.visibility = if (pg == Page.ANALYSE) View.VISIBLE else View.GONE
        performancePanel.visibility = if (pg == Page.PERFORMANCE) View.VISIBLE else View.GONE
        val (title, help) = when (pg) {
            Page.HOME -> "⌂ Home: Coach Summary" to "Information only. Every action lives on its own page below."
            Page.TRAIN -> "♟ Train: Puzzles Only" to "Long puzzles from your own games only. Courses live in Learn, games in Play, analysis in Analyse."
            Page.ANALYSE -> "★ Analyse" to "Game review, Chess.com batch analysis, all-time stats, openings, opponent scouting and your AI coach summary."
            Page.PLAY -> "♞ Play" to "Play vs AI or 2 players. Hint = best move. Undo takes back the AI move so you can play it yourself."
            Page.LEARN -> "📚 Studies: Training Library" to "Structured studies grouped by opening, middlegame, endgame, positional play, master games and more. Search modules, bookmark courses, save your own mistake studies."
            Page.LESSON -> "♝ Lesson" to "Read each section, then play the lesson move on the board above."
            Page.TECHNIQUES -> "♜ Techniques & Knowledge" to "Grandmaster course chapters, clear and readable. Tap a chapter."
            Page.PUZZLES -> "♟ Puzzles" to "First from your own mistakes, then your weakest type. Find the best move."
            Page.REVIEW -> "★ Game Review: Select A Game" to "Select a game below: analyse your finished game, import PGN/FEN, or pick a Chess.com game in Analyse. The board appears only after analysis, with the full move list and replay."
            Page.CHESSCOM -> "♚ Chess.com Batch Analysis" to "Username only, no password. All latest games analysed automatically."
            Page.STATS -> "📊 All-Time Stats" to "Better than Chess.com stats: ratings, trends, colour, openings, streaks and insights from ALL your games."
            Page.PROFILE -> "♔ Profile: Record Only" to "Your record and progress only. No actions are duplicated here."
            Page.PERFORMANCE -> "📊 Performance Comparison" to "Six aspects from your analysed games: Opening, Tactics, Ending, Advantage Conversion, Resourcefulness, Time Management. Peer scores are an estimate from your rating range, not measured peer data."
        }
        pageTitleView.text = title
        pageHelpView.text = help
        for ((navPage, btn) in navButtons) {
            val active = navPage == pg ||
                (navPage == Page.TRAIN && pg == Page.PUZZLES) ||
                (navPage == Page.LEARN && pg in setOf(Page.LESSON, Page.TECHNIQUES)) ||
                (navPage == Page.ANALYSE && pg in setOf(Page.REVIEW, Page.CHESSCOM, Page.STATS, Page.PERFORMANCE))
            btn.background = if (active) {
                val d = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#E3B341")))
                d.cornerRadius = dp(16).toFloat(); d
            } else glass(Color.parseColor("#132A45"), Color.parseColor("#2A4E73"), 14f)
            btn.setTextColor(if (active) Color.parseColor("#07111F") else Color.parseColor("#F3F6FB"))
        }
        when (pg) {
            Page.HOME -> buildHome()
            Page.PROFILE -> buildProfile()
            Page.LEARN -> buildCourses()
            Page.STATS -> buildStats()
            Page.PUZZLES -> if (!puzzlesUnlocked()) {
                puzzleView.text = "🔒 Analyse a game first.\n\n" +
                    "Puzzles unlock after your first analysed game and are built from your own mistakes and missed tactics."
                setStatus("🔒 Puzzles locked. Analyse a game first.")
            } else if (mode != Mode.PUZZLE) nextPuzzle()
            Page.TRAIN -> buildTrain()
            Page.ANALYSE -> buildAnalyse()
            Page.PERFORMANCE -> buildPerformance()
            else -> {}
        }
        scrollToTop()
        if (::scrollView.isInitialized) {
            scrollView.alpha = 0.35f; scrollView.translationY = dp(8).toFloat()
            scrollView.animate().alpha(1f).translationY(0f).setDuration(200).start()
        }
    }

    private fun cardBox(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = glass(Color.parseColor("#10233B"), Color.parseColor("#2A4E73"), 20f)
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        c.elevation = dp(4).toFloat()
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.bottomMargin = dp(10); c.layoutParams = lp
        return c
    }

    private fun addCard(parent: LinearLayout, title: String, body: String, buttonText: String? = null, onClick: (() -> Unit)? = null) {
        val c = cardBox()
        c.addView(label(title, 17f, Color.parseColor("#E3B341"), true))
        if (body.isNotEmpty()) {
            val b = label(body, 14f, Color.parseColor("#F3F6FB"))
            b.setLineSpacing(0f, 1.2f); b.setPadding(0, dp(6), 0, 0); c.addView(b)
        }
        val click = onClick
        if (buttonText != null && click != null) {
            val btn = actionButton(buttonText, true, click)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(10); btn.layoutParams = lp; c.addView(btn)
        }
        if (click != null) c.setOnClickListener { click() }
        c.alpha = 0f; c.translationY = dp(10).toFloat()
        parent.addView(c)
        c.animate().alpha(1f).translationY(0f).setDuration(220).start()
    }

    private fun barText(done: Int, total: Int): String {
        if (total <= 0) return "░░░░░░░░░░ 0%"
        val filled = (done * 10 / total).coerceIn(0, 10)
        return "█".repeat(filled) + "░".repeat(10 - filled) + "  $done/$total"
    }

    private fun totalLessons(): Int = Content.courses.sumOf { it.lessons.size }
    private fun lessonsDone(): Int = (prefs.getStringSet("lessons_done", emptySet()) ?: emptySet()).size

    private fun buildHome() {
        if (!::homeLayout.isInitialized) return
        homeLayout.removeAllViews()
        // Coach header card with accuracy ring (real analysed data; lessons if none yet).
        val analysedHome = parseAnalysedStats(prefs.getString("stats_analysed_json", "") ?: "")
        val ringPct = if (analysedHome.isNotEmpty())
            analysedHome.sumOf { it.accuracy } / analysedHome.size
        else if (totalLessons() > 0) lessonsDone() * 100 / totalLessons() else 0
        val coachCard = cardBox()
        val coachRow = LinearLayout(this); coachRow.orientation = LinearLayout.HORIZONTAL
        coachRow.gravity = Gravity.CENTER_VERTICAL
        val ring = RingView(this, ringPct,
            if (analysedHome.isNotEmpty()) "accuracy" else "lessons")
        coachRow.addView(ring, LinearLayout.LayoutParams(dp(92), dp(92)))
        val coachText = label(
            "🧠 Your Coach\n" +
                (if (analysedHome.isNotEmpty())
                    "Accuracy ${ringPct}% over ${analysedHome.size} analysed games.\n"
                else "Analyse your Chess.com games to unlock your accuracy ring.\n") +
                (weakestType()?.let { "Biggest leak: $it. Train it today." }
                    ?: "No recorded mistakes yet. Review a game to start.") +
                "\nPuzzles solved: " + prefs.getInt("puzzles_solved_count", 0) +
                "   Lessons: " + lessonsDone() + "/" + totalLessons(),
            14f, Color.parseColor("#F3F6FB"))
        coachText.setPadding(dp(12), 0, 0, 0)
        coachRow.addView(coachText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        coachCard.addView(coachRow)
        // v8 duplicate audit: Home is information only. Puzzle entry lives
        // only in Train; analysis entry only in Analyse; record only in Profile.
        val homeNote = label(
            if (puzzlesUnlocked())
                "Puzzles are unlocked. Train tab is the one place for puzzles."
            else
                "🔒 Puzzles locked. Analyse exactly one completed game (Analyse tab) to unlock them.",
            13f, Color.parseColor("#E3B341"))
        homeNote.setPadding(0, dp(10), 0, 0)
        coachCard.addView(homeNote)
        homeLayout.addView(coachCard)
    }

    private fun buildProfile() {
        if (!::profileLayout.isInitialized) return
        profileLayout.removeAllViews()
        val mistakes = loadMistakes()
        val byType = mistakes.groupBy { it.type }.entries.sortedByDescending { it.value.size }
        val typeText = if (byType.isEmpty()) "No mistakes recorded yet. Review a game or run Chess.com batch analysis."
            else byType.joinToString("\n") { it.key + ": " + it.value.size + "  " + "█".repeat(it.value.size.coerceAtMost(20)) }
        addCard(profileLayout, "♔ Record vs AI",
            "Wins " + prefs.getInt("wins", 0) + "   Losses " + prefs.getInt("losses", 0) + "   Draws " + prefs.getInt("draws", 0) +
                "\nAI level: " + levelNames[level - 1])
        addCard(profileLayout, "♝ Lessons", barText(lessonsDone(), totalLessons()) + " lessons complete")
        addCard(profileLayout, "♟ Puzzles & Mistakes",
            "Puzzles solved: " + prefs.getInt("puzzles_solved_count", 0) +
                "\nMistakes recorded: " + mistakes.size +
                (weakestType()?.let { "\nWeakest area: $it" } ?: "") + "\n\n" + typeText)
        val user = prefs.getString("chesscom_username", "") ?: ""
        // v8: Improvements To Remember lives only in the batch report.
        addCard(profileLayout, "♚ Chess.com",
            if (user.isEmpty()) "No username saved yet." else "Username: $user")
    }

    private fun buildTechniques() {
        if (!::techniquesLayout.isInitialized) return
        techniquesLayout.removeAllViews()
        val intro = label("Tap a chapter. Each chapter is its own clear page. " +
            "This is the grandmaster course PDF content, readable inside the app.",
            14f, Color.parseColor("#F3F6FB"))
        intro.setPadding(0, 0, 0, dp(12)); techniquesLayout.addView(intro)
        Knowledge.chapters.forEach { ch ->
            addCard(techniquesLayout, ch.icon + "  " + ch.title, ch.subtitle, "Read Chapter") {
                showTechniqueChapter(ch)
            }
        }
    }

    private fun showTechniqueChapter(ch: KnowledgeChapter) {
        techniquesLayout.removeAllViews()
        val back = actionButton("◀ All Chapters") { buildTechniques(); scrollToTop() }
        val blp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        blp.bottomMargin = dp(10); back.layoutParams = blp; techniquesLayout.addView(back)
        addCard(techniquesLayout, ch.icon + "  " + ch.title, ch.subtitle)
        // Split body into sections by ALL-CAPS heading lines for clarity.
        var heading = "Overview"
        val buf = StringBuilder()
        fun flush() {
            if (buf.isNotBlank()) addCard(techniquesLayout, heading, buf.toString().trim())
            buf.clear()
        }
        for (line in ch.body.lines()) {
            val t = line.trim()
            val isHeading = t.length in 4..60 && t == t.uppercase() && t.any { it.isLetter() }
            if (isHeading) { flush(); heading = t.lowercase().replaceFirstChar { it.uppercase() } }
            else buf.append(line).append("\n")
        }
        flush()
        showPage(Page.TECHNIQUES)
    }

    private fun buildLessonPage(courseIndex: Int, lessonIndex: Int, lesson: Lesson) {
        val course = Content.courses[courseIndex]
        lessonLayout.removeAllViews()
        addCard(lessonLayout, "♝ " + lesson.title,
            course.title + "  •  Lesson " + (lessonIndex + 1) + " of " + course.lessons.size +
                "\nProgress  " + barText(lessonsDone(), totalLessons()))
        addCard(lessonLayout, "1. What and Why", lesson.overview)
        addCard(lessonLayout, "2. Key Ideas", lesson.keyIdeas)
        addCard(lessonLayout, "3. Plan Steps", lesson.plan)
        addCard(lessonLayout, "4. Common Mistakes", lesson.mistakes)
        addCard(lessonLayout, "5. Example Moves", lesson.example)
        addCard(lessonLayout, "6. Your Task",
            lesson.text + "\n\nNow play the move on the board above.",
            "Go To Board") { scrollToTop() }
        val row = LinearLayout(this); row.orientation = LinearLayout.HORIZONTAL
        val prev = prevLessonBefore(courseIndex, lessonIndex)
        val next = nextLessonAfter(courseIndex, lessonIndex)
        row.addView(actionButton("◀ Prev Lesson") {
            if (prev != null) openLesson(prev.first, prev.second, prev.third)
            else setStatus("This is the first lesson.")
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(actionButton("Next Lesson ▶") {
            if (next != null) openLesson(next.first, next.second, next.third)
            else setStatus("This is the final lesson.")
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(actionButton("All Lessons") { showPage(Page.LEARN) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        lessonLayout.addView(row)
    }

    private fun prevLessonBefore(courseIndex: Int, lessonIndex: Int): Triple<Int, Int, Lesson>? {
        val flat = mutableListOf<Triple<Int, Int, Lesson>>()
        Content.courses.forEachIndexed { ci, course ->
            course.lessons.forEachIndexed { li, lesson -> flat.add(Triple(ci, li, lesson)) }
        }
        val idx = flat.indexOfFirst { it.first == courseIndex && it.second == lessonIndex }
        return if (idx > 0) flat[idx - 1] else null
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
        mistakeAnimToken++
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
        clearReviewReplay()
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
        if (mode == Mode.ANALYSIS) {
            if (thinking || analysisHistory.isEmpty()) return
            displayState = analysisHistory.removeAt(analysisHistory.lastIndex)
            lastMove = null
            hintMove = null
            selectedSquare = -1
            refresh()
            setStatus("Analysis move taken back. " +
                (if (displayState.whiteToMove) "White" else "Black") + " to move.")
            return
        }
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
        if (thinking) return
        if (mode == Mode.ANALYSIS) {
            // fall through: hint for side to move in imported position
        } else if (mode != Mode.PLAY || gameOver) return
        if (mode == Mode.PLAY && vsAi && gameState.whiteToMove != userWhite && !manualOverride) return
        thinking = true
        refresh()
        val snapshot = (if (mode == Mode.ANALYSIS) displayState else gameState).copy()
        val hintMode = mode
        executor.execute {
            // Hint always uses deepest timed search, never the weakened AI picker.
            val hint = ChessEngine.hint(snapshot, 3500L)
            val score = hint.score
            val best = hint.best
            handler.post {
                thinking = false
                if (best != null && (mode == Mode.PLAY || mode == Mode.ANALYSIS) && mode == hintMode) {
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
            Mode.ANALYSIS -> "Analysis: " + (if (displayState.whiteToMove) "White" else "Black") +
                " to move. Tap pieces to explore, Hint for best move."
        }
        turnView.setTextColor(
            if (thinking) Color.parseColor("#14B8A6") else Color.parseColor("#E3B341")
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
        // v6: puzzles must stay playable even while batch analysis runs (thinking=true).
        if (mode == Mode.PUZZLE) {
            if (puzzleBusy || puzzleSolvedCurrent) return
            handleMoveInput(displayState, square) { move -> checkPuzzleMove(move) }
            return
        }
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
            Mode.ANALYSIS -> {
                handleMoveInput(displayState, square) { move ->
                    analysisHistory.add(displayState.copy())
                    val san = ChessEngine.san(displayState, move)
                    displayState = ChessEngine.makeMove(displayState, move)
                    lastMove = move
                    hintMove = null
                    selectedSquare = -1
                    refresh()
                    setStatus("Analysis move: $san. " +
                        (if (displayState.whiteToMove) "White" else "Black") + " to move.")
                }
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
            reviewView.text = "No moves to analyse yet. Play a game, or import a PGN, FEN or Chess.com game."
            return
        }
        // v8 root-cause fix: analysing an unfinished game only has the moves
        // played so far (e.g. 3 plies). Label it clearly instead of looking
        // like a truncated full review. Completed games review every move.
        val plies = historyMoves.size
        val scope = if (gameOver)
            "FULL GAME REVIEW: all $plies moves of the completed game.\n"
        else
            "⚠ GAME IN PROGRESS: reviewing the $plies move(s) played so far only. " +
                "This is NOT the full game yet — finish or resign, then Analyse Game again " +
                "for the complete review. Next stops at the last move played. " +
                "Puzzles unlock after analysing one completed game.\n"
        analyseInternal(
            historyStates.map { it.copy() }, historyMoves.toList(), historySans.toList(),
            analyseWhite = userWhite, analyseBoth = !vsAi,
            headerPrefix = scope,
            dedupeKey = "local:" + historySans.hashCode(),
            countsForUnlock = gameOver
        )
    }

    // ---------- Analysis engine (single game + Chess.com batch) ----------
    private data class GameAnalysis(
        val accuracy: Int,
        val whiteAccuracy: Int,
        val blackAccuracy: Int,
        val counts: Map<String, Int>,
        val detailedTypes: Map<String, Int>,
        val phaseLoss: Map<String, Int>,
        val phaseCount: Map<String, Int>,
        val entries: List<ReviewEntry>,
        val newMistakes: List<MistakeRecord>,
        val moveText: String,
        val analysedMoves: Int,
        // v10 performance radar raw signals (user perspective)
        val hadAdvantage: Boolean = false,
        val hadDisadvantage: Boolean = false,
        val maxUserEval: Int = 0,
        val minUserEval: Int = 0
    )

    private fun detailedMistakeType(state: ChessState, played: Move, best: Move?, moveNumber: Int): String {
        val next = ChessEngine.makeMove(state, played)
        val oppBestCapture = ChessEngine.legalMoves(next).maxOfOrNull { m ->
            val victim = abs(next.board[m.to])
            if (victim >= 2) intArrayOf(0, 100, 320, 330, 500, 900, 0)[victim] else 0
        } ?: 0
        val pieceCount = state.board.count { it != 0 }
        return when {
            oppBestCapture >= 300 -> "Hanging piece"
            best != null && ChessEngine.detectTactic(state, best) != null -> "Missed tactic"
            moveNumber <= 10 -> "Opening principle"
            pieceCount <= 12 -> "Endgame technique"
            else -> "Positional / calculation"
        }
    }

    private fun phaseOf(state: ChessState, moveNumber: Int): String {
        val pieceCount = state.board.count { it != 0 }
        return when {
            moveNumber <= 10 -> "Opening"
            pieceCount <= 14 -> "Endgame"
            else -> "Middlegame"
        }
    }

    /** Pure analysis (call on background thread). Returns null if cancelled. */
    private fun analyseGameData(
        statesIn: List<ChessState>, movesIn: List<Move>, sansIn: List<String>,
        analyseWhite: Boolean, analyseBoth: Boolean, timeMsPerMove: Long,
        shouldContinue: () -> Boolean = { true }
    ): GameAnalysis? {
        val states = statesIn.map { it.copy() }
        val moves = movesIn.toList(); val sans = sansIn.toList()
        val sb = StringBuilder()
        var totalLoss = 0; var analysed = 0
        val counts = mutableMapOf<String, Int>()
        val detailed = mutableMapOf<String, Int>()
        val phaseLoss = mutableMapOf<String, Int>()
        val phaseCount = mutableMapOf<String, Int>()
        val entries = mutableListOf<ReviewEntry>()
        var whiteLoss = 0; var whiteMoves = 0; var blackLoss = 0; var blackMoves = 0
        var maxUserEval = Int.MIN_VALUE; var minUserEval = Int.MAX_VALUE
        val newMistakes = mutableListOf<MistakeRecord>()
        for (i in moves.indices) {
            if (!shouldContinue()) return null
            val state = states[i]; val played = moves[i]
            val isAnalysedSide = analyseBoth || state.whiteToMove == analyseWhite
            val (bestScore, bestMove, _) = ChessEngine.searchTimed(state, timeMsPerMove, 32, contempt = 10)
            val playedScore = ChessEngine.moveScore(state, played, 4)
            val loss = if (state.whiteToMove) (bestScore - playedScore).coerceIn(0, 2000)
                else (playedScore - bestScore).coerceIn(0, 2000)
            if (state.whiteToMove) { whiteLoss += loss; whiteMoves++ }
            else { blackLoss += loss; blackMoves++ }
            val (label, symbol) = classifyLabel(state, played, loss, bestScore)
            val moveNo = i / 2 + 1
            val side = if (state.whiteToMove) "White" else "Black"
            sb.append(moveNo).append(if (state.whiteToMove) ". " else "... ")
                .append(sans[i]).append(" ").append(symbol)
                .append("  [").append(side).append("]  ").append(label)
            if (loss > 50 && bestMove != null) {
                sb.append("  best was ").append(ChessEngine.san(state, bestMove))
                sb.append(" - ").append(explainMistake(state, played, bestMove, moveNo))
            }
            sb.append("  (loss ").append(loss).append("cp)\n")
            entries.add(ReviewEntry(
                moveNumber = moveNo, whiteMoved = state.whiteToMove, san = sans[i],
                bestSan = bestMove?.let { ChessEngine.san(state, it) } ?: sans[i],
                label = label, symbol = symbol, loss = loss,
                stateBefore = state.copy(), stateAfter = ChessEngine.makeMove(state, played),
                played = played, best = bestMove,
                explanation = explainReviewMove(state, played, bestMove, label, loss, moveNo, bestScore, playedScore)
            ))
            if (isAnalysedSide) {
                // v10: eval from the analysed player's perspective.
                // bestScore is White-perspective; flip for Black.
                val userEval = (if (analyseWhite) bestScore else -bestScore)
                    .coerceIn(-1500, 1500)
                if (userEval > maxUserEval) maxUserEval = userEval
                if (userEval < minUserEval) minUserEval = userEval
                analysed++; totalLoss += loss
                counts[label] = (counts[label] ?: 0) + 1
                val phase = phaseOf(state, moveNo)
                phaseLoss[phase] = (phaseLoss[phase] ?: 0) + loss
                phaseCount[phase] = (phaseCount[phase] ?: 0) + 1
                if (loss > 100 && bestMove != null) {
                    val dtype = detailedMistakeType(state, played, bestMove, moveNo)
                    detailed[dtype] = (detailed[dtype] ?: 0) + 1
                    newMistakes.add(MistakeRecord(
                        ChessEngine.toFen(state), played.uci(), bestMove.uci(),
                        classifyMistake(state, played, moveNo), loss))
                }
            }
        }
        fun accuracyOf(lossSum: Int, count: Int): Int =
            if (count == 0) 100 else (100 - (lossSum / count) / 4).coerceIn(0, 100)
        return GameAnalysis(
            accuracy = accuracyOf(totalLoss, analysed),
            whiteAccuracy = accuracyOf(whiteLoss, whiteMoves),
            blackAccuracy = accuracyOf(blackLoss, blackMoves),
            counts = counts, detailedTypes = detailed,
            phaseLoss = phaseLoss, phaseCount = phaseCount,
            entries = entries, newMistakes = newMistakes,
            moveText = sb.toString(), analysedMoves = analysed,
            hadAdvantage = maxUserEval >= 200,
            hadDisadvantage = minUserEval <= -200,
            maxUserEval = if (maxUserEval == Int.MIN_VALUE) 0 else maxUserEval,
            minUserEval = if (minUserEval == Int.MAX_VALUE) 0 else minUserEval
        )
    }

    private fun analyseInternal(
        statesIn: List<ChessState>,
        movesIn: List<Move>,
        sansIn: List<String>,
        analyseWhite: Boolean,
        analyseBoth: Boolean,
        headerPrefix: String,
        dedupeKey: String,
        countsForUnlock: Boolean = true
    ) {
        if (movesIn.isEmpty()) { reviewView.text = "No moves to analyse yet."; return }
        if (thinking) {
            reviewView.text = "Engine is busy with another analysis. Wait for it to finish, then tap Analyse Game again."
            setStatus("Engine busy — analysis not started.")
            return
        }
        thinking = true
        reviewView.text = "Analysing every move with deep engine search..."
        refresh()
        executor.execute {
            val a = analyseGameData(statesIn, movesIn, sansIn, analyseWhite, analyseBoth, 220L)
            handler.post {
                thinking = false
                if (a == null) { refresh(); return@post }
                if (countsForUnlock) markGameAnalysed()
                val reviewed = (prefs.getStringSet("reviewed_keys", emptySet()) ?: emptySet()).toMutableSet()
                if (dedupeKey !in reviewed) {
                    reviewed.add(dedupeKey)
                    prefs.edit().putStringSet("reviewed_keys", reviewed).apply()
                    val all = loadMistakes(); all.addAll(a.newMistakes); saveMistakes(all)
                }
                fun c(k: String) = a.counts[k] ?: 0
                val header = headerPrefix +
                    "Moves in this review: ${a.entries.size} (every move is listed below and in the tappable move list).\n" +
                    "Your accuracy: ${a.accuracy}%   Brilliant !!: ${c("Brilliant")}   Excellent !: ${c("Excellent")}   Best ★: ${c("Best")}   Good ✓: ${c("Good")}\n" +
                    "Inaccuracies ?!: ${c("Inaccuracy")}   Mistakes ?: ${c("Mistake")}   Blunders ??: ${c("Blunder")}\n" +
                    "Replay: use Prev / Next under the board. Symbol shows on the played piece, cyan arrow is the best move.\n" +
                    "White accuracy: ${a.whiteAccuracy}%   Black accuracy: ${a.blackAccuracy}%\n" +
                    "Mistakes saved for puzzles: ${a.newMistakes.size}. Open Puzzles to train them.\n\n"
                reviewView.text = header + a.moveText
                reviewEntries = a.entries
                buildReviewMoveList()
                // v9: one game analysis finished -> automatically open the
                // full game review page (board + move list + replay).
                showPage(Page.REVIEW)
                refresh()
                if (a.entries.isNotEmpty()) showReviewReplay(0)
                setStatus("✔ Analysis complete. Full game review open: ${a.entries.size} moves, tap any move in the list.")
            }
        }
    }



    // ---------- Review replay ----------

    private fun clearReviewReplay() {
        stopReviewAutoPlay()
        reviewReplayActive = false
        reviewEntries = emptyList()
        reviewIndex = -1
        reviewMoveButtons.clear()
        if (::reviewMoveListLayout.isInitialized) reviewMoveListLayout.removeAllViews()
        if (::replayRow.isInitialized) replayRow.visibility = View.GONE
        if (::replayAutoRow.isInitialized) replayAutoRow.visibility = View.GONE
    }

    private fun stopReviewAutoPlay() {
        reviewAutoPlaying = false
        reviewAutoToken++
        if (::reviewAutoButton.isInitialized) reviewAutoButton.text = "▶ Auto-play"
    }

    private fun toggleReviewAutoPlay() {
        if (reviewEntries.isEmpty()) {
            setStatus("Analyse a game first, then auto-play the full review.")
            return
        }
        if (reviewAutoPlaying) { stopReviewAutoPlay(); setStatus("Auto-play paused at move ${reviewIndex + 1} of ${reviewEntries.size}."); return }
        if (reviewIndex >= reviewEntries.lastIndex) showReviewReplay(0, fromAuto = true)
        reviewAutoPlaying = true
        val token = ++reviewAutoToken
        if (::reviewAutoButton.isInitialized) reviewAutoButton.text = "⏸ Pause"
        setStatus("Auto-playing full review: move ${reviewIndex + 1} of ${reviewEntries.size}.")
        scheduleReviewAutoStep(token)
    }

    private fun scheduleReviewAutoStep(token: Int) {
        handler.postDelayed({
            if (!reviewAutoPlaying || token != reviewAutoToken || !reviewReplayActive) return@postDelayed
            if (reviewIndex >= reviewEntries.lastIndex) {
                stopReviewAutoPlay()
                setStatus("End of full review — ${reviewEntries.size} of ${reviewEntries.size} moves shown. No next move.")
                return@postDelayed
            }
            showReviewReplay(reviewIndex + 1, fromAuto = true)
            if (reviewIndex >= reviewEntries.lastIndex) {
                stopReviewAutoPlay()
                setStatus("End of full review — ${reviewEntries.size} of ${reviewEntries.size} moves shown. No next move.")
            } else scheduleReviewAutoStep(token)
        }, 1900L)
    }

    private fun buildReviewMoveList() {
        if (!::reviewMoveListLayout.isInitialized) return
        reviewMoveListLayout.removeAllViews()
        reviewMoveButtons.clear()
        var i = 0
        while (i < reviewEntries.size) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, dp(3), 0, 0)
            for (j in i until minOf(i + 2, reviewEntries.size)) {
                val e = reviewEntries[j]
                val idx = j
                val b = actionButton(
                    e.moveNumber.toString() + (if (e.whiteMoved) ". " else "... ") +
                        e.san + " " + e.symbol
                ) { showReviewReplay(idx) }
                b.textSize = 12.5f
                reviewMoveButtons.add(b)
                row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
            if (i + 1 >= reviewEntries.size) {
                val spacer = View(this)
                row.addView(spacer, LinearLayout.LayoutParams(0, dp(1), 1f))
            }
            reviewMoveListLayout.addView(row)
            i += 2
        }
        updateReviewControls()
    }

    private fun updateReviewControls() {
        if (::reviewPrevButton.isInitialized) {
            reviewPrevButton.isEnabled = reviewIndex > 0
            reviewPrevButton.alpha = if (reviewIndex > 0) 1f else 0.4f
        }
        if (::reviewNextButton.isInitialized) {
            val hasNext = reviewIndex in 0 until reviewEntries.lastIndex
            reviewNextButton.isEnabled = hasNext
            reviewNextButton.alpha = if (hasNext) 1f else 0.4f
            reviewNextButton.text = if (reviewEntries.isEmpty()) "Next ▶"
                else "Next ▶ ${reviewIndex + 1}/${reviewEntries.size}"
        }
        reviewMoveButtons.forEachIndexed { idx, b ->
            if (idx == reviewIndex) {
                val d = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#E3B341")))
                d.cornerRadius = dp(14).toFloat()
                b.background = d
                b.setTextColor(Color.parseColor("#07111F"))
            } else {
                b.background = glass(Color.parseColor("#132A45"), Color.parseColor("#2A4E73"), 14f)
                b.setTextColor(Color.parseColor("#F3F6FB"))
            }
        }
    }

    private fun classifyLabel(
        state: ChessState, played: Move, loss: Int, bestScore: Int
    ): Pair<String, String> {
        val next = ChessEngine.makeMove(state, played)
        val moverScore = if (state.whiteToMove) bestScore else -bestScore
        val values = intArrayOf(0, 100, 320, 330, 500, 900, 0)
        val movedValue = values[kotlin.math.abs(next.board[played.to])]
        val capturedValue = values[kotlin.math.abs(state.board[played.to])]
        val sacrifice = movedValue >= 300 && capturedValue < movedValue - 150 &&
            ChessEngine.isAttacked(next, played.to, !state.whiteToMove)
        val tactic = ChessEngine.detectTactic(state, played)
        val brilliant = loss <= 30 && (
            ChessEngine.isCheckmate(next) ||
                (sacrifice && moverScore >= 50) ||
                (tactic in setOf("Fork", "Pin", "Skewer", "Discovered check", "Checkmate") &&
                    moverScore >= 150)
            )
        return when {
            brilliant -> "Brilliant" to "!!"
            loss <= 15 -> "Excellent" to "!"
            loss <= 50 -> "Best" to "★"
            loss <= 100 -> "Good" to "✓"
            loss <= 200 -> "Inaccuracy" to "?!"
            loss <= 400 -> "Mistake" to "?"
            else -> "Blunder" to "??"
        }
    }

    private fun explainReviewMove(
        state: ChessState, played: Move, best: Move?, label: String,
        loss: Int, moveNumber: Int, bestScore: Int, playedScore: Int
    ): String {
        val sb = StringBuilder()
        val playedSan = ChessEngine.san(state, played)
        val tacticPlayed = ChessEngine.detectTactic(state, played)
        when (label) {
            "Brilliant" -> sb.append("Brilliant move. ")
                .append(tacticPlayed?.let { "It creates a $it tactic" } ?: "It sacrifices material")
                .append(" and the engine confirms it wins. This is the kind of move to remember.")
            "Excellent", "Best" -> sb.append("Top engine move. ")
                .append(tacticPlayed?.let { "It uses a $it idea. " } ?: "")
                .append(explainHint(state, played))
            "Good" -> sb.append("Good move, close to the engine choice. No real damage done.")
            else -> {
                sb.append("Why it hurts: ")
                if (best != null) sb.append(explainMistake(state, played, best, moveNumber))
                else sb.append("it gives away evaluation for no compensation.")
            }
        }
        if (best != null && best.uci() != played.uci()) {
            val bestSan = ChessEngine.san(state, best)
            val tacticBest = ChessEngine.detectTactic(state, best)
            sb.append("\nBest move ").append(bestSan).append(": ")
                .append(explainHint(state, best))
            if (tacticBest != null) sb.append(" Tactic: ").append(tacticBest).append(".")
            sb.append(" The cyan arrow on the board shows it.")
        } else if (best != null) {
            sb.append("\nYou found the best move. The cyan arrow confirms it.")
        }
        val pieceCount = state.board.count { it != 0 }
        sb.append("\nPlan from here: ")
        sb.append(
            when {
                moveNumber <= 10 -> "develop pieces, control the centre, castle, connect rooks. Do not move the same piece twice without a reason."
                pieceCount <= 12 -> "activate king and rook, push passed pawns, cut off the enemy king, use opposition and Lucena/Philidor technique."
                else -> "improve your worst piece, attack the weakest pawn or square, look for forks, pins and discovered attacks before quiet moves."
            }
        )
        sb.append("\nEval: best line ").append(formatEval(bestScore))
            .append(", your move ").append(formatEval(playedScore))
            .append(" (loss ").append(loss).append("cp).")
        return sb.toString()
    }

    private fun showReviewReplay(index: Int, fromAuto: Boolean = false) {
        if (reviewEntries.isEmpty()) {
            setStatus("Analyse a game first, then use Prev and Next to replay it move by move.")
            return
        }
        if (!fromAuto) stopReviewAutoPlay()
        if (index > reviewEntries.lastIndex) {
            setStatus("End of review — no next move. You are at move ${reviewEntries.size} of " +
                "${reviewEntries.size}. If the game is still in progress, finish it and analyse again for the full review.")
            updateReviewControls()
            return
        }
        if (index < 0) {
            setStatus("Start of review — no previous move. Move 1 of ${reviewEntries.size}.")
            updateReviewControls()
            return
        }
        reviewIndex = index
        val e = reviewEntries[reviewIndex]
        reviewReplayActive = true
        if (::boardSection.isInitialized && page == Page.REVIEW)
            boardSection.visibility = View.VISIBLE
        if (::replayRow.isInitialized) replayRow.visibility = View.VISIBLE
        if (::replayAutoRow.isInitialized) replayAutoRow.visibility = View.VISIBLE
        mode = Mode.PLAY
        displayState = e.stateAfter.copy()
        lastMove = e.played
        hintMove = e.best
        selectedSquare = -1
        val moveLabel = e.moveNumber.toString() + (if (e.whiteMoved) ". " else "... ") +
            e.san + " " + e.symbol + " " + e.label
        val detail = "Move " + (reviewIndex + 1) + " of " + reviewEntries.size + ": " + moveLabel +
            "\nBest move: " + e.bestSan + " (cyan arrow)\n\n" + e.explanation +
            (e.plan?.let { "\n\n10-STEP PLAN (engine principal variation)\n$it" }
                ?: "\n\nTap 10-Step Plan to see the engine line up to 10 moves ahead.")
        if (::reviewDetailView.isInitialized) reviewDetailView.text = detail
        refresh()
        updateReviewControls()
        turnView.text = moveLabel + "  (" + (reviewIndex + 1) + "/" + reviewEntries.size + ")"
        setStatus(e.symbol + " " + e.label + ": " + e.san + ". Best was " + e.bestSan +
            (if (reviewIndex >= reviewEntries.lastIndex)
                ". End of review — no next move (${reviewEntries.size}/${reviewEntries.size})."
             else ". Tap Next for move ${reviewIndex + 2} of ${reviewEntries.size}.") +
            " Full explanation is in the Review panel below.")
    }

    private fun exitReviewReplay() {
        clearReviewReplay()
        if (::boardSection.isInitialized && page == Page.REVIEW)
            boardSection.visibility = View.GONE
        displayState = gameState
        lastMove = historyMoves.lastOrNull()
        hintMove = null
        selectedSquare = -1
        if (::reviewDetailView.isInitialized) {
            reviewDetailView.text = "Replay closed. Analyse a game to replay it move by move with symbols, best-move arrows and explanations."
        }
        refresh()
        setStatus(turnText())
    }

    private fun showReviewPlan() {
        if (!reviewReplayActive || reviewIndex < 0) return
        if (batchRunning) {
            // Engine is busy with the batch (single engine thread). Replay viewing
            // works now; the deep 10-step plan needs the engine, so it waits.
            setStatus("Batch analysis is running in the background. 10-Step Plan will work after it finishes or you cancel it on the Chess.com page.")
            return
        }
        if (thinking) return
        val e = reviewEntries[reviewIndex]
        if (e.plan != null) {
            showPopup("10-Step Plan", "Best line from before " + e.san + ":\n\n" + e.plan +
                "\n\nTeaching point: follow the forcing moves first (checks, captures, threats), " +
                "then improve the worst piece. This is the engine principal variation, up to 10 moves ahead.",
                "Back To Board", { scrollToTop() }, bodyHeightDp = 360)
            return
        }
        thinking = true
        setStatus("Calculating 10-step plan with deep engine search...")
        refresh()
        val startState = e.stateBefore.copy()
        val firstBest = e.best
        executor.execute {
            var state = startState
            val parts = mutableListOf<String>()
            var ply = 0
            while (ply < 10) {
                val legal = ChessEngine.legalMoves(state)
                if (legal.isEmpty()) {
                    parts.add(
                        if (ChessEngine.inCheck(state, state.whiteToMove)) "Checkmate."
                        else "Stalemate."
                    )
                    break
                }
                val move = if (ply == 0 && firstBest != null &&
                    legal.any { it.uci() == firstBest.uci() }) {
                    legal.first { it.uci() == firstBest.uci() }
                } else {
                    ChessEngine.searchTimed(state, 200L, 32, contempt = 10).second ?: legal[0]
                }
                val moveNo = state.fullmove
                val prefix = if (state.whiteToMove) "$moveNo. " else "$moveNo... "
                parts.add(prefix + ChessEngine.san(state, move))
                state = ChessEngine.makeMove(state, move)
                ply++
            }
            val planText = parts.joinToString("  ")
            handler.post {
                thinking = false
                e.plan = planText
                showReviewReplay(reviewIndex)
                showPopup("10-Step Plan", "Best line from before " + e.san + ":\n\n" + planText +
                    "\n\nTeaching point: follow the forcing moves first (checks, captures, threats), " +
                    "then improve the worst piece. This is the engine principal variation, up to 10 moves ahead.",
                    "Back To Board", { scrollToTop() }, bodyHeightDp = 360)
            }
        }
    }


    // ---------- Puzzles ----------

    private fun weakestType(): String? {
        val mistakes = loadMistakes()
        if (mistakes.isEmpty()) return null
        return mistakes.groupBy { it.type }.maxByOrNull { it.value.size }?.key
    }

    private val advantagePuzzles = listOf(
        Puzzle("Convert: Back Rank", "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8", "Advantage",
            "You are winning. Finish it: the king has no escape.",
            "Rd8+ ends it because the king is trapped behind its pawns. When you are winning, look for forcing checks first and trade into a simple mate."),
        Puzzle("Convert: Passed Pawn", "8/2P5/8/8/8/8/k6K/8 w - - 0 1", "c7c8q", "Advantage",
            "Push the passed pawn. Make a queen.",
            "c8=Q gives a queen against a bare king. A far-advanced passed pawn is a winning advantage: push it when the enemy king cannot stop it."),
        Puzzle("Convert: Queen Net", "7k/5Q2/6K1/8/8/8/8/8 w - - 0 1", "f7g7", "Advantage",
            "Cover every escape square, then mate.",
            "Qg7 is mate because your king protects the queen and every flight square is covered. Convert by cutting off the king, not by random checks."),
        Puzzle("Convert: Rook Activity", "6k1/8/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d8", "Advantage",
            "Use the open file. Invade the back rank.",
            "Rd8+ forces the king to move and your rook dominates the seventh/eighth rank. Active rook plus safe king converts an extra exchange easily.")
    )

    // v8: puzzles unlock after EXACTLY ONE analysed completed game.
    // Fresh install: locked. First completed/imported/batch game analysed:
    // analysed_games_count becomes 1 and puzzles unlock immediately.
    // Legacy signals keep existing users (pre-v8) unlocked.
    private fun markGameAnalysed() {
        val n = prefs.getInt("analysed_games_count", 0)
        if (n < 1) prefs.edit().putInt("analysed_games_count", 1).apply()
    }

    private fun puzzlesUnlocked(): Boolean =
        prefs.getInt("analysed_games_count", 0) >= 1 ||
            spotQueue.isNotEmpty() ||
            (prefs.getStringSet("reviewed_keys", emptySet()) ?: emptySet()).isNotEmpty() ||
            parseAnalysedStats(prefs.getString("stats_analysed_json", "") ?: "").isNotEmpty() ||
            loadMistakes().isNotEmpty()

    private fun showPuzzleLocked() {
        mode = Mode.PLAY
        showPage(Page.ANALYSE)
        showPopup(
            "🔒 Puzzles Locked",
            "Analyse a game first.\n\n" +
                "Puzzles in Zen Chess come from YOUR games: your mistakes, your missed tactics, your blunders. " +
                "No generic puzzle spam before that.\n\n" +
                "Analyse exactly one completed game (Game Review, Import PGN, or the first Chess.com batch game) and mistake + spot puzzles unlock immediately.",
            "Analyse A Game", { showPage(Page.REVIEW) },
            "Close", { }, bodyHeightDp = 340)
    }

    private fun startPuzzle(kind: PuzzleKind) {
        if (!puzzlesUnlocked()) { showPuzzleLocked(); return }
        puzzleKind = kind
        if (kind == PuzzleKind.RUSH) {
            rushScore = 0
            rushEndAt = System.currentTimeMillis() + 180_000L
        }
        mode = Mode.PLAY // force fresh puzzle on page show
        showPage(Page.PUZZLES)
        nextPuzzle()
    }

    private fun loadPuzzle(pz: Puzzle, fromMistake: Boolean, note: String = "") {
        clearReviewReplay()
        currentPuzzle = pz
        puzzleFromMistake = fromMistake
        puzzleStage = 0
        puzzlePlayedSans.clear()
        // v9: LONG effective puzzles. Own-game mistake/spot puzzles are
        // 6-10 USER moves (12-20 plies) where the position allows it.
        // Rush is timed so it stays shorter. Forced mate / no legal reply
        // ends a puzzle early and the end lesson explains why.
        puzzleTargetMoves = when {
            puzzleKind == PuzzleKind.RUSH -> 3
            fromMistake -> pz.targetMoves.coerceIn(6, 10)
            else -> maxOf(pz.targetMoves, 6)
        }
        puzzleRating = pz.rating
        puzzleBusy = false
        puzzleSolvedCurrent = false
        mode = Mode.PUZZLE
        displayState = ChessEngine.fromFen(pz.fen)
        whiteBottom = displayState.whiteToMove
        lastMove = null
        hintMove = null
        selectedSquare = -1
        val rushText = if (puzzleKind == PuzzleKind.RUSH) {
            val left = ((rushEndAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            "\n⏱ Puzzle Rush: score $rushScore, about ${left}s left. Solve fast!"
        } else ""
        puzzleView.text = "⭐ SUPER IMPORTANT LONG PUZZLE  •  Rating ~" + puzzleRating +
            "\nAspect: " + puzzleAspect(pz) +
            "\nFind " + puzzleTargetMoves + " best moves in a row (" +
            (puzzleTargetMoves * 2 - 1) + "-" + (puzzleTargetMoves * 2) + " plies with opponent replies). " +
            "Only near-best moves are accepted (within 25cp). Opponent plays its best reply after each of your moves." +
            "\n" + puzzleProgressText(0) +
            "\nCheckpoints at moves 2, 4 and 6: pause, re-scan checks/captures/threats, then continue." +
            "\n\n" + pz.title + "\nType: " + pz.type +
            (if (fromMistake) "\nFrom your own game — this exact mistake cost you. Fix it now." else "") +
            (if (note.isNotEmpty()) "\n" + note else "") +
            "\n" + pz.hint +
            "\nTap your piece, then tap the target square (or drag). Legal moves show as dots." +
            rushText +
            "\nPuzzles solved: " + prefs.getInt("puzzles_solved_count", 0) +
            "   Mistakes recorded: " + loadMistakes().size +
            (weakestType()?.let { "\nWeakest area: $it" } ?: "")
        refresh()
        scrollToTop()
    }

    private fun nextPuzzle() {
        if (!puzzlesUnlocked()) { showPuzzleLocked(); return }
        // Spot puzzles from batch analysis go first: train the mistake on the spot.
        if (spotQueue.isNotEmpty() && puzzleKind == PuzzleKind.NORMAL) {
            loadPuzzle(spotQueue.removeFirst(), true,
                "Spot puzzle from your analysed game. ${spotQueue.size} more in queue.")
            return
        }
        if (puzzleKind == PuzzleKind.RUSH && System.currentTimeMillis() > rushEndAt && rushEndAt > 0) {
            val best = prefs.getInt("rush_best", 0)
            if (rushScore > best) prefs.edit().putInt("rush_best", rushScore).apply()
            puzzleView.text = "⏱ Puzzle Rush finished. Score: $rushScore" +
                (if (rushScore >= best && rushScore > 0) "  NEW BEST!" else "  Best: $best") +
                "\nStart Puzzle Rush again from Train."
            setStatus("Puzzle Rush finished. Score $rushScore.")
            rushEndAt = 0L
            return
        }
        val mistakes = loadMistakes()
        val solvedKeys = prefs.getStringSet("puzzle_solved", emptySet()) ?: emptySet()
        val unsolvedMistakes = mistakes.filter { it.fen !in solvedKeys }
        fun mistakePuzzle(m: MistakeRecord, title: String): Puzzle = Puzzle(
            title + " - " + m.type, m.fen, m.bestUci, m.type,
            "You played " + m.playedUci + " and lost " + m.cpLoss + "cp. " +
                "Find the best move, then keep finding best moves after every opponent reply.",
            "In your game you played " + m.playedUci + ". The best move was " + m.bestUci +
                ". Before every move run the blunder check: checks, captures, threats. What is attacked? " +
                "This pattern is super important because it already cost you " + m.cpLoss + "cp in a real game.",
            rating = (1500 + m.cpLoss / 2).coerceIn(1500, 2400),
            targetMoves = when { m.cpLoss >= 600 -> 10; m.cpLoss >= 300 -> 8; else -> 6 })
        when (puzzleKind) {
            PuzzleKind.BLUNDER -> {
                val pool = unsolvedMistakes.ifEmpty { mistakes }
                if (pool.isNotEmpty()) {
                    val m = pool.maxByOrNull { it.cpLoss }!!
                    loadPuzzle(mistakePuzzle(m, "Blunder Preventer"), true,
                        "Your biggest recorded blunder first. Prevent it this time.")
                } else {
                    loadPuzzle(Content.puzzles.first { it.type == "Blunder" }, false,
                        "No recorded mistakes yet. Analyse a game to fill Blunder Preventer with your own blunders.")
                }
            }
            PuzzleKind.ENDGAME -> {
                val pool = Content.puzzles.filter { it.type == "Endgame" }.ifEmpty { Content.puzzles }
                loadPuzzle(pool[Random.nextInt(pool.size)], false, "Endgame Trainer: technique until it is automatic.")
            }
            PuzzleKind.ADVANTAGE -> {
                loadPuzzle(advantagePuzzles[Random.nextInt(advantagePuzzles.size)], false,
                    "Advantage Conversion: you are winning. Convert cleanly, no counterplay.")
            }
            PuzzleKind.RUSH -> {
                if (unsolvedMistakes.isNotEmpty() && Random.nextBoolean()) {
                    loadPuzzle(mistakePuzzle(unsolvedMistakes[Random.nextInt(unsolvedMistakes.size)], "Rush"), true)
                } else {
                    loadPuzzle(Content.puzzles[Random.nextInt(Content.puzzles.size)], false)
                }
            }
            PuzzleKind.NORMAL -> {
                if (unsolvedMistakes.isNotEmpty()) {
                    val typeFreq = mistakes.groupBy { it.type }.mapValues { it.value.size }
                    val m = unsolvedMistakes.sortedWith(
                        compareByDescending<MistakeRecord> { typeFreq[it.type] ?: 0 }
                            .thenByDescending { it.cpLoss }
                    ).first()
                    loadPuzzle(mistakePuzzle(m, "Your Mistake"), true,
                        "Priority puzzle: your most common mistake type first.")
                } else {
                    val weak = weakestType()
                    val pool = if (weak != null) {
                        Content.puzzles.filter { it.type == weak }.ifEmpty { Content.puzzles }
                    } else Content.puzzles
                    loadPuzzle(pool[Random.nextInt(pool.size)], false)
                }
            }
        }
    }


    // ---------- v9 long-puzzle aspects, checkpoints, lessons ----------
    private fun puzzleAspect(pz: Puzzle): String = when (pz.type) {
        "Hanging piece" -> "Calculation + blunder check (undefended pieces)"
        "Missed tactic" -> "Tactics (checks, captures, threats)"
        "Opening principle" -> "Opening (development, centre, king safety)"
        "Endgame technique", "Endgame" -> "Endgame technique (king activity, rook play, promotion)"
        "Positional / calculation" -> "Strategy + calculation (candidate moves, weak squares)"
        "Tactics" -> "Tactics (fork, pin, skewer, discovered attack, mate patterns)"
        "Opening" -> "Opening (weak squares, development, king safety)"
        "Blunder" -> "Blunder prevention (safety check before every move)"
        "Advantage" -> "Advantage conversion (finish winning positions, no counterplay)"
        else -> pz.type + " (calculation and pattern recognition)"
    }

    private fun puzzleProgressText(doneUserMoves: Int): String {
        val filled = "█".repeat(doneUserMoves.coerceIn(0, puzzleTargetMoves))
        val empty = "░".repeat((puzzleTargetMoves - doneUserMoves).coerceAtLeast(0))
        return "Progress: move " + (doneUserMoves + 1).coerceAtMost(puzzleTargetMoves) +
            " of " + puzzleTargetMoves + "  [" + filled + empty + "]"
    }

    private fun puzzleCheckpointText(pz: Puzzle, doneUserMoves: Int): String = when (doneUserMoves) {
        2 -> "You found the idea. Now verify: is your king safe, what is attacked, " +
            "and what is the opponent's best counter-threat? Aspect: " + puzzleAspect(pz) + "."
        4 -> "Halfway. Do not relax: winning positions are lost here. Re-scan checks, " +
            "captures and threats, and improve your worst-placed piece before pushing on."
        else -> "Conversion phase. Trade pieces when ahead, push passed pawns, bring your " +
            "king in, and watch stalemate/back-rank tricks until the position is finished."
    }

    private fun puzzleLessonText(pz: Puzzle): String = when (pz.type) {
        "Hanging piece" -> "The pattern is not the capture, it is the missing safety check. " +
            "Before every move ask: what changed, what is attacked, what checks exist? " +
            "One undefended piece decides club games more than any opening."
        "Missed tactic" -> "Tactics appear when pieces are undefended, kings are exposed, " +
            "or two targets line up. Scan checks first, then captures, then threats - " +
            "in that order, every move, until it is automatic."
        "Opening principle" -> "Opening losses come from moving the same piece twice, " +
            "leaving the king in the centre, and grabbing pawns while undeveloped. " +
            "Develop knights and bishops, castle, connect rooks, then fight for the centre."
        "Endgame technique", "Endgame" -> "Endgames are technique, not luck: active king, " +
            "rook behind the passed pawn, Lucena bridge, Philidor wall, opposition. " +
            "Learn the pattern once and you win or draw it forever."
        "Positional / calculation" -> "Quiet positions need candidate moves: list 2-3, " +
            "calculate forcing replies to a quiet position, then judge piece activity, " +
            "weak squares and pawn structure. Do not play the first move you see."
        "Advantage" -> "Being winning is not won. Convert by trading pieces (not pawns), " +
            "stopping counterplay first, and using forcing checks only when they finish. " +
            "Stalemate and back-rank tricks are how won games are thrown away."
        "Blunder" -> "Most blunders are one-move blindness: a piece attacked, a check missed, " +
            "a defender removed. The blunder check takes five seconds and saves whole games."
        "Opening" -> "Weak squares like f7 and open king diagonals decide openings. " +
            "Develop with threats, castle early, and never push f/g pawns without a reason."
        else -> "Name the pattern out loud - fork, pin, skewer, discovered attack, mate net. " +
            "Patterns you can name are patterns you will spot in your own games under time pressure."
    }

    private fun puzzleRememberText(pz: Puzzle): String =
        "1. Checks, captures, threats - every move.\n" +
        "2. What is attacked? What is undefended? Is my king safe?\n" +
        "3. Candidate moves first, calculate forcing lines, then decide.\n" +
        "4. When ahead: trade pieces, stop counterplay, convert patiently.\n" +
        "5. This exact aspect (" + puzzleAspect(pz) + ") already cost you a real game - " +
        "spot it next time before your opponent does."

    private fun puzzleCourseTitle(pz: Puzzle): String = when (pz.type) {
        "Opening principle", "Opening" -> "Famous Openings"
        "Endgame technique", "Endgame", "Advantage" -> "Endgames"
        "Positional / calculation" -> "Strategy"
        "Hanging piece", "Blunder" -> "Grandmaster Habits"
        else -> "Tactics Mastery"
    }

    private fun openRelatedLesson(pz: Puzzle) {
        val title = puzzleCourseTitle(pz)
        val ci = Content.courses.indexOfFirst { it.title == title }.coerceAtLeast(0)
        val course = Content.courses[ci]
        if (course.lessons.isNotEmpty()) openLesson(ci, 0, course.lessons[0])
        else showPage(Page.LEARN)
    }

    private fun retryPuzzle() {
        val pz = currentPuzzle ?: run { nextPuzzle(); return }
        loadPuzzle(pz, puzzleFromMistake, "Retry: same position. Find the best move.")
    }

    private fun puzzleHint() {
        val pz = currentPuzzle ?: return
        if (puzzleBusy) return
        if (puzzleStage == 0) {
            val move = ChessEngine.legalMoves(displayState).firstOrNull { it.uci() == pz.solutionUci }
            if (move != null) {
                hintMove = move
                setStatus("Hint arrow shows the solution move. Play it on the board.")
                boardView.invalidate()
                return
            }
        }
        // Stage 2: engine best move arrow, computed off the batch thread.
        puzzleBusy = true
        val snapshot = displayState.copy()
        puzzleExecutor.execute {
            val hint = ChessEngine.hint(snapshot, 900L)
            handler.post {
                puzzleBusy = false
                if (mode == Mode.PUZZLE && hint.best != null) {
                    hintMove = hint.best
                    setStatus("Hint: " + ChessEngine.san(snapshot, hint.best) +
                        (hint.tactic?.let { " - $it!" } ?: "") + ". Play it on the board.")
                    boardView.invalidate()
                }
            }
        }
    }

    private fun checkPuzzleMove(move: Move) {
        val pz = currentPuzzle ?: return
        if (puzzleBusy || puzzleSolvedCurrent) return
        val fromMistake = puzzleFromMistake
        val state = displayState
        val stage = puzzleStage
        puzzleBusy = true
        setStatus("Checking your move...")
        val targetMoves = puzzleTargetMoves
        puzzleExecutor.execute {
            // v8 tough: deep check, only near-best accepted at every stage.
            val (bestScore, engineBest, _) = ChessEngine.searchTimed(state, 900L, 32, contempt = 10)
            val playedScore = ChessEngine.moveScore(state, move, 4)
            val loss = if (state.whiteToMove) bestScore - playedScore else playedScore - bestScore
            val correct = (stage == 0 && move.uci() == pz.solutionUci) || loss <= 25 ||
                (engineBest != null && move.uci() == engineBest.uci())
            val afterUser = if (correct) ChessEngine.makeMove(state, move) else state
            val oppMoves = if (correct) ChessEngine.legalMoves(afterUser) else emptyList()
            // Long puzzle: opponent replies after every correct move until
            // the target number of user best moves is reached (or mate).
            var oppReply: Move? = null
            var afterOpp: ChessState? = null
            if (correct && stage + 1 < targetMoves && oppMoves.isNotEmpty()) {
                val reply = ChessEngine.searchTimed(afterUser, 700L, 32, contempt = 10).second
                if (reply != null) {
                    oppReply = reply
                    afterOpp = ChessEngine.makeMove(afterUser, reply)
                }
            }
            handler.post {
                puzzleBusy = false
                selectedSquare = -1
                if (mode != Mode.PUZZLE || currentPuzzle !== pz) return@post
                val playedSan = ChessEngine.san(state, move)
                val solutionMove = ChessEngine.legalMoves(state)
                    .firstOrNull { it.uci() == pz.solutionUci }
                val solutionSan = solutionMove?.let { ChessEngine.san(state, it) } ?: pz.solutionUci
                val explanation = if (pz.explanation.isNotEmpty()) pz.explanation else pz.hint
                if (!correct) {
                    if (puzzleKind == PuzzleKind.RUSH) {
                        setStatus("Wrong ($playedSan). Next rush puzzle...")
                        puzzleView.text = "✖ Wrong move $playedSan. Best was $solutionSan.\n" + pz.hint
                        refresh()
                        handler.postDelayed({ if (puzzleKind == PuzzleKind.RUSH) nextPuzzle() }, 900L)
                        return@post
                    }
                    setStatus("✖ Not the best move (loss ${loss}cp). Only near-best moves (within 25cp) accepted. Try again.")
                    puzzleView.text = pz.title +
                        "\n✖ Wrong move $playedSan (loss ${loss}cp). This is a tough long puzzle: " +
                        "only the best move (within 25cp) continues. Position unchanged. " +
                        "Progress: move ${stage + 1} of $targetMoves. Think checks, captures, threats, then tap your piece again."
                    refresh()
                    showPopup(
                        "Not The Best Move",
                        "You played $playedSan. That is not the winning idea here.\n\n" +
                            "THINK ABOUT THIS\n" + pz.hint + "\n\n" +
                            "Pattern type: " + pz.type +
                            ". Look at checks first, then captures, then threats. " +
                            "What is undefended? What square is weak? Is the king trapped?",
                        "Try Again", { scrollToTop() },
                        "Show Hint Arrow", { puzzleHint(); scrollToTop() },
                        bodyHeightDp = 320
                    )
                    return@post
                }
                // Correct move: apply it on the board.
                displayState = afterUser
                lastMove = move
                hintMove = null
                puzzlePlayedSans.add(playedSan)
                if (oppReply != null && afterOpp != null &&
                    ChessEngine.legalMoves(afterOpp).isNotEmpty()) {
                    // Long puzzle continues: opponent replied, find the next best move.
                    val oppSan = ChessEngine.san(afterUser, oppReply)
                    puzzlePlayedSans.add(oppSan)
                    displayState = afterOpp
                    lastMove = oppReply
                    puzzleStage = stage + 1
                    val checkpoint = if (puzzleStage in setOf(2, 4, 6))
                        "\n🏁 CHECKPOINT ${puzzleStage / 2}: " + puzzleCheckpointText(pz, puzzleStage)
                    else ""
                    puzzleView.text = "✔ Correct: $playedSan. Opponent replied $oppSan.\n" +
                        puzzleProgressText(puzzleStage) + checkpoint + "\n" +
                        "Sequence so far: " + puzzlePlayedSans.joinToString(" ") + "\n" +
                        "Now find the next best move. Only near-best moves (within 25cp) are accepted."
                    setStatus("✔ $playedSan correct (${stage + 1}/$targetMoves). Opponent played $oppSan. Your move again.")
                    refresh()
                    return@post
                }
                // Solved.
                puzzleSolvedCurrent = true
                val solved = (prefs.getStringSet("puzzle_solved", emptySet()) ?: emptySet()).toMutableSet()
                val firstSolve = pz.fen !in solved
                solved.add(pz.fen)
                prefs.edit()
                    .putStringSet("puzzle_solved", solved)
                    .putInt("puzzles_solved_count",
                        prefs.getInt("puzzles_solved_count", 0) + if (firstSolve) 1 else 0)
                    .apply()
                if (puzzleKind == PuzzleKind.RUSH) {
                    rushScore++
                    val left = ((rushEndAt - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
                    puzzleView.text = "✔ Correct: $playedSan. Rush score $rushScore, ${left}s left."
                    setStatus("✔ Correct. Next rush puzzle...")
                    refresh()
                    handler.postDelayed({ if (puzzleKind == PuzzleKind.RUSH) nextPuzzle() }, 700L)
                    return@post
                }
                val userMovesDone = stage + 1
                val earlyEnd = if (userMovesDone < targetMoves)
                    "\n\nWHY IT ENDED EARLY\nThe position was already decided: " +
                        "forced mate or no legal opponent reply remained after your move, " +
                        "so playing more moves would teach nothing. In a real game this is the " +
                        "conversion point - finish cleanly, do not give counterplay."
                else ""
                puzzleView.text = "✔ Solved the long puzzle (" + userMovesDone + " of " +
                    targetMoves + " best moves, " + puzzlePlayedSans.size + " plies). Sequence: " +
                    puzzlePlayedSans.joinToString(" ") +
                    "\nTap Next Puzzle to continue."
                setStatus("✔ Long puzzle solved: $userMovesDone best moves, ${puzzlePlayedSans.size} plies.")
                refresh()
                showPopup(
                    "Correct - " + pz.title,
                    "⭐ Super important long puzzle solved. Rating ~$puzzleRating.\n" +
                        "Your best-move sequence: " + puzzlePlayedSans.joinToString(" ") + "\n" +
                        "Type: " + pz.type + (if (fromMistake) " (from your own game)" else "") +
                        "\nAspect trained: " + puzzleAspect(pz) +
                        "\n\nWHY IT WORKS\n" + explanation + earlyEnd +
                        "\n\nMEANINGFUL LESSON\n" + puzzleLessonText(pz) +
                        "\n\nREMEMBER IN YOUR NEXT GAME\n" + puzzleRememberText(pz) +
                        "\n\nRelated course: " + puzzleCourseTitle(pz) +
                        " - open it to lock this pattern in.",
                    "Next Puzzle", { nextPuzzle(); scrollToTop() },
                    "Open Related Lesson", { openRelatedLesson(pz) },
                    bodyHeightDp = 520
                )
            }
        }
    }

    // ---------- v6 Train hub + Analyse hub + spot puzzles ----------
    private fun buildTrain() {
        if (!::trainLayout.isInitialized) return
        trainLayout.removeAllViews()
        val weak = weakestType()
        if (!puzzlesUnlocked()) {
            addCard(trainLayout, "🔒 Puzzles Locked",
                "Analyse exactly one completed game first. Your mistake and spot puzzles unlock immediately after that first analysed game. " +
                    "Courses and techniques below are open now.",
                "Analyse A Game") { showPage(Page.ANALYSE) }
        } else {
        addCard(trainLayout, "♟ Puzzle Trainer" + (weak?.let { " - Weakness: $it" } ?: ""),
            "Long effective puzzles from your own games: 6-10 best moves in a row with best opponent replies, checkpoints, and a full lesson at the end. Only near-best accepted.",
            "Start Puzzle Trainer") { startPuzzle(PuzzleKind.NORMAL) }
        addCard(trainLayout, "🛡 Blunder Preventer",
            "Your biggest recorded blunders as long tough puzzles (6-10 best moves, lesson at the end). Mistakes recorded: " +
                loadMistakes().size + ".",
            "Prevent My Blunders") { startPuzzle(PuzzleKind.BLUNDER) }
        addCard(trainLayout, "♜ Endgame Trainer",
            "Lucena bridge, Philidor, queen mate, promotion races. Technique until automatic.",
            "Train Endgames") { startPuzzle(PuzzleKind.ENDGAME) }
        addCard(trainLayout, "⏱ Puzzle Rush - 3 Minutes",
            "Solve as many as you can in 3 minutes. Wrong move skips to the next. Best score: " +
                prefs.getInt("rush_best", 0) + ".",
            "Start Puzzle Rush") { startPuzzle(PuzzleKind.RUSH) }
        addCard(trainLayout, "▲ Advantage Conversion",
            "Winning positions you must convert cleanly. No counterplay, no stalemate, finish the job.",
            "Convert Advantages") { startPuzzle(PuzzleKind.ADVANTAGE) }
        }
    }

    private fun buildAnalyse() {
        if (!::analyseLayout.isInitialized) return
        analyseLayout.removeAllViews()
        val username = prefs.getString("chesscom_username", "") ?: ""
        val analysed = parseAnalysedStats(prefs.getString("stats_analysed_json", "") ?: "")
        val avgAcc = if (analysed.isEmpty()) null else analysed.sumOf { it.accuracy } / analysed.size
        val blPer = if (analysed.isEmpty()) null else analysed.sumOf { it.blunders } * 10 / analysed.size / 10.0
        // AI Coach summary from real analysis data only.
        val coach = StringBuilder()
        if (analysed.isEmpty() && loadMistakes().isEmpty()) {
            coach.append("No analysis data yet. Run Chess.com batch analysis or review one game, " +
                "and your coach summary will appear here with exact numbers.")
        } else {
            if (avgAcc != null) coach.append("Accuracy ${avgAcc}% over ${analysed.size} analysed games. ")
            if (blPer != null) coach.append("Blunders: $blPer per game. ")
            weakestType()?.let { coach.append("Biggest leak: $it. ") }
            coach.append("\n\nToday: 15 min mistake puzzles, 1 lesson, 1 serious game + full review.")
        }
        addCard(analyseLayout, "🧠 AI Coach Summary", coach.toString())
        addCard(analyseLayout, "★ Game Review",
            "Analyse any game move by move: accuracy, Brilliant/Best/Mistake/Blunder symbols, best-move arrow, explanation, 10-step plan. Import PGN or FEN.",
            "Open Game Review") { showPage(Page.REVIEW) }
        addCard(analyseLayout, "♚ Chess.com Batch Analysis",
            (if (username.isEmpty()) "Enter username once. " else "Username: $username. ") +
                "Latest 100 games analysed automatically. Each game report + spot puzzles appear as soon as that game finishes - game 1, 2, 3...",
            "Analyse My Games") { showPage(Page.CHESSCOM) }
        addCard(analyseLayout, "📊 All-Time Stats",
            "Ratings, trends, colour split, openings, streaks and insights from ALL your Chess.com games, first game to today.",
            "Open Stats") { showPage(Page.STATS) }
        addCard(analyseLayout, "📊 Performance Comparison",
            "Radar of Opening, Tactics, Ending, Advantage Conversion, Resourcefulness and Time Management from your analysed games, with estimated peer comparison and interpretation per aspect.",
            "Open Performance Radar") { showPage(Page.PERFORMANCE) }
        // v8 duplicate audit: opening stats live only on the Stats page.
        // Opponent scouting is unique to Analyse and stays here.
        val allGames = parseStatGames(prefs.getString("stats_all_games_json", "") ?: "")
        if (allGames.isEmpty()) {
            addCard(analyseLayout, "⚔ Opponent Scouting",
                "Refresh All-Time Stats first. Then see who you face most, your score against them, and your nemesis.")
        } else {
            val byOpp = allGames.groupBy { it.opponent }.entries.sortedByDescending { it.value.size }
            val oppText = byOpp.take(8).joinToString("\n") { (name, gs) ->
                val w = gs.count { it.outcome == "Won" }; val l = gs.count { it.outcome == "Lost" }
                val d = gs.size - w - l
                "vs $name: ${gs.size} games, W$w L$l D$d, score ${scorePct(w, l, d)}%"
            }
            val nemesis = byOpp.filter { it.value.size >= 2 }.minByOrNull { (_, gs) ->
                scorePct(gs.count { it.outcome == "Won" }, gs.count { it.outcome == "Lost" },
                    gs.size - gs.count { it.outcome == "Won" } - gs.count { it.outcome == "Lost" })
            }
            addCard(analyseLayout, "⚔ Opponent Scouting",
                oppText + (nemesis?.let { "\n\nNemesis: ${it.key}. Review your losses against them, find the repeated mistake, then train it in Blunder Preventer." } ?: ""))
        }
    }

    private fun spotPuzzlesFor(r: BatchGameResult, gameNo: Int): List<Puzzle> {
        val opponent = if (r.userWhite) r.game.blackName else r.game.whiteName
        return r.analysis.newMistakes.sortedByDescending { it.cpLoss }.take(3).map { m ->
            Puzzle(
                "Spot Puzzle - Game $gameNo vs $opponent", m.fen, m.bestUci, m.type,
                "From this game: you played " + m.playedUci + " and lost " + m.cpLoss +
                    "cp. Find the best move now, on the spot, then continue best moves after each reply.",
                "In the game you played " + m.playedUci + ". The best move was " + m.bestUci +
                    ". Train this exact mistake now while it is fresh, then return to the live reports.",
                rating = (1550 + m.cpLoss / 2).coerceIn(1550, 2450),
                targetMoves = when { m.cpLoss >= 600 -> 10; m.cpLoss >= 300 -> 8; else -> 6 })
        }
    }

    private fun openSpotPuzzles(puzzles: List<Puzzle>) {
        if (puzzles.isEmpty()) return
        puzzleKind = PuzzleKind.NORMAL
        spotQueue.clear()
        spotQueue.addAll(puzzles.drop(1))
        loadPuzzle(puzzles.first(), true,
            "Spot puzzle from the game just analysed. Analysis continues in the background; " +
                "this puzzle is fully playable now." +
                if (spotQueue.isNotEmpty()) " ${spotQueue.size} more spot puzzle(s) queued after this." else "")
        showPage(Page.PUZZLES)
    }

    private fun backToGame() {
        clearReviewReplay()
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

    // ---------- Popups ----------

    private fun scrollToTop() {
        if (::scrollView.isInitialized) scrollView.post { scrollView.smoothScrollTo(0, 0) }
    }

    private fun showPopup(
        title: String,
        body: String,
        primaryLabel: String,
        onPrimary: () -> Unit,
        secondaryLabel: String? = null,
        onSecondary: (() -> Unit)? = null,
        bodyHeightDp: Int = 430
    ) {
        val bodyView = label(body, 15f, Color.parseColor("#F3F6FB"))
        bodyView.setLineSpacing(0f, 1.18f)
        showCustomPopup(title, bodyView, primaryLabel, onPrimary, secondaryLabel, onSecondary, bodyHeightDp)
    }

    private fun showCustomPopup(
        title: String,
        content: View,
        primaryLabel: String,
        onPrimary: () -> Unit,
        secondaryLabel: String? = null,
        onSecondary: (() -> Unit)? = null,
        contentHeightDp: Int = 430
    ) {
        if (isFinishing) return
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        container.background = glass(Color.parseColor("#0B1A2C"), Color.parseColor("#14B8A6"), 20f)
        container.setPadding(dp(18), dp(16), dp(18), dp(14))
        val titleView = label(title, 20f, Color.parseColor("#E3B341"), true)
        titleView.setPadding(0, 0, 0, dp(10))
        container.addView(titleView)
        val scroll = ScrollView(this)
        scroll.addView(content)
        container.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(contentHeightDp))
        )
        val dialog = AlertDialog.Builder(this).setView(container).create()
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(0, dp(12), 0, 0)
        if (secondaryLabel != null && onSecondary != null) {
            row.addView(actionButton(secondaryLabel) {
                dialog.dismiss()
                onSecondary()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        row.addView(actionButton(primaryLabel, true) {
            dialog.dismiss()
            onPrimary()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))
        container.addView(row)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
    }

    private fun editBox(hintText: String, initial: String, lines: Int): EditText {
        val e = EditText(this)
        e.hint = hintText
        e.setText(initial)
        e.setTextColor(Color.parseColor("#F3F6FB"))
        e.setHintTextColor(Color.parseColor("#8FA3BC"))
        e.textSize = 14f
        e.background = glass(Color.parseColor("#132A45"), Color.parseColor("#2A4E73"), 12f)
        e.setPadding(dp(12), dp(10), dp(12), dp(10))
        e.minLines = lines
        e.gravity = Gravity.TOP or Gravity.START
        if (lines > 1) {
            e.inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        return e
    }

    // ---------- Import: PGN / FEN / Chess.com ----------

    private data class ChessComGame(
        val pgn: String,
        val whiteName: String,
        val blackName: String,
        val whiteResult: String,
        val blackResult: String,
        val endTimeSec: Long,
        val timeClass: String,
        val url: String,
        val whiteRating: Int = 0,
        val blackRating: Int = 0
    )

    private fun parsePgn(pgnRaw: String): ImportedGame? = PgnParser.parsePgn(pgnRaw)

    private fun isValidFen(fen: String): Boolean = PgnParser.isValidFen(fen)

    private fun loadImportedGame(game: ImportedGame) {
        mode = Mode.PLAY
        historyStates.clear(); historyStates.addAll(game.states.map { it.copy() })
        historyMoves.clear(); historyMoves.addAll(game.moves)
        historySans.clear(); historySans.addAll(game.sans)
        gameState = game.finalState.copy()
        displayState = gameState
        lastMove = game.moves.lastOrNull()
        hintMove = null
        selectedSquare = -1
        gameOver = true
        gameResult = game.title + ". " + game.resultText
        reviewedHash = 0
        thinking = false
        manualOverride = false
        refresh()
    }

    private fun importPgnPopup() {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        val info = label(
            "Paste a PGN from Chess.com: open the game, tap Share, then Download PGN or Copy PGN. " +
                "No Chess.com login or password is needed. Choose your colour and the app reviews every move. " +
                "Your mistakes are saved and become puzzles.",
            14f, Color.parseColor("#A8B8CC")
        )
        info.setPadding(0, 0, 0, dp(10))
        container.addView(info)
        val edit = editBox("Paste PGN here, for example: 1. e4 e5 2. Nf3 Nc6 ...", "", 8)
        container.addView(edit)
        val pasteBtn = actionButton("Paste From Clipboard") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
            if (text.isNotEmpty()) edit.setText(text)
            else setStatus("Clipboard is empty. Copy the PGN first.")
        }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(10)
        pasteBtn.layoutParams = lp
        container.addView(pasteBtn)
        showCustomPopup(
            "Import PGN Review", container, "Review As White",
            { reviewPgnText(edit.text.toString(), analyseWhite = true) },
            "Review As Black",
            { reviewPgnText(edit.text.toString(), analyseWhite = false) },
            contentHeightDp = 430
        )
    }

    private fun reviewPgnText(pgn: String, analyseWhite: Boolean) {
        if (pgn.isBlank()) {
            setStatus("Paste a PGN first.")
            showTab(Tab.REVIEW)
            return
        }
        val game = parsePgn(pgn)
        if (game == null) {
            showPopup(
                "PGN Not Understood",
                "The app could not parse that PGN. Check that you pasted the full game moves, " +
                    "for example from Chess.com Share, then Download PGN. Headers like [White \"...\"] are fine. " +
                    "Variants such as Chess960 are not supported.",
                "OK", { showTab(Tab.REVIEW) }, bodyHeightDp = 220
            )
            return
        }
        whiteBottom = analyseWhite
        loadImportedGame(game)
        showTab(Tab.REVIEW)
        analyseInternal(
            game.states, game.moves, game.sans,
            analyseWhite = analyseWhite, analyseBoth = false,
            headerPrefix = "Imported game: " + game.title + "\n" + game.resultText +
                "\nReviewing your moves as " + (if (analyseWhite) "White" else "Black") + ".\n",
            dedupeKey = "pgn:" + pgn.hashCode() + ":" + analyseWhite
        )
    }

    private fun importFenPopup() {
        val container = LinearLayout(this)
        container.orientation = LinearLayout.VERTICAL
        val info = label(
            "Paste a FEN position. The app loads it on the board and analyses the best move, " +
                "evaluation and top candidate moves. After loading, tap pieces to explore moves for both sides, " +
                "and use Hint for the best move.",
            14f, Color.parseColor("#A8B8CC")
        )
        info.setPadding(0, 0, 0, dp(10))
        container.addView(info)
        val edit = editBox(
            "Paste FEN here",
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", 3
        )
        container.addView(edit)
        val pasteBtn = actionButton("Paste From Clipboard") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
            if (text.isNotEmpty()) edit.setText(text.trim())
            else setStatus("Clipboard is empty. Copy the FEN first.")
        }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(10)
        pasteBtn.layoutParams = lp
        container.addView(pasteBtn)
        showCustomPopup(
            "Import FEN Position", container, "Load And Analyse",
            { loadFen(edit.text.toString()) },
            "Cancel", { },
            contentHeightDp = 360
        )
    }

    private fun loadFen(fenRaw: String) {
        val fen = fenRaw.trim()
        if (!isValidFen(fen)) {
            showPopup(
                "Invalid FEN",
                "That FEN is not valid. It needs 8 ranks separated by /, one white king, one black king, " +
                    "and the side to move (w or b). Example:\n\n" +
                    "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "OK", { }, bodyHeightDp = 240
            )
            return
        }
        clearReviewReplay()
        mode = Mode.ANALYSIS
        displayState = ChessEngine.fromFen(fen)
        analysisHistory.clear()
        whiteBottom = displayState.whiteToMove
        lastMove = null
        hintMove = null
        selectedSquare = -1
        showTab(Tab.PLAY)
        refresh()
        scrollToTop()
        analyseFenPosition(displayState.copy(), fen)
    }

    private fun analyseFenPosition(state: ChessState, fen: String) {
        if (thinking) return
        thinking = true
        refresh()
        setStatus("Analysing position with deep engine search...")
        executor.execute {
            val ranked = ChessEngine.rankedMoves(state, 2000L, 32, contempt = 10)
            val hint = ChessEngine.hint(state, 1500L)
            val sb = StringBuilder()
            sb.append("Side to move: ").append(if (state.whiteToMove) "White" else "Black").append("\n")
            sb.append("Evaluation: ").append(formatEval(ChessEngine.evaluate(state)))
                .append(" (positive is better for White)\n\n")
            if (ranked.isEmpty()) {
                sb.append(
                    if (ChessEngine.inCheck(state, state.whiteToMove)) "Checkmate. No legal moves."
                    else "Stalemate. No legal moves."
                )
            } else {
                sb.append("Top candidate moves:\n")
                ranked.take(3).forEachIndexed { i, (move, score) ->
                    sb.append(i + 1).append(". ").append(ChessEngine.san(state, move))
                        .append("   eval ").append(formatEval(score))
                    ChessEngine.detectTactic(state, move)?.let { sb.append("   ").append(it).append("!") }
                    sb.append("\n")
                }
                val best = ranked[0].first
                sb.append("\nBest move: ").append(ChessEngine.san(state, best))
                    .append(" - ").append(explainHint(state, best))
                if (hint.tactic != null) sb.append("\nTactic: ").append(hint.tactic).append(".")
                sb.append("\n\nTap pieces on the board to explore. Hint gives the best move again. New Game exits analysis.")
            }
            sb.append("\n\nFEN:\n").append(fen)
            handler.post {
                thinking = false
                if (ranked.isNotEmpty()) hintMove = ranked[0].first
                refresh()
                setStatus("Position loaded. Best move arrow is shown.")
                showPopup("Position Analysis", sb.toString(), "Explore On Board",
                    { scrollToTop() }, "Play Vs AI From Here",
                    { playFromAnalysis(state) }, bodyHeightDp = 430)
            }
        }
    }

    private fun playFromAnalysis(state: ChessState) {
        mode = Mode.PLAY
        gameState = state.copy()
        displayState = gameState
        historyStates.clear()
        historyMoves.clear()
        historySans.clear()
        lastMove = null
        hintMove = null
        selectedSquare = -1
        gameOver = false
        gameResult = ""
        reviewedHash = 0
        manualOverride = false
        userWhite = state.whiteToMove
        whiteBottom = userWhite
        prefs.edit().putBoolean("user_white", userWhite).apply()
        updateSettingButtons()
        showTab(Tab.PLAY)
        refresh()
        scrollToTop()
        setStatus("Playing from imported position. You are " +
            (if (userWhite) "White" else "Black") + ". " + turnText())
    }

    private fun chessComPopup() {
        // v4: dedicated Chess.com batch analysis page.
        if (::chessComUserEdit.isInitialized) {
            chessComUserEdit.setText(prefs.getString("chesscom_username", "") ?: "")
        }
        showPage(Page.CHESSCOM)
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", "ZenChess/5.1 (Android; contact: app user)")
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.readText() ?: ""
            if (code == 404) throw IllegalStateException("NOT_FOUND")
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private data class BatchGameResult(
        val game: ChessComGame,
        val imported: ImportedGame,
        val userWhite: Boolean,
        val analysis: GameAnalysis
    )

    // v11 range helpers
    private fun analyseRange(): Pair<Int, Int> {
        var a = prefs.getInt("analyse_range_start", 1).coerceIn(1, 100)
        var b = prefs.getInt("analyse_range_end", 100).coerceIn(1, 100)
        if (a > b) { val t = a; a = b; b = t }
        return a to b
    }
    private fun setAnalyseRange(a: Int, b: Int) {
        if (::rangeStartBar.isInitialized) rangeStartBar.progress = (a - 1).coerceIn(0, 99)
        if (::rangeEndBar.isInitialized) rangeEndBar.progress = (b - 1).coerceIn(0, 99)
        syncAnalyseRange(true)
    }
    private fun syncAnalyseRange(fromStart: Boolean) {
        if (!::rangeStartBar.isInitialized || !::rangeEndBar.isInitialized) return
        var a = rangeStartBar.progress + 1
        var b = rangeEndBar.progress + 1
        if (a > b) { if (fromStart) b = a else a = b
            rangeStartBar.progress = a - 1; rangeEndBar.progress = b - 1 }
        prefs.edit().putInt("analyse_range_start", a).putInt("analyse_range_end", b).apply()
        val n = b - a + 1
        if (::rangeLabel.isInitialized)
            rangeLabel.text = "Analyse games $a-$b of latest 100  ($n game" + (if (n == 1) "" else "s") + ")"
        if (::analyseRangeButton.isInitialized)
            analyseRangeButton.text = "Analyse Games $a-$b"
    }

    // v11: PRACTICAL mistake on board - animate played vs best, then user
    // plays the best line from that exact position against the AI.
    private fun openMistakePractical(e: ReviewEntry, opponent: String) {
        val token = ++mistakeAnimToken
        clearReviewReplay()
        mode = Mode.PLAY; vsAi = true
        userWhite = e.whiteMoved; whiteBottom = e.whiteMoved
        gameState = e.stateBefore.copy(); displayState = gameState
        historyStates.clear(); historySans.clear(); historyMoves.clear()
        gameOver = false; gameResult = ""; selectedSquare = -1
        lastMove = null; hintMove = null; thinking = true // block input during animation
        showPage(Page.PLAY); scrollToTop(); refresh()
        val moveLabel = e.moveNumber.toString() + (if (e.whiteMoved) ". " else "... ") + e.san + " " + e.symbol
        turnView.text = "Mistake practical: $moveLabel vs $opponent"
        setStatus("Your position before $moveLabel. Watch: first your played move ${e.san}, then the best move ${e.bestSan}.")
        handler.postDelayed({
            if (token != mistakeAnimToken) return@postDelayed
            displayState = e.stateAfter.copy(); lastMove = e.played; hintMove = null; refresh()
            setStatus("You played ${e.san} ${e.symbol} - lost ${e.loss}cp. " + e.explanation)
        }, 1300L)
        handler.postDelayed({
            if (token != mistakeAnimToken) return@postDelayed
            displayState = e.stateBefore.copy(); lastMove = null; hintMove = e.best; refresh()
            setStatus("Best was ${e.bestSan} (cyan arrow). Watch it played...")
        }, 3400L)
        handler.postDelayed({
            if (token != mistakeAnimToken) return@postDelayed
            if (e.best != null) {
                displayState = ChessEngine.makeMove(e.stateBefore, e.best)
                lastMove = e.best; hintMove = null; refresh()
                setStatus("Best move ${e.bestSan} played. Now resetting - YOU play it and continue vs AI.")
            }
        }, 4700L)
        handler.postDelayed({
            if (token != mistakeAnimToken) return@postDelayed
            gameState = e.stateBefore.copy(); displayState = gameState
            lastMove = null; hintMove = e.best; selectedSquare = -1
            thinking = false; refresh()
            turnView.text = "Your turn: play ${e.bestSan} (or any move) vs AI"
            setStatus("PRACTICAL: play the best move ${e.bestSan} yourself (cyan arrow), then AI replies and you continue the best line from your mistake position vs $opponent." +
                (if (batchRunning) " AI reply may wait until batch analysis finishes/cancelled." else ""))
        }, 6400L)
    }

    // v11: mistake buttons for a game card (top mistakes, tap = board practical)
    private fun addMistakeButtons(card: LinearLayout, r: BatchGameResult) {
        val opponent = if (r.userWhite) r.game.blackName else r.game.whiteName
        val mistakes = r.analysis.entries
            .filter { it.whiteMoved == r.userWhite && it.loss > 100 }
            .sortedByDescending { it.loss }.take(5)
        if (mistakes.isEmpty()) return
        val head = label("⚠ Your mistakes - tap one to see it PRACTICALLY on the board and play the best line vs AI:",
            13f, Color.parseColor("#E3B341"), true)
        head.setPadding(0, dp(10), 0, dp(4)); card.addView(head)
        for (e in mistakes) {
            val b = actionButton(
                "▶ " + e.moveNumber + (if (e.whiteMoved) ". " else "... ") + e.san + " " + e.symbol +
                    " (-" + e.loss + "cp)  →  best " + e.bestSan + "  •  Play vs AI", true
            ) { openMistakePractical(e, opponent) }
            b.textSize = 12.5f
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(6); b.layoutParams = lp; card.addView(b)
        }
    }

    private fun fetchChessComGames(usernameRaw: String) {
        val username = usernameRaw.trim().lowercase()
        if (username.isEmpty() || username.any { it.isWhitespace() }) {
            showPage(Page.CHESSCOM)
            batchStatusView.text = "Type your Chess.com username exactly, without spaces. Password is never needed."
            return
        }
        if (batchRunning || thinking) {
            batchStatusView.text = "Analysis is already running. Wait or tap Cancel."
            return
        }
        prefs.edit().putString("chesscom_username", username).apply()
        batchCancelled = false
        batchRunning = true
        thinking = true
        showPage(Page.CHESSCOM)
        chessComLayout.removeAllViews()
        // v5.1: live area - running summary on top, one report card per finished game below.
        val liveHead = label("Live Game Reports", 17f, Color.parseColor("#E3B341"), true)
        liveHead.setPadding(0, dp(8), 0, dp(8)); chessComLayout.addView(liveHead)
        val summary = label(
            "Fetching games... Each game's report will appear here as soon as it is analysed: game 1, then 2, then 3.",
            14f, Color.parseColor("#F3F6FB"))
        summary.background = glass(Color.parseColor("#10233B"), Color.parseColor("#2A4E73"), 20f)
        summary.setPadding(dp(14), dp(12), dp(14), dp(12))
        val summaryLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        summaryLp.bottomMargin = dp(10); summary.layoutParams = summaryLp
        chessComLayout.addView(summary)
        liveSummaryView = summary
        val gamesBox = LinearLayout(this); gamesBox.orientation = LinearLayout.VERTICAL
        chessComLayout.addView(gamesBox)
        liveGamesLayout = gamesBox
        batchProgress.progress = 5
        batchStatusView.text = "Fetching latest games for $username from Chess.com public API..."
        refresh()
        executor.execute {
            try {
                val encoded = URLEncoder.encode(username, "UTF-8")
                val archivesJson = JSONObject(
                    httpGet("https://api.chess.com/pub/player/$encoded/games/archives"))
                val archives = archivesJson.optJSONArray("archives")
                if (archives == null || archives.length() == 0) throw IllegalStateException("NO_GAMES")
                val games = mutableListOf<ChessComGame>()
                val months = (0 until archives.length()).map { archives.getString(it) }
                    .takeLast(12).reversed()
                for (monthUrl in months) {
                    if (batchCancelled || games.size >= 100) break
                    val monthJson = JSONObject(httpGet(monthUrl))
                    val arr = monthJson.optJSONArray("games") ?: continue
                    for (i in 0 until arr.length()) {
                        val g = arr.getJSONObject(i)
                        val pgn = g.optString("pgn", "")
                        if (pgn.isBlank()) continue
                        val white = g.optJSONObject("white")
                        val black = g.optJSONObject("black")
                        games.add(ChessComGame(
                            pgn = pgn,
                            whiteName = white?.optString("username", "White") ?: "White",
                            blackName = black?.optString("username", "Black") ?: "Black",
                            whiteResult = white?.optString("result", "") ?: "",
                            blackResult = black?.optString("result", "") ?: "",
                            endTimeSec = g.optLong("end_time", 0L),
                            timeClass = g.optString("time_class", ""),
                            url = g.optString("url", ""),
                            whiteRating = white?.optInt("rating", 0) ?: 0,
                            blackRating = black?.optInt("rating", 0) ?: 0))
                    }
                }
                games.sortByDescending { it.endTimeSec }
                val (rangeStart, rangeEnd) = analyseRange()
                val top = games.take(100).drop(rangeStart - 1).take(rangeEnd - rangeStart + 1)
                if (top.isEmpty()) throw IllegalStateException("NO_GAMES")
                // ---- Batch analysis: ALL games, automatically ----
                val results = mutableListOf<BatchGameResult>()
                var skipped = 0
                for ((index, g) in top.withIndex()) {
                    if (batchCancelled) break
                    val imported = parsePgn(g.pgn)
                    if (imported == null) { skipped++; continue }
                    val userWhite = g.whiteName.equals(username, ignoreCase = true)
                    handler.post {
                        batchProgress.progress = 10 + (index * 85 / top.size)
                        batchStatusView.text = "Analysing game ${rangeStart + index} (range $rangeStart-$rangeEnd, ${index + 1} of ${top.size}): " +
                            imported.title + "\nThis runs automatically. You can cancel anytime."
                    }
                    val a = analyseGameData(
                        imported.states, imported.moves, imported.sans,
                        analyseWhite = userWhite, analyseBoth = false,
                        timeMsPerMove = 110L, shouldContinue = { !batchCancelled })
                    if (a == null) break
                    val result = BatchGameResult(g, imported, userWhite, a)
                    results.add(result)
                    // v8: first analysed batch game unlocks puzzles immediately,
                    // and its mistakes are saved now (dedupe makes final save safe).
                    handler.post {
                        markGameAnalysed()
                        val key = "chesscom:" + (if (g.url.isNotEmpty()) g.url else g.pgn.hashCode().toString())
                        val reviewed = (prefs.getStringSet("reviewed_keys", emptySet()) ?: emptySet()).toMutableSet()
                        if (key !in reviewed) {
                            reviewed.add(key)
                            prefs.edit().putStringSet("reviewed_keys", reviewed).apply()
                            val all = loadMistakes(); all.addAll(a.newMistakes); saveMistakes(all)
                        }
                    }
                    // v5.1: show this game's report immediately, update running aggregate.
                    val snapshot = ArrayList(results)
                    val doneCount = snapshot.size
                    val totalCount = top.size
                    handler.post {
                        appendLiveGameReport(username, result, rangeStart + doneCount - 1, rangeEnd)
                        updateLiveSummary(snapshot, totalCount)
                        batchProgress.progress = 10 + (doneCount * 85 / totalCount.coerceAtLeast(1))
                        batchStatusView.text = "Game ${rangeStart + doneCount - 1} report ready below ($doneCount of $totalCount in range). " +
                            "Tap it to review now; analysis continues in the background." +
                            (if (batchCancelled) "\nCancelling after current game..." else "")
                    }
                }
                val wasCancelled = batchCancelled
                handler.post {
                    batchRunning = false; thinking = false
                    batchProgress.progress = if (wasCancelled) batchProgress.progress else 100
                    refresh()
                    if (results.isEmpty()) {
                        batchStatusView.text = if (wasCancelled)
                            "Batch analysis cancelled. No report yet. Tap Analyse All Games to restart."
                        else "No analysable games found for $username. Variants such as Chess960 are skipped."
                    } else {
                        saveBatchMistakes(results)
                        batchStatusView.text = (if (wasCancelled) "Cancelled. Partial report from " else "Done. Report from ") +
                            results.size + " games" + (if (skipped > 0) " ($skipped skipped)" else "") + "."
                        buildBatchReport(username, results)
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    batchRunning = false; thinking = false; batchProgress.progress = 0
                    refresh()
                    val msg = when (e.message) {
                        "NOT_FOUND" -> "Chess.com username \"$username\" was not found. Check spelling. Password is never needed."
                        "NO_GAMES" -> "No finished games found for \"$username\" in the latest months. Play a game on Chess.com first, or use Import PGN in Review."
                        else -> "Could not fetch games. Check internet and try again, or use Import PGN in Review. (${e.message ?: "network error"})"
                    }
                    batchStatusView.text = msg
                }
            }
        }
    }

    // v5.1: one report card appended the moment a game finishes analysing.
    private fun appendLiveGameReport(username: String, r: BatchGameResult, done: Int, total: Int) {
        val box = liveGamesLayout ?: return
        val opponent = if (r.userWhite) r.game.blackName else r.game.whiteName
        val oppRating = if (r.userWhite) r.game.blackRating else r.game.whiteRating
        val outcome = outcomeOf(r)
        val date = if (r.game.endTimeSec > 0)
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(r.game.endTimeSec * 1000)) else ""
        val a = r.analysis
        val worst = worstUserEntry(r)
        val worstText = if (worst == null) "Worst move: none analysed."
        else "Worst move: " + worst.moveNumber + (if (worst.whiteMoved) ". " else "... ") +
            worst.san + " " + worst.symbol + " (loss " + worst.loss + "cp), best was " + worst.bestSan + "."
        val text = "Game $done of $total report ready\n" +
            "$date vs $opponent" + (if (oppRating > 0) " ($oppRating)" else "") +
            " - $outcome - ${r.game.timeClass} - you played " + (if (r.userWhite) "White" else "Black") + "\n" +
            "Accuracy ${a.accuracy}%  Blunders ${a.counts["Blunder"] ?: 0}  " +
            "Mistakes ${a.counts["Mistake"] ?: 0}  Inaccuracies ${a.counts["Inaccuracy"] ?: 0}  " +
            "Best ${a.counts["Best"] ?: 0}\n" +
            "Mistake: " + gameTopType(r) + "\n" + worstText + "\n" + gameImprovement(r) +
            (if (outcome == "Lost") "\n" + lossReason(r) else "") +
            "\nTap to review this game now (analysis continues in background)"
        val spots = spotPuzzlesFor(r, done)
        val card = cardBox()
        val head = label(text, 14f, Color.parseColor("#F3F6FB"))
        head.setLineSpacing(0f, 1.18f)
        card.addView(head)
        val btnRow = LinearLayout(this); btnRow.orientation = LinearLayout.HORIZONTAL
        btnRow.setPadding(0, dp(10), 0, 0)
        btnRow.addView(actionButton("Review Game") { openBatchGameReplay(username, r) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (spots.isNotEmpty()) {
            btnRow.addView(actionButton("▶ Spot Puzzles (${spots.size})", true) {
                openSpotPuzzles(spots)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))
        }
        card.addView(btnRow)
        addMistakeButtons(card, r)
        box.addView(card)
    }

    // v5.1: running aggregate over games finished so far, refreshed after each game.
    private fun updateLiveSummary(results: List<BatchGameResult>, total: Int) {
        val view = liveSummaryView ?: return
        val n = results.size
        if (n == 0) return
        val avgAcc = results.sumOf { it.analysis.accuracy } / n
        val wins = results.count { outcomeOf(it) == "Won" }
        val losses = results.count { outcomeOf(it) == "Lost" }
        val draws = n - wins - losses
        val blunders = results.sumOf { it.analysis.counts["Blunder"] ?: 0 }
        val mistakes = results.sumOf { it.analysis.counts["Mistake"] ?: 0 }
        val typeTotals = mutableMapOf<String, Int>()
        for (r in results) for ((k, v) in r.analysis.detailedTypes)
            typeTotals[k] = (typeTotals[k] ?: 0) + v
        val topTypes = typeTotals.entries.sortedByDescending { it.value }.take(3)
        val common = if (topTypes.isEmpty()) "Common mistakes so far: none over 100cp yet."
        else "Common mistakes so far: " + topTypes.joinToString(", ") { it.key + " x" + it.value } + "."
        view.text = "Analysed $n of $total games so far\n" +
            "Wins $wins   Losses $losses   Draws $draws   Average accuracy $avgAcc%\n" +
            "Blunders $blunders   Mistakes $mistakes   " +
            "(${(blunders * 10 / n) / 10.0} blunders/game)\n" + common + "\n" +
            "Full common-mistakes report, improvement plan and PDF come when all games finish. " +
            "Tap any finished game below to review it now."
    }

    private fun saveBatchMistakes(results: List<BatchGameResult>) {
        val reviewed = (prefs.getStringSet("reviewed_keys", emptySet()) ?: emptySet()).toMutableSet()
        val all = loadMistakes()
        var added = 0
        for (r in results) {
            val key = "chesscom:" + (if (r.game.url.isNotEmpty()) r.game.url else r.game.pgn.hashCode().toString())
            if (key !in reviewed) {
                reviewed.add(key)
                all.addAll(r.analysis.newMistakes)
                added += r.analysis.newMistakes.size
            }
        }
        prefs.edit().putStringSet("reviewed_keys", reviewed).apply()
        saveMistakes(all)
        if (added > 0) batchStatusView.text = batchStatusView.text.toString() +
            "\n$added new mistakes saved as puzzles."
    }

    private fun improvementPlan(topType: String?, weakestPhase: String?): String {
        val typeFix = when (topType) {
            "Hanging piece" -> "1. BLUNDER CHECK before every move: what is attacked, what checks/captures/threats exist? (Grandmaster Habits course)\n"
            "Missed tactic" -> "1. Scan CHECKS, CAPTURES, THREATS every move. Drill fork/pin/skewer puzzles daily. (Tactics Mastery course)\n"
            "Opening principle" -> "1. Develop knights/bishops, castle early, connect rooks. Learn ONE opening as White and Black. (Famous Openings course)\n"
            "Endgame technique" -> "1. Drill Lucena bridge, Philidor wall, opposition until automatic. (Endgames course)\n"
            "Positional / calculation" -> "1. List 2-3 candidate moves, calculate forcing lines to a quiet position. (Grandmaster Habits course)\n"
            else -> "1. Keep reviewing every game. Your mistake count is already low.\n"
        }
        val phaseFix = when (weakestPhase) {
            "Opening" -> "2. Weakest phase: OPENING. First 10 moves: centre, develop, castle. No queen raids, no rook-pawn pushes.\n"
            "Middlegame" -> "2. Weakest phase: MIDDLEGAME. Improve worst piece, find pawn breaks, attack weak squares.\n"
            "Endgame" -> "2. Weakest phase: ENDGAME. Activate king and rook, push passed pawns, use opposition.\n"
            else -> "2. Phases are balanced. Raise AI level and play longer games.\n"
        }
        return typeFix + phaseFix +
            "3. Solve your mistake puzzles below (weakest type first), 15-20 minutes daily.\n" +
            "4. Play 1 serious game daily vs AI, review it fully.\n" +
            "5. Re-run this batch analysis after 2 weeks. The top common mistake must fall."
    }


    private fun outcomeOf(r: BatchGameResult): String = when {
        r.userWhite && r.game.whiteResult == "win" -> "Won"
        !r.userWhite && r.game.blackResult == "win" -> "Won"
        r.game.whiteResult == "win" || r.game.blackResult == "win" -> "Lost"
        else -> "Draw"
    }

    private fun worstUserEntry(r: BatchGameResult): ReviewEntry? =
        r.analysis.entries.filter { it.whiteMoved == r.userWhite }.maxByOrNull { it.loss }

    private fun gameTopType(r: BatchGameResult): String =
        r.analysis.detailedTypes.entries.maxByOrNull { it.value }?.key ?: "No big mistake"

    private fun gameImprovement(r: BatchGameResult): String {
        val worst = worstUserEntry(r)
        return if (worst == null || worst.loss <= 100) "Needs improvement: keep accuracy, raise level."
        else "Needs improvement: " + gameTopType(r) + ". Worst move " + worst.moveNumber +
            (if (worst.whiteMoved) ". " else "... ") + worst.san + " " + worst.symbol +
            " (loss " + worst.loss + "cp), best was " + worst.bestSan + "."
    }

    private fun lossReason(r: BatchGameResult): String {
        val worst = worstUserEntry(r)
        val blunders = r.analysis.counts["Blunder"] ?: 0
        val mistakes = r.analysis.counts["Mistake"] ?: 0
        if (worst == null) return "No moves analysed."
        val dtype = detailedMistakeType(worst.stateBefore, worst.played, worst.best, worst.moveNumber)
        val phase = phaseOf(worst.stateBefore, worst.moveNumber)
        return "Why lost: " + dtype + " in the " + phase.lowercase() + ". Turning point move " +
            worst.moveNumber + (if (worst.whiteMoved) ". " else "... ") + worst.san + " " + worst.symbol +
            " lost " + worst.loss + "cp; best was " + worst.bestSan + ". " +
            "Game totals: $blunders blunders, $mistakes mistakes, accuracy ${r.analysis.accuracy}%."
    }

    private fun rememberList(sortedTypes: List<Map.Entry<String, Int>>, weakestPhase: String?): String {
        val lines = mutableListOf<String>()
        lines.add("□ Blunder check before EVERY move: checks, captures, threats. What is attacked?")
        for ((type, count) in sortedTypes.take(3)) {
            lines.add(when (type) {
                "Hanging piece" -> "□ Hanging piece ($count x): never leave a piece undefended. Capture the attacker or defend first."
                "Missed tactic" -> "□ Missed tactic ($count x): scan checks-captures-threats. Forks, pins, skewers before quiet moves."
                "Opening principle" -> "□ Opening ($count x): centre, develop knights/bishops, castle, connect rooks."
                "Endgame technique" -> "□ Endgame ($count x): king active, rook behind passed pawn, Lucena/Philidor/opposition."
                else -> "□ Calculation ($count x): 2-3 candidate moves, calculate forcing lines to quiet position."
            })
        }
        if (weakestPhase != null) lines.add("□ Weakest phase is $weakestPhase: slow down and double-check moves in that phase.")
        lines.add("□ Solve mistake puzzles daily, weakest type first. Review every game.")
        return lines.joinToString("\n")
    }

    // ---------- Personal improvement PDF ----------
    private fun buildPdfDocument(text: String): PdfDocument {
        val doc = PdfDocument()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val lines = mutableListOf<Pair<String, Boolean>>()
        for (raw in text.lines()) {
            val t = raw.trim()
            val heading = t.isNotEmpty() && t.length <= 70 &&
                (t == t.uppercase() || t.startsWith("ZEN CHESS") || t.startsWith("Personal"))
            if (t.isEmpty()) { lines.add("" to false); continue }
            var rest = t
            while (rest.length > 88) {
                var cut = rest.lastIndexOf(' ', 88)
                if (cut < 40) cut = 88
                lines.add(rest.substring(0, cut) to heading)
                rest = rest.substring(cut).trim()
            }
            lines.add(rest to heading)
        }
        var pageNo = 1
        var i = 0
        while (i < lines.size) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNo).create())
            val canvas = page.canvas
            var y = 52f
            while (i < lines.size && y < 790f) {
                val (line, heading) = lines[i]
                paint.textSize = if (heading) 15f else 11f
                paint.typeface = if (heading) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                paint.color = if (heading) Color.parseColor("#14532D") else Color.parseColor("#10233B")
                if (line.isNotEmpty()) canvas.drawText(line, 44f, y, paint)
                y += if (heading) 24f else 16f
                i++
            }
            paint.textSize = 9f; paint.typeface = Typeface.DEFAULT
            paint.color = Color.parseColor("#666666")
            canvas.drawText("Zen Chess personal improvement report - page $pageNo", 44f, 820f, paint)
            doc.finishPage(page)
            pageNo++
        }
        return doc
    }

    private fun generatePersonalPdf() {
        val text = lastReportText.ifEmpty { prefs.getString("batch_report_text", "") ?: "" }
        if (text.isBlank()) {
            batchStatusView.text = "Run Analyse All Games first. Then tap Generate My Improvement PDF."
            showPage(Page.CHESSCOM)
            return
        }
        try {
            val dir = getExternalFilesDir(null) ?: filesDir
            val file = File(dir, "ZenChess-Improvement-Report.pdf")
            val doc = buildPdfDocument(text)
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            batchStatusView.text = "PDF saved in app storage: " + file.name +
                "\nPrint dialog opening: choose Save as PDF or share."
            val pm = getSystemService(Context.PRINT_SERVICE) as PrintManager
            pm.print("Zen Chess Improvement Report", object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?, extras: Bundle?
                ) {
                    val info = PrintDocumentInfo.Builder("ZenChess-Improvement-Report.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build()
                    callback?.onLayoutFinished(info, true)
                }
                override fun onWrite(
                    pages: Array<PageRange>?, destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?, callback: WriteResultCallback?
                ) {
                    try {
                        val d = buildPdfDocument(text)
                        FileOutputStream(destination!!.fileDescriptor).use { d.writeTo(it) }
                        d.close()
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: IOException) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            }, null)
        } catch (e: Exception) {
            batchStatusView.text = "PDF generation failed: " + (e.message ?: "unknown error")
        }
    }

    private fun buildBatchReport(username: String, results: List<BatchGameResult>) {
        // Final report replaces the live list; completed games stay listed below.
        liveSummaryView = null; liveGamesLayout = null
        chessComLayout.removeAllViews()
        val n = results.size
        val avgAcc = results.sumOf { it.analysis.accuracy } / n
        fun totalCount(k: String) = results.sumOf { it.analysis.counts[k] ?: 0 }
        val blunders = totalCount("Blunder"); val mistakes = totalCount("Mistake")
        val inaccuracies = totalCount("Inaccuracy")
        val wins = results.count {
            if (it.userWhite) it.game.whiteResult == "win" else it.game.blackResult == "win" }
        val losses = results.count {
            if (it.userWhite) it.game.blackResult == "win" else it.game.whiteResult == "win" }
        val draws = n - wins - losses
        addCard(chessComLayout, "♚ Batch Report: $username",
            "Games analysed: $n   Wins $wins   Losses $losses   Draws $draws\n" +
                "Average accuracy: $avgAcc%\n" +
                "Per game average: ${(blunders * 10 / n) / 10.0} blunders, " +
                "${(mistakes * 10 / n) / 10.0} mistakes, ${(inaccuracies * 10 / n) / 10.0} inaccuracies\n" +
                "Totals: Brilliant !! ${totalCount("Brilliant")}   Excellent ! ${totalCount("Excellent")}   " +
                "Best ★ ${totalCount("Best")}   Good ✓ ${totalCount("Good")}\n" +
                "Inaccuracies ?! $inaccuracies   Mistakes ? $mistakes   Blunders ?? $blunders")
        // Common mistakes among ALL games
        val typeTotals = mutableMapOf<String, Int>()
        for (r in results) for ((k, v) in r.analysis.detailedTypes)
            typeTotals[k] = (typeTotals[k] ?: 0) + v
        val sortedTypes = typeTotals.entries.sortedByDescending { it.value }
        val maxType = sortedTypes.firstOrNull()?.value ?: 1
        val typeText = if (sortedTypes.isEmpty())
            "No mistakes over 100cp found. Excellent. Raise the level and play stronger opponents."
        else sortedTypes.joinToString("\n") {
            it.key + ": " + it.value + "  " + "█".repeat((it.value * 16 / maxType).coerceAtLeast(1))
        }
        addCard(chessComLayout, "⚠ Common Mistakes (All Games)", typeText +
            (sortedTypes.firstOrNull()?.let {
                "\n\nYour #1 repeated mistake: " + it.key + " (" + it.value + " times). Fix this first."
            } ?: ""))
        // Weakest phase by average loss per move
        val phaseLoss = mutableMapOf<String, Int>(); val phaseCount = mutableMapOf<String, Int>()
        for (r in results) {
            for ((k, v) in r.analysis.phaseLoss) phaseLoss[k] = (phaseLoss[k] ?: 0) + v
            for ((k, v) in r.analysis.phaseCount) phaseCount[k] = (phaseCount[k] ?: 0) + v
        }
        val phaseAvg = phaseCount.keys.associateWith {
            if ((phaseCount[it] ?: 0) == 0) 0 else (phaseLoss[it] ?: 0) / (phaseCount[it] ?: 1) }
        val weakestPhase = phaseAvg.maxByOrNull { it.value }?.key
        val phaseText = listOf("Opening", "Middlegame", "Endgame").joinToString("\n") { ph ->
            ph + ": avg loss " + (phaseAvg[ph] ?: 0) + "cp/move over " + (phaseCount[ph] ?: 0) + " moves" +
                (if (ph == weakestPhase) "   ← WEAKEST" else "")
        }
        addCard(chessComLayout, "◐ Weakest Phase", phaseText)
        // Missed attacks: tactic opportunities the best move had, user missed
        val missedByName = mutableMapOf<String, Int>()
        var missedGames = 0
        for (r in results) {
            var inGame = 0
            for (e in r.analysis.entries) {
                if (e.whiteMoved == r.userWhite && e.loss > 100 && e.best != null) {
                    val tactic = ChessEngine.detectTactic(e.stateBefore, e.best)
                    if (tactic != null) {
                        missedByName[tactic] = (missedByName[tactic] ?: 0) + 1
                        inGame++
                    }
                }
            }
            if (inGame > 0) missedGames++
        }
        val missedTotal = missedByName.values.sum()
        val missedText = if (missedTotal == 0)
            "No missed attacking tactics found. You are spotting checks, captures and threats well."
        else "You missed $missedTotal attacking tactic(s) in $missedGames of $n games.\n" +
            missedByName.entries.sortedByDescending { it.value }
                .joinToString("\n") { it.key + ": missed " + it.value + " time(s)" } +
            "\nFix: every move scan checks, captures, threats before quiet moves."
        addCard(chessComLayout, "⚔ Missed Attacks", missedText)
        // Lost games and why
        val lostGames = results.filter { outcomeOf(it) == "Lost" }
        val dateFmt0 = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val lostText = if (lostGames.isEmpty()) "No losses in these games. Keep it up."
        else lostGames.joinToString("\n\n") { r ->
            val opp = if (r.userWhite) r.game.blackName else r.game.whiteName
            val d = if (r.game.endTimeSec > 0) dateFmt0.format(Date(r.game.endTimeSec * 1000)) else ""
            "Lost vs $opp ($d, ${r.game.timeClass})\n" + lossReason(r)
        }
        addCard(chessComLayout, "✖ Games Lost And Why (${lostGames.size})", lostText)
        val remember = rememberList(sortedTypes, weakestPhase)
        prefs.edit().putString("batch_remember", remember).apply()
        addCard(chessComLayout, "📌 Improvements To Remember", remember)
        val topType = sortedTypes.firstOrNull()?.key
        addCard(chessComLayout, "▲ Your Improvement Plan",
            improvementPlan(topType, weakestPhase))
        // Per-game list, tap for replay
        val head = label("Games (tap one for move-by-move replay)", 17f, Color.parseColor("#E3B341"), true)
        head.setPadding(0, dp(8), 0, dp(8)); chessComLayout.addView(head)
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        for (r in results) {
            val opponent = if (r.userWhite) r.game.blackName else r.game.whiteName
            val outcome = when {
                r.userWhite && r.game.whiteResult == "win" -> "Won"
                !r.userWhite && r.game.blackResult == "win" -> "Won"
                r.game.whiteResult == "win" || r.game.blackResult == "win" -> "Lost"
                else -> "Draw"
            }
            val date = if (r.game.endTimeSec > 0) dateFmt.format(Date(r.game.endTimeSec * 1000)) else ""
            val a = r.analysis
            val text = "$date vs $opponent - $outcome - ${r.game.timeClass}\n" +
                "Accuracy ${a.accuracy}%  Blunders ${a.counts["Blunder"] ?: 0}  " +
                "Mistakes ${a.counts["Mistake"] ?: 0}  Best ${a.counts["Best"] ?: 0}\n" +
                "Mistake: " + gameTopType(r) + "\n" + gameImprovement(r) +
                (if (outcome == "Lost") "\n" + lossReason(r) else "") +
                "\nTap for separate game review replay"
            val spots = spotPuzzlesFor(r, results.indexOf(r) + 1)
            val card = cardBox()
            val head = label(text, 14f, Color.parseColor("#F3F6FB"))
            head.setLineSpacing(0f, 1.18f); card.addView(head)
            val btnRow = LinearLayout(this); btnRow.orientation = LinearLayout.HORIZONTAL
            btnRow.setPadding(0, dp(10), 0, 0)
            btnRow.addView(actionButton("Review Game") { openBatchGameReplay(username, r) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (spots.isNotEmpty()) {
                btnRow.addView(actionButton("▶ Spot Puzzles (${spots.size})", true) {
                    openSpotPuzzles(spots)
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f))
            }
            card.addView(btnRow)
            addMistakeButtons(card, r)
            chessComLayout.addView(card)
        }
        val report = StringBuilder()
        report.append("ZEN CHESS\nPersonal Improvement Report: $username\n")
        report.append("Games analysed: $n  Wins $wins  Losses $losses  Draws $draws\n")
        report.append("Average accuracy: $avgAcc%\n")
        report.append("Blunders $blunders  Mistakes $mistakes  Inaccuracies $inaccuracies\n\n")
        report.append("COMMON MISTAKES (ALL GAMES)\n").append(typeText).append("\n\n")
        report.append("WEAKEST PHASE\n").append(phaseText).append("\n\n")
        report.append("MISSED ATTACKS\n").append(missedText).append("\n\n")
        report.append("GAMES LOST AND WHY\n").append(lostText).append("\n\n")
        report.append("IMPROVEMENTS TO REMEMBER\n").append(remember).append("\n\n")
        report.append("IMPROVEMENT PLAN\n").append(improvementPlan(topType, weakestPhase)).append("\n\n")
        report.append("PER-GAME SUMMARY\n")
        for (r in results) {
            val opp = if (r.userWhite) r.game.blackName else r.game.whiteName
            report.append(outcomeOf(r)).append(" vs ").append(opp)
                .append("  accuracy ").append(r.analysis.accuracy).append("%")
                .append("  mistake: ").append(gameTopType(r)).append("\n")
                .append(gameImprovement(r)).append("\n")
            if (outcomeOf(r) == "Lost") report.append(lossReason(r)).append("\n")
            report.append("\n")
        }
        lastReportText = report.toString()
        prefs.edit().putString("batch_report_text", lastReportText).apply()
        saveAnalysedStats(username, results)
        // Do not yank the user out of a game replay they opened during the batch.
        if (page == Page.CHESSCOM) scrollToTop()
    }

    private fun openBatchGameReplay(username: String, r: BatchGameResult) {
        whiteBottom = r.userWhite
        loadImportedGame(r.imported)
        // v5.1: batch may still be running on the engine thread; keep the busy
        // flag so other engine actions wait, while replay viewing works now.
        if (batchRunning) thinking = true
        reviewEntries = r.analysis.entries
        buildReviewMoveList()
        fun c(k: String) = r.analysis.counts[k] ?: 0
        reviewView.text = "FULL GAME REVIEW: all ${r.analysis.entries.size} moves.\n" +
            "Chess.com game: " + r.imported.title + "\n" + r.imported.resultText +
            "\nYour accuracy: ${r.analysis.accuracy}%   Blunders ??: ${c("Blunder")}   " +
            "Mistakes ?: ${c("Mistake")}   Best ★: ${c("Best")}\n" +
            "Replay with Prev / Next under the board. Cyan arrow = best move.\n" +
            (if (batchRunning)
                "Batch analysis continues in the background. 10-Step Plan works after it finishes or you cancel it.\n"
            else "") +
            "\n" + r.analysis.moveText
        showPage(Page.REVIEW)
        if (r.analysis.entries.isNotEmpty()) showReviewReplay(0)
    }

    private fun reviewChessComGame(username: String, g: ChessComGame) {
        val game = parsePgn(g.pgn)
        if (game == null) {
            showPopup("Game Not Understood",
                "This game could not be parsed. It may be a variant such as Chess960. " +
                    "Try another game, or paste its PGN with Import PGN.",
                "OK", { }, bodyHeightDp = 200)
            return
        }
        val userIsWhite = g.whiteName.equals(username, ignoreCase = true)
        whiteBottom = userIsWhite
        loadImportedGame(game)
        showTab(Tab.REVIEW)
        analyseInternal(
            game.states, game.moves, game.sans,
            analyseWhite = userIsWhite, analyseBoth = false,
            headerPrefix = "Chess.com game: " + game.title + "\n" + game.resultText +
                "\nReviewing your moves as " + (if (userIsWhite) "White" else "Black") +
                " (" + username + ").\n",
            dedupeKey = "chesscom:" + (if (g.url.isNotEmpty()) g.url else g.pgn.hashCode().toString())
        )
    }


    // ---------- v5 Stats: all-time, better than Chess.com stats ----------
    private data class RatingStat(
        val label: String, val icon: String, val current: Int, val best: Int,
        val wins: Int, val losses: Int, val draws: Int
    )
    private data class StatGame(
        val endTime: Long, val timeClass: String, val userWhite: Boolean,
        val outcome: String, val userRating: Int, val oppRating: Int,
        val opponent: String, val opening: String, val eco: String
    )
    private data class AnalysedStat(
        val endTime: Long, val timeClass: String, val userWhite: Boolean,
        val outcome: String, val accuracy: Int, val blunders: Int,
        val mistakes: Int, val userRating: Int,
        val phaseLoss: Map<String, Int>, val phaseCount: Map<String, Int>,
        // v10 radar signals; defaults keep old cached batches readable.
        val hadAdvantage: Boolean = false,
        val hadDisadvantage: Boolean = false,
        val detailedTypes: Map<String, Int> = emptyMap()
    )

    private fun pct(part: Int, total: Int): Int =
        if (total <= 0) 0 else (part * 100 + total / 2) / total
    private fun scorePct(w: Int, l: Int, d: Int): Int {
        val t = w + l + d
        return if (t <= 0) 0 else ((w * 100 + d * 50) / t)
    }
    private fun fmtDate(sec: Long): String =
        if (sec <= 0) "unknown date" else SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(sec * 1000))

    private fun openingFromPgn(pgn: String): Pair<String, String> {
        fun header(name: String): String =
            Regex("\\[" + name + "\\s+\"([^\"]*)\"\\]").find(pgn)?.groupValues?.get(1) ?: ""
        val eco = header("ECO")
        val openingHeader = header("Opening")
        if (openingHeader.isNotBlank()) return openingHeader to eco
        val ecoUrl = header("ECOUrl")
        if (ecoUrl.isNotBlank()) {
            var slug = ecoUrl.substringAfterLast("/openings/", ecoUrl.substringAfterLast("/"))
            slug = slug.replace("-", " ").trim()
            // Drop trailing move tokens like "3. Nf3" fragments from slug text.
            val words = slug.split(" ").filter { it.isNotBlank() }
            val kept = mutableListOf<String>()
            for (w in words) {
                if (w.matches(Regex("\\d+\\..*"))) break
                kept.add(w)
            }
            val name = kept.take(6).joinToString(" ").trim()
            if (name.isNotBlank()) return name to eco
        }
        // Fallback: first moves from movetext.
        val movesText = Regex("\\[[^\\]]*\\]").replace(pgn, " ")
            .replace(Regex("\\{[^}]*\\}"), " ")
        val tokens = movesText.split(Regex("\\s+")).map {
            it.replace(Regex("^\\d+\\.(\\.\\.)?"), "")
        }.filter { it.isNotBlank() && it !in setOf("1-0", "0-1", "1/2-1/2", "*") }
        val first = tokens.take(4).joinToString(" ")
        return (if (first.isBlank()) "Unknown opening" else "Moves: $first") to eco
    }

    private fun saveAnalysedStats(username: String, results: List<BatchGameResult>) {
        try {
            val prevRaw = prefs.getString("stats_analysed_json", "") ?: ""
            val prevUser = prefs.getString("stats_analysed_user", "") ?: ""
            if (prevRaw.isNotBlank() && prevUser == username) {
                val prev = parseAnalysedStats(prevRaw)
                if (prev.isNotEmpty()) {
                    val summary = JSONObject()
                    summary.put("games", prev.size)
                    summary.put("accuracy", prev.sumOf { it.accuracy } / prev.size)
                    summary.put("blundersPer", prev.sumOf { it.blunders } * 10 / prev.size)
                    summary.put("mistakesPer", prev.sumOf { it.mistakes } * 10 / prev.size)
                    summary.put("at", prefs.getLong("stats_analysed_at", 0L))
                    prefs.edit().putString("stats_prev_batch", summary.toString()).apply()
                }
            }
            val arr = JSONArray()
            for (r in results) {
                val o = JSONObject()
                o.put("t", r.game.endTimeSec); o.put("c", r.game.timeClass)
                o.put("w", if (r.userWhite) 1 else 0); o.put("o", outcomeOf(r))
                o.put("a", r.analysis.accuracy)
                o.put("b", r.analysis.counts["Blunder"] ?: 0)
                o.put("m", r.analysis.counts["Mistake"] ?: 0)
                o.put("r", if (r.userWhite) r.game.whiteRating else r.game.blackRating)
                val pl = JSONObject(); for ((k, v) in r.analysis.phaseLoss) pl.put(k, v)
                val pc = JSONObject(); for ((k, v) in r.analysis.phaseCount) pc.put(k, v)
                o.put("pl", pl); o.put("pc", pc)
                o.put("adv", if (r.analysis.hadAdvantage) 1 else 0)
                o.put("dis", if (r.analysis.hadDisadvantage) 1 else 0)
                val dt = JSONObject(); for ((k, v) in r.analysis.detailedTypes) dt.put(k, v)
                o.put("dt", dt)
                arr.put(o)
            }
            prefs.edit()
                .putString("stats_analysed_json", arr.toString())
                .putString("stats_analysed_user", username)
                .putLong("stats_analysed_at", System.currentTimeMillis() / 1000)
                .apply()
        } catch (e: Exception) { /* stats cache is best-effort */ }
    }

    private fun parseAnalysedStats(raw: String): List<AnalysedStat> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                fun mapOf(key: String): Map<String, Int> {
                    val j = o.optJSONObject(key) ?: return emptyMap()
                    val m = mutableMapOf<String, Int>()
                    val keys = j.keys()
                    while (keys.hasNext()) { val k = keys.next(); m[k] = j.optInt(k, 0) }
                    return m
                }
                AnalysedStat(
                    o.optLong("t", 0), o.optString("c", ""), o.optInt("w", 1) == 1,
                    o.optString("o", "Draw"), o.optInt("a", 0), o.optInt("b", 0),
                    o.optInt("m", 0), o.optInt("r", 0), mapOf("pl"), mapOf("pc"),
                    o.optInt("adv", 0) == 1, o.optInt("dis", 0) == 1, mapOf("dt"))
            }.sortedBy { it.endTime }
        } catch (e: Exception) { emptyList() }
    }

    private fun parseStatGames(raw: String): List<StatGame> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StatGame(
                    o.optLong("t", 0), o.optString("c", ""), o.optInt("w", 1) == 1,
                    o.optString("o", "Draw"), o.optInt("r", 0), o.optInt("p", 0),
                    o.optString("n", "?"), o.optString("g", "Unknown opening"),
                    o.optString("e", ""))
            }.sortedBy { it.endTime }
        } catch (e: Exception) { emptyList() }
    }

    private fun parseRatingStats(raw: String): List<RatingStat> {
        if (raw.isBlank()) return emptyList()
        return try {
            val root = JSONObject(raw)
            val defs = listOf(
                Triple("chess_rapid", "Rapid", "♜"),
                Triple("chess_blitz", "Blitz", "♞"),
                Triple("chess_bullet", "Bullet", "♟"),
                Triple("chess_daily", "Daily", "♝"))
            defs.mapNotNull { (key, label, icon) ->
                val node = root.optJSONObject(key) ?: return@mapNotNull null
                val last = node.optJSONObject("last")
                val best = node.optJSONObject("best")
                val record = node.optJSONObject("record")
                RatingStat(label, icon,
                    last?.optInt("rating", 0) ?: 0,
                    best?.optInt("rating", 0) ?: 0,
                    record?.optInt("win", 0) ?: 0,
                    record?.optInt("loss", 0) ?: 0,
                    record?.optInt("draw", 0) ?: 0)
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun fetchAllStats(usernameRaw: String) {
        val username = usernameRaw.trim().lowercase()
        if (username.isEmpty() || username.any { it.isWhitespace() }) {
            statsStatusView.text = "Type your Chess.com username exactly, without spaces. Password is never needed."
            return
        }
        if (statsRunning) { statsStatusView.text = "Stats fetch is already running. Wait or tap Cancel."; return }
        if (batchRunning) { statsStatusView.text = "Batch analysis is running. Wait for it, then refresh stats."; return }
        prefs.edit().putString("chesscom_username", username).apply()
        if (::chessComUserEdit.isInitialized) chessComUserEdit.setText(username)
        statsCancelled = false
        statsRunning = true
        statsProgress.progress = 3
        statsStatusView.text = "Fetching ratings and profile for $username..."
        executor.execute {
            try {
                val encoded = URLEncoder.encode(username, "UTF-8")
                val profileRaw = try {
                    httpGet("https://api.chess.com/pub/player/$encoded")
                } catch (e: Exception) { if (e.message == "NOT_FOUND") throw e else "" }
                val statsRaw = httpGet("https://api.chess.com/pub/player/$encoded/stats")
                handler.post {
                    prefs.edit()
                        .putString("stats_profile_json", profileRaw)
                        .putString("stats_ratings_json", statsRaw)
                        .putString("stats_user", username)
                        .putLong("stats_ratings_at", System.currentTimeMillis() / 1000)
                        .apply()
                    statsProgress.progress = 10
                    statsStatusView.text = "Ratings saved. Now fetching ALL archive months from your first game..."
                    buildStats()
                }
                val archivesJson = JSONObject(
                    httpGet("https://api.chess.com/pub/player/$encoded/games/archives"))
                val archives = archivesJson.optJSONArray("archives")
                val months = if (archives == null) emptyList()
                    else (0 until archives.length()).map { archives.getString(it) }
                val games = mutableListOf<StatGame>()
                var skipped = 0
                for ((mi, monthUrl) in months.withIndex()) {
                    if (statsCancelled) break
                    val monthJson = JSONObject(httpGet(monthUrl))
                    val arr = monthJson.optJSONArray("games")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val g = arr.getJSONObject(i)
                            val rules = g.optString("rules", "chess")
                            if (rules.isNotBlank() && rules != "chess") { skipped++; continue }
                            val white = g.optJSONObject("white")
                            val black = g.optJSONObject("black")
                            val whiteName = white?.optString("username", "") ?: ""
                            val blackName = black?.optString("username", "") ?: ""
                            val userWhite = whiteName.equals(username, ignoreCase = true)
                            val userBlack = blackName.equals(username, ignoreCase = true)
                            if (!userWhite && !userBlack) { skipped++; continue }
                            val whiteResult = white?.optString("result", "") ?: ""
                            val blackResult = black?.optString("result", "") ?: ""
                            val outcome = when {
                                userWhite && whiteResult == "win" -> "Won"
                                userBlack && blackResult == "win" -> "Won"
                                whiteResult == "win" || blackResult == "win" -> "Lost"
                                else -> "Draw"
                            }
                            val (opening, eco) = openingFromPgn(g.optString("pgn", ""))
                            games.add(StatGame(
                                endTime = g.optLong("end_time", 0L),
                                timeClass = g.optString("time_class", ""),
                                userWhite = userWhite,
                                outcome = outcome,
                                userRating = if (userWhite) white?.optInt("rating", 0) ?: 0
                                    else black?.optInt("rating", 0) ?: 0,
                                oppRating = if (userWhite) black?.optInt("rating", 0) ?: 0
                                    else white?.optInt("rating", 0) ?: 0,
                                opponent = if (userWhite) blackName else whiteName,
                                opening = opening, eco = eco))
                        }
                    }
                    val doneMonths = mi + 1
                    handler.post {
                        statsProgress.progress = 10 + (doneMonths * 88 / months.size.coerceAtLeast(1))
                        statsStatusView.text = "Fetching all games: month $doneMonths of ${months.size} " +
                            "(${games.size} games so far)..."
                    }
                }
                val wasCancelled = statsCancelled
                games.sortBy { it.endTime }
                // Cache compactly. Very large accounts: keep every game summary;
                // each record is tiny (metadata only, no PGN stored).
                val arr = JSONArray()
                for (g in games) {
                    val o = JSONObject()
                    o.put("t", g.endTime); o.put("c", g.timeClass)
                    o.put("w", if (g.userWhite) 1 else 0); o.put("o", g.outcome)
                    o.put("r", g.userRating); o.put("p", g.oppRating)
                    o.put("n", g.opponent); o.put("g", g.opening); o.put("e", g.eco)
                    arr.put(o)
                }
                handler.post {
                    statsRunning = false
                    if (games.isNotEmpty() && !wasCancelled) {
                        prefs.edit()
                            .putString("stats_all_games_json", arr.toString())
                            .putString("stats_all_user", username)
                            .putLong("stats_all_at", System.currentTimeMillis() / 1000)
                            .putInt("stats_all_months", months.size)
                            .apply()
                    }
                    statsProgress.progress = if (wasCancelled) statsProgress.progress else 100
                    statsStatusView.text = when {
                        wasCancelled -> "Cancelled. Showing previous cached stats. Tap Refresh to fetch all months again."
                        games.isEmpty() -> "No finished standard games found for $username yet. Play a game on Chess.com first."
                        else -> "Done. ${games.size} games from ${months.size} archive months" +
                            (if (skipped > 0) " ($skipped variant/other games skipped)" else "") +
                            ". First game: ${fmtDate(games.first().endTime)}."
                    }
                    buildStats()
                }
            } catch (e: Exception) {
                handler.post {
                    statsRunning = false; statsProgress.progress = 0
                    statsStatusView.text = when (e.message) {
                        "NOT_FOUND" -> "Chess.com username \"$username\" was not found. Check spelling. Password is never needed."
                        else -> "Could not fetch stats. Check internet and try again. Cached stats below still work. (${e.message ?: "network error"})"
                    }
                    buildStats()
                }
            }
        }
    }

    private fun addChartCard(parent: LinearLayout, title: String, body: String, chart: View, heightDp: Int) {
        val c = cardBox()
        c.addView(label(title, 17f, Color.parseColor("#E3B341"), true))
        if (body.isNotEmpty()) {
            val b = label(body, 14f, Color.parseColor("#F3F6FB"))
            b.setLineSpacing(0f, 1.2f); b.setPadding(0, dp(6), 0, dp(6)); c.addView(b)
        }
        chart.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp))
        c.addView(chart)
        parent.addView(c)
    }

    private fun wld(games: List<StatGame>): Triple<Int, Int, Int> = Triple(
        games.count { it.outcome == "Won" },
        games.count { it.outcome == "Lost" },
        games.count { it.outcome == "Draw" })

    private fun buildStats() {
        if (!::statsLayout.isInitialized) return
        statsLayout.removeAllViews()
        val savedUser = prefs.getString("chesscom_username", "") ?: ""
        if (::statsUserEdit.isInitialized && statsUserEdit.text.toString().isBlank() && savedUser.isNotBlank()) {
            statsUserEdit.setText(savedUser)
        }
        val username = (prefs.getString("stats_user", "") ?: "").ifBlank { savedUser }
        val ratings = if ((prefs.getString("stats_user", "") ?: "") == username)
            parseRatingStats(prefs.getString("stats_ratings_json", "") ?: "") else emptyList()
        val allGames = if ((prefs.getString("stats_all_user", "") ?: "") == username)
            parseStatGames(prefs.getString("stats_all_games_json", "") ?: "") else emptyList()
        val analysed = if ((prefs.getString("stats_analysed_user", "") ?: "") == username)
            parseAnalysedStats(prefs.getString("stats_analysed_json", "") ?: "") else emptyList()

        if (username.isBlank()) {
            addCard(statsLayout, "📊 Your All-Time Stats",
                "Type your Chess.com username above and tap Refresh All-Time Stats.\n" +
                    "You will see rating cards, all-time record, rating trend, colour split, openings, " +
                    "time-class breakdown, streaks, best win, worst loss and clear improvement insights.\n" +
                    "Password is NEVER needed.")
            return
        }
        // Profile header
        var profileLine = "Username: $username"
        try {
            val prof = JSONObject(prefs.getString("stats_profile_json", "") ?: "{}")
            val name = prof.optString("name", "")
            val joined = prof.optLong("joined", 0L)
            val country = prof.optString("country", "").substringAfterLast("/")
            if (name.isNotBlank()) profileLine += "\nName: $name"
            if (joined > 0) profileLine += "\nJoined Chess.com: " + fmtDate(joined)
            if (country.isNotBlank()) profileLine += "   Country: $country"
        } catch (e: Exception) { /* profile is optional */ }
        if (allGames.isNotEmpty()) {
            val (w, l, d) = wld(allGames)
            profileLine += "\nALL-TIME: ${allGames.size} games since ${fmtDate(allGames.first().endTime)}" +
                "\nWins $w   Losses $l   Draws $d   Score ${scorePct(w, l, d)}%   Win rate ${pct(w, allGames.size)}%"
            val fetchedAt = prefs.getLong("stats_all_at", 0L)
            if (fetchedAt > 0) profileLine += "\nCached: " + fmtDate(fetchedAt) +
                " from " + prefs.getInt("stats_all_months", 0) + " archive months. Refresh for newest games."
        } else {
            profileLine += "\nTap Refresh All-Time Stats to fetch every archive month from your first game."
        }
        addCard(statsLayout, "♚ $username", profileLine)

        // Rating cards with donut
        if (ratings.isEmpty()) {
            addCard(statsLayout, "♜ Ratings",
                "No rating data cached yet. Tap Refresh All-Time Stats (internet needed once, then cached).")
        } else {
            for (r in ratings) {
                val total = r.wins + r.losses + r.draws
                val body = if (total == 0 && r.current == 0) "No rated games yet. Play one game in this format."
                    else "Current rating: ${r.current}    Best: ${r.best}\n" +
                        "Wins ${r.wins}   Losses ${r.losses}   Draws ${r.draws}   Games $total\n" +
                        "Win rate ${pct(r.wins, total)}%   Score ${scorePct(r.wins, r.losses, r.draws)}%   " +
                        "Green = wins, Red = losses, Grey = draws"
                addChartCard(statsLayout, r.icon + " " + r.label + "  " + r.current, body,
                    DonutView(this, r.wins, r.losses, r.draws), 120)
            }
            // Tactics + Puzzle Rush
            try {
                val root = JSONObject(prefs.getString("stats_ratings_json", "") ?: "{}")
                val tactics = root.optJSONObject("tactics")
                val rush = root.optJSONObject("puzzle_rush")
                val tHigh = tactics?.optJSONObject("highest")?.optInt("rating", 0) ?: 0
                val tLow = tactics?.optJSONObject("lowest")?.optInt("rating", 0) ?: 0
                val rushBest = rush?.optJSONObject("best")
                val rushScore = rushBest?.optInt("score", 0) ?: 0
                val rushAttempts = rushBest?.optInt("total_attempts", 0) ?: 0
                if (tHigh > 0 || rushScore > 0) {
                    addCard(statsLayout, "🧩 Tactics & Puzzle Rush",
                        (if (tHigh > 0) "Tactics rating best: $tHigh" +
                            (if (tLow > 0) "   (lowest $tLow)" else "") + "\n" else "") +
                            (if (rushScore > 0) "Puzzle Rush best score: $rushScore" +
                                (if (rushAttempts > 0) " in $rushAttempts attempts" else "") else ""))
                }
            } catch (e: Exception) { /* optional */ }
        }

        if (allGames.isEmpty()) {
            addCard(statsLayout, "📈 All-Time Trends",
                "After Refresh, this page shows rating trend from your first game, colour split, " +
                    "openings, time classes, streaks, best win and worst loss — from ALL games, not just recent ones.",
                "Refresh All-Time Stats") { fetchAllStats(username) }
        } else {
            // Rating trend: most-played time class, chronological
            val byClass = allGames.groupBy { it.timeClass.ifBlank { "other" } }
            val mainClass = byClass.entries.maxByOrNull { it.value.size }?.key ?: "rapid"
            val trendGames = (byClass[mainClass] ?: emptyList()).filter { it.userRating > 0 }
            if (trendGames.size >= 2) {
                val firstR = trendGames.first().userRating
                val lastR = trendGames.last().userRating
                val peak = trendGames.maxOf { it.userRating }
                val change = lastR - firstR
                addChartCard(statsLayout,
                    "📈 Rating Trend: " + mainClass.replaceFirstChar { it.uppercase() },
                    "First recorded: $firstR (${fmtDate(trendGames.first().endTime)})   Latest: $lastR   Peak: $peak\n" +
                        "Change: " + (if (change >= 0) "+$change" else "$change") +
                        " over ${trendGames.size} $mainClass games. Oldest left, newest right.",
                    TrendView(this, trendGames.map { it.userRating.toFloat() }, "#E3B341", 0), 150)
            }
            // Last 40 vs previous 40 score
            if (allGames.size >= 20) {
                val recent = allGames.takeLast(40)
                val before = allGames.dropLast(recent.size).takeLast(40)
                fun sc(gs: List<StatGame>): Int { val (w, l, d) = wld(gs); return scorePct(w, l, d) }
                val body = "Latest ${recent.size} games score: ${sc(recent)}%" +
                    (if (before.isNotEmpty()) "\nPrevious ${before.size} games score: ${sc(before)}%" +
                        "\nChange: " + (sc(recent) - sc(before)) + " points" else "")
                addCard(statsLayout, "▲ Recent Form (All Games)", body)
            }
            // Colour split
            val whiteGames = allGames.filter { it.userWhite }
            val blackGames = allGames.filter { !it.userWhite }
            fun colourLine(name: String, gs: List<StatGame>): String {
                val (w, l, d) = wld(gs)
                return "$name: ${gs.size} games   W $w  L $l  D $d   Score ${scorePct(w, l, d)}%"
            }
            val (ww, wl, wd) = wld(whiteGames); val (bw, bl, bd) = wld(blackGames)
            addChartCard(statsLayout, "◐ Wins By Colour",
                colourLine("As White", whiteGames) + "\n" + colourLine("As Black", blackGames) +
                    "\nBars show score % (win = 100, draw = 50).",
                BarsView(this, listOf(
                    "White" to scorePct(ww, wl, wd).toFloat(),
                    "Black" to scorePct(bw, bl, bd).toFloat()), "#14B8A6", "%"), 130)
            // Openings
            val byOpening = allGames.groupBy { it.opening }
                .entries.filter { it.value.size >= 2 }
                .sortedWith(compareBy<Map.Entry<String, List<StatGame>>> {
                    val (w, l, d) = wld(it.value); scorePct(w, l, d)
                }.thenByDescending { it.value.size })
            if (byOpening.isNotEmpty()) {
                val lines = byOpening.take(10).joinToString("\n") { (name, gs) ->
                    val (w, l, d) = wld(gs)
                    val eco = gs.firstOrNull { it.eco.isNotBlank() }?.eco ?: ""
                    (if (eco.isNotBlank()) "$eco " else "") + name.take(44) +
                        "\n   ${gs.size} games  W $w L $l D $d  Score ${scorePct(w, l, d)}%"
                }
                addCard(statsLayout, "♝ Openings: Weakest First (All Games)",
                    lines + "\n\nFix the top opening first: learn its main plan in Courses, or switch to a simpler system.")
                val bestOpening = byOpening.maxByOrNull {
                    val (w, l, d) = wld(it.value); scorePct(w, l, d) * 100 + it.value.size }
                if (bestOpening != null) {
                    val (w, l, d) = wld(bestOpening.value)
                    addCard(statsLayout, "★ Your Best Opening",
                        bestOpening.key + "\n${bestOpening.value.size} games  W $w L $l D $d  Score ${scorePct(w, l, d)}%\n" +
                            "Keep playing this. Deepen it instead of learning many new openings.")
                }
            }
            // Time class breakdown
            val classLines = byClass.entries.sortedByDescending { it.value.size }.joinToString("\n") { (tc, gs) ->
                val (w, l, d) = wld(gs)
                val latest = gs.lastOrNull { it.userRating > 0 }?.userRating ?: 0
                tc.replaceFirstChar { it.uppercase() } + ": ${gs.size} games  W $w L $l D $d  " +
                    "Score ${scorePct(w, l, d)}%" + (if (latest > 0) "  Latest rating $latest" else "")
            }
            addChartCard(statsLayout, "⏱ Time Class Breakdown", classLines,
                BarsView(this, byClass.entries.sortedByDescending { it.value.size }.map { (tc, gs) ->
                    val (w, l, d) = wld(gs)
                    tc.take(7) to scorePct(w, l, d).toFloat()
                }, "#6EE7B7", "%"), 150)
            // Streaks
            var longestWin = 0; var curWin = 0; var longestUnbeaten = 0; var curUnbeaten = 0
            var longestLoss = 0; var curLoss = 0
            for (g in allGames) {
                if (g.outcome == "Won") { curWin++; curUnbeaten++; curLoss = 0 }
                else if (g.outcome == "Draw") { curWin = 0; curUnbeaten++; curLoss = 0 }
                else { curWin = 0; curUnbeaten = 0; curLoss++ }
                longestWin = maxOf(longestWin, curWin)
                longestUnbeaten = maxOf(longestUnbeaten, curUnbeaten)
                longestLoss = maxOf(longestLoss, curLoss)
            }
            val lastOutcome = allGames.last().outcome
            var currentStreak = 0
            for (g in allGames.reversed()) {
                if (g.outcome == lastOutcome) currentStreak++ else break
            }
            addCard(statsLayout, "🔥 Streaks (All Games)",
                "Current streak: $currentStreak x $lastOutcome\n" +
                    "Longest winning streak: $longestWin\n" +
                    "Longest unbeaten streak: $longestUnbeaten\n" +
                    "Longest losing streak: $longestLoss" +
                    (if (lastOutcome == "Lost" && currentStreak >= 3)
                        "\nTilt warning: stop, solve puzzles, then play one slow game." else ""))
            // Best win / worst loss
            val bestWin = allGames.filter { it.outcome == "Won" && it.oppRating > 0 }
                .maxByOrNull { it.oppRating }
            val worstLoss = allGames.filter { it.outcome == "Lost" && it.oppRating > 0 }
                .minByOrNull { it.oppRating }
            val bwText = StringBuilder()
            if (bestWin != null) bwText.append("★ Best win: beat ${bestWin.opponent} (${bestWin.oppRating}) on " +
                fmtDate(bestWin.endTime) + ", " + bestWin.timeClass + ", " + bestWin.opening +
                ". Your rating then: ${bestWin.userRating}.")
            if (worstLoss != null) {
                if (bwText.isNotEmpty()) bwText.append("\n\n")
                bwText.append("✖ Worst loss: lost to ${worstLoss.opponent} (${worstLoss.oppRating}) on " +
                    fmtDate(worstLoss.endTime) + ", " + worstLoss.timeClass + ", " + worstLoss.opening +
                    ". Your rating then: ${worstLoss.userRating}. Usually one blunder decides these games.")
            }
            if (bwText.isNotEmpty()) addCard(statsLayout, "★ Best Win / Worst Loss", bwText.toString())
        }

        // Engine-analysed latest 100: accuracy, blunders, phase
        if (analysed.isEmpty()) {
            addCard(statsLayout, "🎯 Accuracy & Blunders (Engine)",
                "Run Analyse All Games on the Chess.com page (latest 100 games, about 10-15 minutes). " +
                    "Then this section shows accuracy trend, blunders per game and weakest phase.",
                "Analyse Latest 100 Games") { showPage(Page.CHESSCOM) }
        } else {
            val avgAcc = analysed.sumOf { it.accuracy } / analysed.size
            val blPer = analysed.sumOf { it.blunders } * 10 / analysed.size / 10.0
            val miPer = analysed.sumOf { it.mistakes } * 10 / analysed.size / 10.0
            addChartCard(statsLayout, "🎯 Accuracy Trend (Latest ${analysed.size} Analysed)",
                "Average accuracy: $avgAcc%   Blunders/game: $blPer   Mistakes/game: $miPer\n" +
                    "Oldest analysed game left, newest right.",
                TrendView(this, analysed.map { it.accuracy.toFloat() }, "#14B8A6", 0), 150)
            addChartCard(statsLayout, "⚠ Blunders Per Game",
                "Each bar is one analysed game. Tall bars = blunder games. " +
                    "Blunder check before every move cuts these first.",
                BarsView(this, analysed.mapIndexed { i, a -> (i + 1).toString() to a.blunders.toFloat() },
                    "#FF9100", ""), 140)
            val phaseLoss = mutableMapOf<String, Int>(); val phaseCount = mutableMapOf<String, Int>()
            for (a in analysed) {
                for ((k, v) in a.phaseLoss) phaseLoss[k] = (phaseLoss[k] ?: 0) + v
                for ((k, v) in a.phaseCount) phaseCount[k] = (phaseCount[k] ?: 0) + v
            }
            val phases = listOf("Opening", "Middlegame", "Endgame")
            val phaseAvg = phases.associateWith {
                if ((phaseCount[it] ?: 0) == 0) 0 else (phaseLoss[it] ?: 0) / (phaseCount[it] ?: 1) }
            val weakest = phaseAvg.maxByOrNull { it.value }?.key
            addChartCard(statsLayout, "◐ Weakness By Phase (Engine)",
                phases.joinToString("\n") { ph ->
                    ph + ": avg loss " + (phaseAvg[ph] ?: 0) + "cp/move" +
                        (if (ph == weakest) "   ← WEAKEST" else "")
                },
                BarsView(this, phases.map { it.take(4) to (phaseAvg[it] ?: 0).toFloat() },
                    "#FFD600", "cp"), 140)
            // Improvement vs previous batch
            val prevRaw = prefs.getString("stats_prev_batch", "") ?: ""
            if (prevRaw.isNotBlank()) {
                try {
                    val prev = JSONObject(prevRaw)
                    val prevAcc = prev.optInt("accuracy", 0)
                    val prevBl = prev.optInt("blundersPer", 0) / 10.0
                    val accChange = avgAcc - prevAcc
                    addCard(statsLayout, "▲ Improvement Vs Previous Batch",
                        "Accuracy: $prevAcc% → $avgAcc% (" +
                            (if (accChange >= 0) "+$accChange" else "$accChange") + ")\n" +
                            "Blunders/game: $prevBl → $blPer\n" +
                            "Previous batch: ${prev.optInt("games", 0)} games. " +
                            "Re-run batch analysis after 2 weeks of training and compare again.")
                } catch (e: Exception) { /* optional */ }
            } else {
                addCard(statsLayout, "▲ Improvement Vs Previous Batch",
                    "This is your first saved batch. Train 2 weeks, re-run Analyse All Games, " +
                        "and this card will show accuracy and blunders change.")
            }
        }

        // Insights: better than Chess.com stats
        val insights = mutableListOf<String>()
        val rated = ratings.filter { it.current > 0 && (it.wins + it.losses + it.draws) > 0 }
        if (rated.size >= 2) {
            val strong = rated.maxByOrNull { it.current }!!
            val weak = rated.minByOrNull { it.current }!!
            if (strong.label != weak.label) {
                insights.add("• ${strong.label} is your strongest format (${strong.current}). " +
                    "${weak.label} is ${strong.current - weak.current} points lower (${weak.current}) — " +
                    "time pressure is costing you. Play slower games and drill tactics daily.")
            }
        }
        if (allGames.isNotEmpty()) {
            val whiteGames = allGames.filter { it.userWhite }
            val blackGames = allGames.filter { !it.userWhite }
            val (ww, wl, wd) = wld(whiteGames); val (bw, bl, bd) = wld(blackGames)
            val wScore = scorePct(ww, wl, wd); val bScore = scorePct(bw, bl, bd)
            if (whiteGames.size >= 10 && blackGames.size >= 10 && abs(wScore - bScore) >= 10) {
                insights.add(if (wScore > bScore)
                    "• You score $wScore% as White but only $bScore% as Black. Learn ONE solid Black defence and stick to it."
                    else "• You score $bScore% as Black but only $wScore% as White. Learn ONE White opening system deeply.")
            }
            val weakOpening = allGames.groupBy { it.opening }.entries
                .filter { it.value.size >= 3 }
                .minByOrNull { val (w, l, d) = wld(it.value); scorePct(w, l, d) }
            if (weakOpening != null) {
                val (w, l, d) = wld(weakOpening.value)
                if (scorePct(w, l, d) < 40) insights.add(
                    "• Opening leak: ${weakOpening.key} scores only ${scorePct(w, l, d)}% in ${weakOpening.value.size} games. " +
                        "Study its main plan or stop playing into it.")
            }
            val drawRate = pct(allGames.count { it.outcome == "Draw" }, allGames.size)
            if (allGames.size >= 30 && drawRate < 5) insights.add(
                "• Draw rate is only $drawRate%. In equal endgames, trade into a draw instead of pushing and losing.")
        }
        if (analysed.size >= 10) {
            val half = analysed.size / 2
            val firstAcc = analysed.take(half).sumOf { it.accuracy } / half.coerceAtLeast(1)
            val lastAcc = analysed.takeLast(half).sumOf { it.accuracy } / half.coerceAtLeast(1)
            if (abs(lastAcc - firstAcc) >= 3) insights.add(if (lastAcc > firstAcc)
                "• Accuracy is rising: $firstAcc% → $lastAcc% across analysed games. Keep the same training."
                else "• Accuracy is falling: $firstAcc% → $lastAcc%. Slow down, blunder-check every move, play fewer faster games.")
            val blPer = analysed.sumOf { it.blunders }.toDouble() / analysed.size
            if (blPer >= 1.5) insights.add(
                "• Blunders are your #1 leak (${(blPer * 10).toInt() / 10.0}/game). Checks-captures-threats scan before every move.")
            else if (blPer <= 0.5) insights.add(
                "• Blunder control is good (${(blPer * 10).toInt() / 10.0}/game). Next gain: opening depth and endgame technique.")
        }
        if (insights.isEmpty()) insights.add(
            "• Refresh all-time stats and run the latest-100 batch analysis. Insights will appear here with exact fixes.")
        addCard(statsLayout, "💡 Zen Insights (What To Fix First)",
            insights.joinToString("\n\n"))
    }


    // ---------- v10 Performance Comparison radar ----------

    private data class AspectScore(
        val name: String, val score: Int, val peer: Int,
        val detail: String, val fix: String, val courseIndex: Int
    )

    private fun buildPerformance() {
        if (!::performanceLayout.isInitialized) return
        performanceLayout.removeAllViews()
        val username = (prefs.getString("stats_analysed_user", "") ?: "")
            .ifBlank { prefs.getString("chesscom_username", "") ?: "" }
        val analysed = parseAnalysedStats(prefs.getString("stats_analysed_json", "") ?: "")
        val ratings = parseRatingStats(prefs.getString("stats_ratings_json", "") ?: "")
        val allGames = parseStatGames(prefs.getString("stats_all_games_json", "") ?: "")
        if (analysed.isEmpty()) {
            addCard(performanceLayout, "📊 Performance Comparison",
                "No analysed games yet. Run Chess.com batch analysis (latest 100 games) and this page " +
                    "builds your radar from real analysed data: Opening, Tactics, Ending, Advantage " +
                    "Conversion, Resourcefulness and Time Management.\n\n" +
                    "Peer comparison will be an ESTIMATE from your rating range, clearly labelled. " +
                    "No fake peer data is claimed.",
                "Analyse My Games") { showPage(Page.CHESSCOM) }
            val mistakes = loadMistakes()
            if (mistakes.isNotEmpty()) {
                val byType = mistakes.groupBy { it.type }.entries.sortedByDescending { it.value.size }
                addCard(performanceLayout, "Recorded Mistakes So Far",
                    byType.joinToString("\n") { it.key + ": " + it.value.size } +
                        "\n\nBatch analysis unlocks the full 6-aspect radar with percentages.")
            }
            return
        }
        // Rating used only to estimate the peer band.
        val rapidRating = ratings.firstOrNull { it.label == "Rapid" && it.current > 0 }?.current ?: 0
        val analysedRating = analysed.map { it.userRating }.filter { it > 0 }
            .takeIf { it.isNotEmpty() }?.average()?.toInt() ?: 0
        val latestRating = allGames.lastOrNull { it.userRating > 0 }?.userRating ?: 0
        val rating = when {
            rapidRating > 0 -> rapidRating
            analysedRating > 0 -> analysedRating
            latestRating > 0 -> latestRating
            else -> 1200
        }
        val ratingLow = (rating / 100) * 100
        val ratingHigh = ratingLow + 100
        fun peerBase(offset: Int): Int =
            (35 + (rating - 800) / 25 + offset).coerceIn(30, 88)
        fun phaseScore(phase: String): Pair<Int, String> {
            var loss = 0; var count = 0
            for (a in analysed) {
                loss += a.phaseLoss[phase] ?: 0
                count += a.phaseCount[phase] ?: 0
            }
            if (count == 0) return 50 to "No $phase moves in analysed data yet; score is a neutral placeholder."
            val avg = loss / count
            return (100 - avg / 4).coerceIn(5, 98) to
                "Average loss ${avg}cp/move over $count analysed $phase moves in ${analysed.size} games."
        }
        val avgAcc = analysed.sumOf { it.accuracy } / analysed.size
        val blPer = analysed.sumOf { it.blunders }.toDouble() / analysed.size
        val miPer = analysed.sumOf { it.mistakes }.toDouble() / analysed.size
        val tacticsScore = (100 - blPer * 16 - miPer * 7).toInt().coerceIn(5, 98)
        val missedTactics = analysed.sumOf { it.detailedTypes["Missed tactic"] ?: 0 }
        val hanging = analysed.sumOf { it.detailedTypes["Hanging piece"] ?: 0 }
        val advGames = analysed.filter { it.hadAdvantage }
        val disGames = analysed.filter { it.hadDisadvantage }
        val wins = analysed.count { it.outcome == "Won" }
        val draws = analysed.count { it.outcome == "Draw" }
        val conversionScore: Int
        val conversionDetail: String
        if (advGames.isNotEmpty()) {
            val converted = advGames.count { it.outcome == "Won" }
            conversionScore = pct(converted, advGames.size).coerceIn(5, 98)
            conversionDetail = "Won $converted of ${advGames.size} games where you reached a clear " +
                "advantage (+200cp or more in engine analysis)."
        } else {
            conversionScore = scorePct(wins, analysed.size - wins - draws, draws).coerceIn(5, 98)
            conversionDetail = "No clear-advantage games recorded in this batch yet (older batches " +
                "before v10 have no advantage signal). Score uses overall analysed score % as fallback. " +
                "Re-run batch analysis for exact conversion data."
        }
        val resourceScore: Int
        val resourceDetail: String
        if (disGames.isNotEmpty()) {
            val saved = disGames.count { it.outcome != "Lost" }
            resourceScore = pct(saved, disGames.size).coerceIn(5, 98)
            resourceDetail = "Saved $saved of ${disGames.size} games where you were clearly worse " +
                "(-200cp or less): win or draw instead of loss."
        } else {
            resourceScore = pct(wins + draws, analysed.size).coerceIn(5, 98)
            resourceDetail = "No clearly-worse games recorded in this batch yet (older batches " +
                "before v10 have no disadvantage signal). Score uses unbeaten % as fallback. " +
                "Re-run batch analysis for exact resourcefulness data."
        }
        val fast = analysed.filter { it.timeClass == "bullet" || it.timeClass == "blitz" }
        val slow = analysed.filter { it.timeClass == "rapid" || it.timeClass == "daily" }
        val timeScore: Int
        val timeDetail: String
        if (fast.size >= 3 && slow.size >= 3) {
            val fastAcc = fast.sumOf { it.accuracy } / fast.size
            val slowAcc = slow.sumOf { it.accuracy } / slow.size
            val fastBl = fast.sumOf { it.blunders }.toDouble() / fast.size
            timeScore = (fastAcc - fastBl * 6 + (fastAcc - slowAcc)).toInt().coerceIn(5, 98)
            timeDetail = "Fast formats (${fast.size} blitz/bullet): accuracy $fastAcc%, " +
                "${(fastBl * 10).toInt() / 10.0} blunders/game. Slow formats (${slow.size} rapid/daily): " +
                "accuracy $slowAcc%. Small gap = good time management."
        } else if (fast.size >= 3) {
            val fastAcc = fast.sumOf { it.accuracy } / fast.size
            val fastBl = fast.sumOf { it.blunders }.toDouble() / fast.size
            timeScore = (fastAcc - fastBl * 6).toInt().coerceIn(5, 98)
            timeDetail = "Based on ${fast.size} fast games: accuracy $fastAcc%, " +
                "${(fastBl * 10).toInt() / 10.0} blunders/game. Play rapid games for a fast-vs-slow comparison."
        } else if (slow.isNotEmpty()) {
            val slowAcc = slow.sumOf { it.accuracy } / slow.size
            val slowBl = slow.sumOf { it.blunders }.toDouble() / slow.size
            timeScore = (slowAcc - slowBl * 4).toInt().coerceIn(5, 98)
            timeDetail = "Based on ${slow.size} slow games: accuracy $slowAcc%, " +
                "${(slowBl * 10).toInt() / 10.0} blunders/game. No fast-format sample yet."
        } else {
            timeScore = (avgAcc - blPer * 6).toInt().coerceIn(5, 98)
            timeDetail = "Time class not recorded for these games. Score uses overall accuracy " +
                "$avgAcc% minus blunder penalty. Re-run batch analysis for exact time data."
        }
        val (openingScore, openingDetail) = phaseScore("Opening")
        val (endingScore, endingDetail) = phaseScore("Endgame")
        val aspects = listOf(
            AspectScore("Opening", openingScore, peerBase(2), openingDetail,
                "Develop, castle, connect rooks, one opening system deeply.", 8),
            AspectScore("Tactics", tacticsScore, peerBase(0),
                "${(blPer * 10).toInt() / 10.0} blunders and ${(miPer * 10).toInt() / 10.0} mistakes per game" +
                    (if (missedTactics + hanging > 0)
                        "; missed tactics $missedTactics, hanging pieces $hanging in analysed games." else "."),
                "Checks-captures-threats scan every move; train mistake puzzles daily.", 1),
            AspectScore("Ending", endingScore, peerBase(-3), endingDetail,
                "Lucena, Philidor, opposition and active rook until automatic.", 12),
            AspectScore("Advantage Conversion", conversionScore, peerBase(-1), conversionDetail,
                "Trade queens when ahead, restrict counterplay, convert with technique.", 10),
            AspectScore("Resourcefulness", resourceScore, peerBase(-4), resourceDetail,
                "When worse: create threats, keep pieces, fight for fortress and perpetual check.", 13),
            AspectScore("Time Management", timeScore, peerBase(-2), timeDetail,
                "Spend time on critical moves, move fast in known positions, blunder-check before flagging.", 4)
        )
        val weakest = aspects.minByOrNull { it.score - it.peer }
        addChartCard(performanceLayout, "📊 Performance Comparison",
            "Rating range: $ratingLow-$ratingHigh" +
                (if (username.isNotBlank()) "   @$username" else "") +
                "\nBased on ${analysed.size} analysed games. Blue/green = you. Grey = peers (ESTIMATE " +
                "from rating range, not measured peer games).\n" +
                aspects.joinToString("\n") {
                    it.name + ": " + it.score + "%  (peer estimate " + it.peer + "%)" +
                        (if (it == weakest) "   ← TRAIN FIRST" else "")
                },
            RadarView(this, aspects.map { it.score }, aspects.map { it.peer }), 330)
        addCard(performanceLayout, "Interpretation",
            (if (username.isNotBlank()) "@$username performance from analysed games. " else "") +
                "Average accuracy $avgAcc% over ${analysed.size} games. " +
                (weakest?.let {
                    "Biggest gap vs peer estimate: ${it.name} (${it.score}% vs ${it.peer}%). " +
                        "Fix: ${it.fix}"
                } ?: ""))
        for (a in aspects) {
            val verdict = when {
                a.score >= a.peer + 8 -> "✔ Ahead of peer estimate"
                a.score >= a.peer - 7 -> "≈ Around peer estimate"
                else -> "✖ Behind peer estimate: train this"
            }
            val course = Content.courses.getOrNull(a.courseIndex)
            addCard(performanceLayout, a.name + ": " + a.score + "%",
                verdict + " (peer estimate " + a.peer + "%)\n" + a.detail +
                    "\nFix: " + a.fix +
                    (course?.let { "\nLinked study: " + it.title } ?: ""),
                "Review: Train This Aspect") {
                if (puzzlesUnlocked()) startPuzzle(PuzzleKind.NORMAL)
                else showPage(Page.ANALYSE)
            }
            if (course != null) {
                val linkRow = LinearLayout(this); linkRow.orientation = LinearLayout.HORIZONTAL
                linkRow.addView(actionButton("Open Linked Lesson: " + course.title) {
                    openLesson(a.courseIndex, 0, course.lessons[0])
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                performanceLayout.addView(linkRow)
            }
        }
        addCard(performanceLayout, "How Scores Are Calculated",
            "Opening/Ending: 100 minus average centipawn loss per move divided by 4.\n" +
                "Tactics: 100 minus blunder and mistake penalties per game.\n" +
                "Advantage Conversion: win % after reaching +200cp.\n" +
                "Resourcefulness: saved % after reaching -200cp.\n" +
                "Time Management: fast-format accuracy and blunders vs slow formats.\n" +
                "Peer % is an estimate from rating range only. Re-run batch analysis after training: " +
                "your shape must grow, especially the weakest aspect.")
    }


    // ---------- Courses ----------

    // ---------- v10 Studies / Training Library ----------

    private fun courseCategory(course: Course): String = when (course.title) {
        "Famous Openings", "Openings II" -> "Openings"
        "Tactics Mastery", "Middlegame Plans" -> "Middlegame"
        "Endgames", "Endgames II" -> "Endgames"
        "Strategy", "Positional Play" -> "Positional"
        "Famous Games", "Famous Players Tactics", "Master Games II" -> "Master Games"
        else -> "Other"
    }

    private data class MyStudy(
        val title: String, val fen: String, val bestUci: String, val type: String
    )

    private fun loadMyStudies(): MutableList<MyStudy> {
        val raw = prefs.getString("my_studies", "") ?: ""
        if (raw.isEmpty()) return mutableListOf()
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split("|")
            if (p.size < 4) null else MyStudy(p[0], p[1], p[2], p[3])
        }.toMutableList()
    }

    private fun saveMyStudies(list: List<MyStudy>) {
        val raw = list.takeLast(60).joinToString("\n") {
            listOf(it.title, it.fen, it.bestUci, it.type).joinToString("|")
        }
        prefs.edit().putString("my_studies", raw).apply()
    }

    private fun buildCourses() {
        coursesLayout.removeAllViews()
        val done = prefs.getStringSet("lessons_done", emptySet()) ?: emptySet()
        val bookmarks = (prefs.getStringSet("bookmarked_courses", emptySet()) ?: emptySet()).toMutableSet()
        val total = totalLessons()
        val completed = done.size
        val categories = listOf("All", "Openings", "Middlegame", "Endgames",
            "Positional", "Master Games", "Other", "Bookmarked", "My Studies")
        fun lessonCount(cat: String): Int = when (cat) {
            "All" -> total
            "Bookmarked" -> Content.courses.filter { it.title in bookmarks }.sumOf { it.lessons.size }
            "My Studies" -> loadMyStudies().size
            else -> Content.courses.filter { courseCategory(it) == cat }.sumOf { it.lessons.size }
        }
        val intro = label(
            "TRAINING LIBRARY\n" +
                "Structured studies grouped by opening, middlegame, endgame, positional play, " +
                "master games and more. Bookmark any course to find it later under Bookmarked.\n" +
                Content.courses.size + " courses • " + total + " lessons • " +
                Knowledge.chapters.size + " knowledge chapters\n" +
                "Progress: $completed / $total lessons.  " + barText(completed, total),
            14f, Color.parseColor("#F3F6FB")
        )
        intro.setPadding(0, 0, 0, dp(10))
        coursesLayout.addView(intro)
        // Search modules by title or description
        val searchEdit = editBox("Search modules by title or description...", studySearch, 1)
        coursesLayout.addView(searchEdit)
        val searchRow = LinearLayout(this); searchRow.orientation = LinearLayout.HORIZONTAL
        searchRow.setPadding(0, dp(8), 0, dp(4))
        searchRow.addView(actionButton("🔎 Search Studies", true) {
            studySearch = searchEdit.text.toString().trim()
            buildCourses(); scrollToTop()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f))
        searchRow.addView(actionButton("Clear") {
            studySearch = ""; studyCategory = "All"
            buildCourses(); scrollToTop()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        coursesLayout.addView(searchRow)
        // Category jump-to chips with counts (two per row)
        val jumpTitle = label("JUMP TO", 12f, Color.parseColor("#6EE7B7"), true)
        jumpTitle.setPadding(0, dp(8), 0, dp(6)); coursesLayout.addView(jumpTitle)
        var chipRow: LinearLayout? = null
        categories.forEachIndexed { i, cat ->
            if (i % 2 == 0) {
                chipRow = LinearLayout(this); chipRow!!.orientation = LinearLayout.HORIZONTAL
                chipRow!!.setPadding(0, 0, 0, dp(6)); coursesLayout.addView(chipRow)
            }
            val active = studyCategory == cat
            val chip = actionButton(
                (if (active) "● " else "") + cat + "  " + lessonCount(cat), active) {
                studyCategory = cat
                buildCourses(); scrollToTop()
            }
            chip.textSize = 13f
            chipRow!!.addView(chip,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        // Themed practices: one theme per day, filtered lessons
        addCard(coursesLayout, "🎯 Themed Practices",
            "Pick one theme today. Lessons matching the theme are filtered below. " +
                "Play every lesson move on the board: reading alone teaches half.")
        val themes = listOf("Fork", "Pin", "Lucena", "Sacrifice", "Restriction",
            "Calculation", "Opening", "Endgame")
        var themeRow: LinearLayout? = null
        themes.forEachIndexed { i, theme ->
            if (i % 2 == 0) {
                themeRow = LinearLayout(this); themeRow!!.orientation = LinearLayout.HORIZONTAL
                themeRow!!.setPadding(0, 0, 0, dp(6)); coursesLayout.addView(themeRow)
            }
            val tb = actionButton(theme + " Practice") {
                studySearch = theme; studyCategory = "All"
                buildCourses(); scrollToTop()
            }
            tb.textSize = 13f
            themeRow!!.addView(tb,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        // Techniques entry lives only in Learn.
        addCard(coursesLayout, "♜ Techniques & Knowledge",
            Knowledge.chapters.size.toString() + " grandmaster chapters, readable inside the app. " +
                "Knowledge only - puzzles are in Train.",
            "Read Techniques") { buildTechniques(); showPage(Page.TECHNIQUES) }
        // My Studies view
        if (studyCategory == "My Studies") {
            val studies = loadMyStudies()
            addCard(coursesLayout, "📓 My Studies",
                if (studies.isEmpty())
                    "No saved studies yet. Save your own mistake positions as a study and replay them " +
                        "as long puzzles with lessons."
                else studies.size.toString() + " saved mistake positions. Tap one to replay it " +
                        "as a long puzzle: find best moves, then read the lesson.",
                "Save My Mistakes As Study") {
                    val mistakes = loadMistakes().sortedByDescending { it.cpLoss }.take(20)
                    if (mistakes.isEmpty()) {
                        setStatus("No recorded mistakes yet. Analyse a game first, then save your study.")
                    } else {
                        val existing = loadMyStudies()
                        var added = 0
                        for (m in mistakes) {
                            val title = m.type + " mistake (" + m.cpLoss + "cp)"
                            if (existing.none { it.fen == m.fen && it.bestUci == m.bestUci }) {
                                existing.add(MyStudy(title, m.fen, m.bestUci, m.type)); added++
                            }
                        }
                        saveMyStudies(existing)
                        setStatus("Saved $added new study positions. Total my studies: ${existing.size}.")
                        buildCourses(); scrollToTop()
                    }
                }
            studies.forEachIndexed { i, st ->
                val b = actionButton((i + 1).toString() + ". " + st.title + "  •  " + st.type) {
                    if (!puzzlesUnlocked()) {
                        showPuzzleLocked()
                    } else {
                        loadPuzzle(Puzzle(
                            "My Study: " + st.title, st.fen, st.bestUci, st.type,
                            "From your own game. Find the best move, then keep finding best moves after each reply.",
                            "This position came from your recorded mistake. Train it until the pattern is instant.",
                            rating = 1700, targetMoves = 6), true,
                            "My study position. Long puzzle with lesson at the end.")
                        showPage(Page.PUZZLES)
                    }
                }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = dp(6); b.layoutParams = lp
                b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                coursesLayout.addView(b)
            }
            if (studies.isNotEmpty()) {
                addCard(coursesLayout, "Clear My Studies",
                    "Remove all saved study positions. Recorded mistakes and puzzles are not deleted.",
                    "Clear All My Studies") {
                        saveMyStudies(emptyList())
                        setStatus("My studies cleared.")
                        buildCourses(); scrollToTop()
                    }
            }
            return
        }
        // Course list, grouped/filtered/searched
        val query = studySearch.lowercase()
        fun lessonMatches(course: Course, lesson: Lesson): Boolean {
            if (query.isBlank()) return true
            val hay = (course.title + " " + course.subtitle + " " + course.overview + " " +
                lesson.title + " " + lesson.text + " " + lesson.overview + " " +
                lesson.keyIdeas + " " + lesson.example).lowercase()
            return query.split(" ").filter { it.isNotBlank() }.all { it in hay }
        }
        var shownCourses = 0
        var shownLessons = 0
        Content.courses.forEachIndexed { ci, course ->
            val cat = courseCategory(course)
            val inCategory = when (studyCategory) {
                "All" -> true
                "Bookmarked" -> course.title in bookmarks
                else -> cat == studyCategory
            }
            if (!inCategory) return@forEachIndexed
            val matching = course.lessons.indices.filter { lessonMatches(course, course.lessons[it]) }
            if (matching.isEmpty()) return@forEachIndexed
            shownCourses++; shownLessons += matching.size
            val headerBox = LinearLayout(this)
            headerBox.orientation = LinearLayout.VERTICAL
            headerBox.background = glass(Color.parseColor("#10233B"), Color.parseColor("#2A4E73"), 14f)
            headerBox.setPadding(dp(12), dp(10), dp(12), dp(10))
            val headerLp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            headerLp.topMargin = dp(12); headerLp.bottomMargin = dp(8)
            headerBox.layoutParams = headerLp
            val doneInCourse = course.lessons.indices.count { "$ci-$it" in done }
            val bookmarked = course.title in bookmarks
            headerBox.addView(label(
                (if (bookmarked) "🔖 " else "") + course.title +
                    "   ($doneInCourse/${course.lessons.size})",
                17f, Color.parseColor("#E3B341"), true))
            val sub = label(cat + " • " + course.subtitle + "\nTap header for course overview",
                12f, Color.parseColor("#6EE7B7"))
            sub.setPadding(0, dp(3), 0, dp(6)); headerBox.addView(sub)
            val bmBtn = actionButton(
                if (bookmarked) "🔖 Bookmarked (tap to remove)" else "Bookmark This Course") {
                if (bookmarked) bookmarks.remove(course.title) else bookmarks.add(course.title)
                prefs.edit().putStringSet("bookmarked_courses", bookmarks).apply()
                setStatus(if (bookmarked) "Bookmark removed: " + course.title
                    else "Bookmarked: " + course.title + ". Find it under Bookmarked.")
                buildCourses()
            }
            bmBtn.textSize = 13f
            headerBox.addView(bmBtn)
            headerBox.setOnClickListener { showCoursePopup(ci, course) }
            coursesLayout.addView(headerBox)
            for (li in matching) {
                val lesson = course.lessons[li]
                val key = "$ci-$li"
                val mark = if (key in done) "DONE  " else ""
                val b = actionButton(mark + lesson.title) { openLesson(ci, li, lesson) }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = dp(6); b.layoutParams = lp
                b.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                coursesLayout.addView(b)
            }
        }
        if (shownCourses == 0) {
            addCard(coursesLayout, "No Studies Found",
                when {
                    studyCategory == "Bookmarked" ->
                        "No bookmarked courses yet. Tap Bookmark This Course on any course header."
                    query.isNotBlank() ->
                        "No modules match \"$studySearch\". Try fork, Lucena, French, restriction or endgame."
                    else -> "No courses in this group yet."
                },
                "Show All Studies") {
                    studySearch = ""; studyCategory = "All"
                    buildCourses(); scrollToTop()
                }
        } else if (query.isNotBlank() || studyCategory != "All") {
            val note = label("Showing $shownLessons lesson(s) in $shownCourses course(s)" +
                (if (query.isNotBlank()) " matching \"$studySearch\"" else "") +
                (if (studyCategory != "All") " • " + studyCategory else "") + ".",
                13f, Color.parseColor("#E3B341"))
            note.setPadding(0, dp(8), 0, 0); coursesLayout.addView(note)
        }
    }


    private fun showCoursePopup(courseIndex: Int, course: Course) {
        val done = prefs.getStringSet("lessons_done", emptySet()) ?: emptySet()
        val sb = StringBuilder()
        sb.append(course.subtitle).append("\n\n")
        sb.append(course.overview).append("\n\n")
        sb.append("LESSONS IN THIS COURSE\n")
        course.lessons.forEachIndexed { li, lesson ->
            val mark = if ("$courseIndex-$li" in done) "DONE - " else ""
            sb.append(li + 1).append(". ").append(mark).append(lesson.title).append("\n")
        }
        sb.append("\nTap a lesson to read its full explanation, then play the move on the board.")
        val firstUnfinished = course.lessons.indices
            .firstOrNull { "$courseIndex-$it" !in done } ?: 0
        showPopup(
            course.title, sb.toString(), "Start Lesson",
            { openLesson(courseIndex, firstUnfinished, course.lessons[firstUnfinished]) },
            "Close", { }, bodyHeightDp = 430
        )
    }

    private fun lessonBody(course: Course, lesson: Lesson): String {
        val sb = StringBuilder()
        sb.append(course.title).append("\n\n")
        sb.append("WHAT AND WHY\n").append(lesson.overview).append("\n\n")
        sb.append("KEY IDEAS\n").append(lesson.keyIdeas).append("\n\n")
        sb.append("PLAN STEPS\n").append(lesson.plan).append("\n\n")
        sb.append("COMMON MISTAKES\n").append(lesson.mistakes).append("\n\n")
        sb.append("EXAMPLE MOVES\n").append(lesson.example).append("\n\n")
        sb.append("YOUR TASK\n").append(lesson.text)
            .append("\n\nClose this popup and play the move on the board.")
        return sb.toString()
    }

    private fun showLessonPopup(courseIndex: Int, lessonIndex: Int, lesson: Lesson) {
        // v4: lesson is its own clear page, not a popup.
        buildLessonPage(courseIndex, lessonIndex, lesson)
        showPage(Page.LESSON)
    }

    private fun openLesson(courseIndex: Int, lessonIndex: Int, lesson: Lesson) {
        clearReviewReplay()
        mode = Mode.LESSON
        currentLesson = lesson
        currentCourseIndex = courseIndex
        currentLessonIndex = lessonIndex
        currentLessonKey = "$courseIndex-$lessonIndex"
        displayState = ChessEngine.fromFen(lesson.fen)
        whiteBottom = displayState.whiteToMove
        lastMove = null
        hintMove = null
        selectedSquare = -1
        setStatus(lesson.title + ": read the lesson page below, then play the move on the board.")
        refresh()
        buildLessonPage(courseIndex, lessonIndex, lesson)
        showPage(Page.LESSON)
    }

    private fun nextLessonAfter(courseIndex: Int, lessonIndex: Int): Triple<Int, Int, Lesson>? {
        val flat = mutableListOf<Triple<Int, Int, Lesson>>()
        Content.courses.forEachIndexed { ci, course ->
            course.lessons.forEachIndexed { li, lesson -> flat.add(Triple(ci, li, lesson)) }
        }
        val idx = flat.indexOfFirst { it.first == courseIndex && it.second == lessonIndex }
        return if (idx >= 0 && idx + 1 < flat.size) flat[idx + 1] else null
    }

    private fun checkLessonMove(move: Move) {
        val lesson = currentLesson ?: return
        val ci = currentCourseIndex
        val li = currentLessonIndex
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
                selectedSquare = -1
                if (correct) {
                    displayState = ChessEngine.makeMove(state, move)
                    lastMove = move
                    val done = (prefs.getStringSet("lessons_done", emptySet()) ?: emptySet()).toMutableSet()
                    done.add(currentLessonKey)
                    prefs.edit().putStringSet("lessons_done", done).apply()
                    buildCourses()
                    setStatus("Correct. Lesson complete: " + lesson.title + ".")
                    refresh()
                    val course = Content.courses[ci]
                    val recap = "You played " + ChessEngine.san(state, move) + ". Correct.\n\n" +
                        "RECAP\n" + lesson.overview + "\n\n" +
                        "KEY IDEAS\n" + lesson.keyIdeas + "\n\n" +
                        "EXAMPLE MOVES\n" + lesson.example
                    val next = nextLessonAfter(ci, li)
                    if (next != null) {
                        showPopup(
                            "Correct - " + lesson.title, recap, "Next Lesson",
                            { openLesson(next.first, next.second, next.third) },
                            "Back To Courses", { showTab(Tab.COURSES) },
                            bodyHeightDp = 430
                        )
                    } else {
                        showPopup(
                            "Correct - Course Complete", recap +
                                "\n\nThat was the final lesson. Play a game vs AI and use what you learned.",
                            "Play Vs AI", { backToGame() },
                            "Back To Courses", { showTab(Tab.COURSES) },
                            bodyHeightDp = 430
                        )
                    }
                } else {
                    setStatus("Not the lesson move. Read the explanation and try again.")
                    refresh()
                    showPopup(
                        "Not Yet - " + lesson.title,
                        "That move does not match the lesson idea.\n\n" +
                            "KEY IDEAS\n" + lesson.keyIdeas + "\n\n" +
                            "PLAN STEPS\n" + lesson.plan + "\n\n" +
                            "YOUR TASK\n" + lesson.text,
                        "Try Again", { scrollToTop() },
                        "Read Full Explanation", { showLessonPopup(ci, li, lesson) },
                        bodyHeightDp = 430
                    )
                }
            }
        }
    }


    // ---------- Custom views ----------


    // v10: 6-aspect performance radar. User = emerald/gold, peers = grey estimate.
    inner class RadarView(
        context: Context,
        private val userScores: List<Int>,
        private val peerScores: List<Int>
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val labels = listOf("Opening", "Tactics", "Ending",
            "Adv. Cap.", "Resourceful.", "Time Mgmt.")

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = minOf(width, height) * 0.30f
            fun point(index: Int, pct: Int): Pair<Float, Float> {
                val angle = Math.toRadians(-90.0 + index * 60.0)
                val r = radius * pct.coerceIn(0, 100) / 100f
                return (cx + r * kotlin.math.cos(angle)).toFloat() to
                    (cy + r * kotlin.math.sin(angle)).toFloat()
            }
            fun polygon(scores: List<Int>, fillColor: Int, strokeColor: Int, strokeWidth: Float) {
                if (scores.size < 6) return
                val path = android.graphics.Path()
                for (i in 0 until 6) {
                    val (x, y) = point(i, scores[i])
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                if (fillColor != 0) {
                    paint.style = Paint.Style.FILL
                    paint.color = fillColor
                    canvas.drawPath(path, paint)
                }
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = strokeWidth
                paint.color = strokeColor
                canvas.drawPath(path, paint)
            }
            // Grid rings 25/50/75/100 and axes
            for (ring in listOf(25, 50, 75, 100)) {
                polygon(List(6) { ring }, 0, Color.parseColor("#3A5A7D"), 1.5f)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            paint.color = Color.parseColor("#3A5A7D")
            for (i in 0 until 6) {
                val (x, y) = point(i, 100)
                canvas.drawLine(cx, cy, x, y, paint)
            }
            // Peer estimate first (grey), then user (emerald fill, gold edge)
            polygon(peerScores, Color.argb(70, 160, 175, 195),
                Color.parseColor("#A8B8CC"), 2.5f)
            polygon(userScores, Color.argb(120, 16, 185, 129),
                Color.parseColor("#E3B341"), 3.5f)
            // User dots + labels
            paint.style = Paint.Style.FILL
            for (i in 0 until 6) {
                val (x, y) = point(i, userScores.getOrElse(i) { 0 })
                paint.color = Color.parseColor("#E3B341")
                canvas.drawCircle(x, y, 6f, paint)
                val (lx, ly) = point(i, 118)
                paint.color = Color.parseColor("#F3F6FB")
                paint.textSize = 28f
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textAlign = Paint.Align.CENTER
                canvas.drawText(labels[i], lx, ly + 10f, paint)
                paint.textSize = 26f
                paint.color = Color.parseColor("#6EE7B7")
                canvas.drawText((userScores.getOrElse(i) { 0 }).toString() + "%",
                    lx, ly + 38f, paint)
            }
            paint.textAlign = Paint.Align.LEFT
        }
    }

    inner class DonutView(context: Context, private val wins: Int, private val losses: Int, private val draws: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val total = (wins + losses + draws).coerceAtLeast(1)
            val size = minOf(width, height).toFloat() - dp(12)
            val left = (width - size) / 2f; val top = (height - size) / 2f
            val rect = RectF(left, top, left + size, top + size)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = size * 0.20f
            paint.color = Color.parseColor("#23405F")
            canvas.drawArc(rect, 0f, 360f, false, paint)
            var start = -90f
            val parts = listOf(
                wins to "#10B981", losses to "#E53935", draws to "#8FA3BC")
            for ((value, color) in parts) {
                if (value <= 0) continue
                val sweep = value * 360f / total
                paint.color = Color.parseColor(color)
                canvas.drawArc(rect, start, sweep, false, paint)
                start += sweep
            }
            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = size * 0.20f
            paint.color = Color.WHITE
            val winPct = if (wins + losses + draws == 0) 0 else wins * 100 / total
            canvas.drawText("$winPct%", width / 2f, height / 2f, paint)
            paint.textSize = size * 0.11f
            paint.color = Color.parseColor("#6EE7B7")
            canvas.drawText("wins", width / 2f, height / 2f + size * 0.17f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    inner class TrendView(
        context: Context, private val values: List<Float>,
        private val colorHex: String, private val decimals: Int
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (values.isEmpty()) return
            val padL = dp(44).toFloat(); val padR = dp(14).toFloat()
            val padT = dp(16).toFloat(); val padB = dp(24).toFloat()
            val w = width - padL - padR; val h = height - padT - padB
            var minV = values.min(); var maxV = values.max()
            if (maxV - minV < 1f) { maxV += 1f; minV -= 1f }
            val range = maxV - minV
            minV -= range * 0.08f; maxV += range * 0.08f
            fun x(i: Int): Float = padL + if (values.size == 1) w / 2f else w * i / (values.size - 1)
            fun y(v: Float): Float = padT + h * (1f - (v - minV) / (maxV - minV))
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f
            paint.color = Color.parseColor("#2A4E73")
            for (g in 0..3) {
                val gy = padT + h * g / 3f
                canvas.drawLine(padL, gy, padL + w, gy, paint)
            }
            paint.style = Paint.Style.FILL
            paint.textSize = dp(11).toFloat(); paint.typeface = Typeface.DEFAULT
            paint.color = Color.parseColor("#6EE7B7"); paint.textAlign = Paint.Align.RIGHT
            canvas.drawText(fmt(maxV), padL - dp(5), padT + dp(4), paint)
            canvas.drawText(fmt(minV), padL - dp(5), padT + h, paint)
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText("oldest", padL, height - dp(6).toFloat(), paint)
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("newest", padL + w, height - dp(6).toFloat(), paint)
            paint.textAlign = Paint.Align.LEFT
            // Area + line
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(3).toFloat(); paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.parseColor(colorHex)
            for (i in 1 until values.size) {
                canvas.drawLine(x(i - 1), y(values[i - 1]), x(i), y(values[i]), paint)
            }
            paint.style = Paint.Style.FILL
            val step = maxOf(1, values.size / 40)
            for (i in values.indices step step) {
                canvas.drawCircle(x(i), y(values[i]), dp(3).toFloat(), paint)
            }
            canvas.drawCircle(x(values.size - 1), y(values.last()), dp(5).toFloat(), paint)
            paint.color = Color.WHITE; paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = dp(13).toFloat(); paint.textAlign = Paint.Align.RIGHT
            canvas.drawText(fmt(values.last()), padL + w, padT - dp(2), paint)
            paint.textAlign = Paint.Align.LEFT
        }
        private fun fmt(v: Float): String =
            if (decimals == 0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
    }

    inner class BarsView(
        context: Context, private val items: List<Pair<String, Float>>,
        private val colorHex: String, private val suffix: String
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (items.isEmpty()) return
            val padL = dp(10).toFloat(); val padR = dp(10).toFloat()
            val padT = dp(22).toFloat(); val padB = dp(26).toFloat()
            val w = width - padL - padR; val h = height - padT - padB
            val maxV = maxOf(items.maxOf { it.second }, 1f)
            val slot = w / items.size
            val barW = (slot * 0.62f).coerceAtLeast(2f)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f
            paint.color = Color.parseColor("#2A4E73")
            canvas.drawLine(padL, padT + h, padL + w, padT + h, paint)
            val labelEvery = maxOf(1, items.size / 10)
            for ((i, item) in items.withIndex()) {
                val bh = h * item.second / maxV
                val x = padL + slot * i + (slot - barW) / 2f
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor(colorHex)
                canvas.drawRoundRect(RectF(x, padT + h - bh, x + barW, padT + h), dp(4).toFloat(), dp(4).toFloat(), paint)
                if (items.size <= 12 || i % labelEvery == 0 || i == items.size - 1) {
                    paint.color = Color.WHITE; paint.typeface = Typeface.DEFAULT_BOLD
                    paint.textSize = dp(11).toFloat(); paint.textAlign = Paint.Align.CENTER
                    val vText = if (item.second % 1f == 0f) item.second.toInt().toString() + suffix
                        else String.format(Locale.US, "%.1f", item.second) + suffix
                    canvas.drawText(vText, x + barW / 2f, padT + h - bh - dp(5), paint)
                    paint.color = Color.parseColor("#6EE7B7"); paint.typeface = Typeface.DEFAULT
                    canvas.drawText(item.first.take(8), x + barW / 2f, height - dp(7).toFloat(), paint)
                    paint.textAlign = Paint.Align.LEFT
                }
            }
        }
    }

    inner class EvalBarView(context: Context) : View(context) {
        var evalCp: Int = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val frac = (1.0 / (1.0 + exp(-evalCp / 300.0))).toFloat().coerceIn(0.02f, 0.98f)
            paint.color = Color.parseColor("#0B1A2C")
            canvas.drawRoundRect(RectF(0f, 0f, w, h), h / 2, h / 2, paint)
            paint.color = Color.parseColor("#F3F6FB")
            canvas.drawRoundRect(RectF(0f, 0f, w * frac, h), h / 2, h / 2, paint)
            paint.color = Color.parseColor("#E3B341")
            canvas.drawRect(w / 2 - 1f, 0f, w / 2 + 1f, h, paint)
        }
    }

    inner class RingView(context: Context, private val pct: Int, private val caption: String) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val size = minOf(width, height).toFloat()
            val stroke = size * 0.11f
            val rect = RectF(stroke, stroke, size - stroke, size - stroke)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = Color.parseColor("#23405F")
            canvas.drawArc(rect, -90f, 360f, false, paint)
            paint.color = Color.parseColor("#E3B341")
            canvas.drawArc(rect, -90f, 360f * pct.coerceIn(0, 100) / 100f, false, paint)
            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.color = Color.WHITE
            paint.textSize = size * 0.26f
            canvas.drawText("$pct%", size / 2f, size / 2f + size * 0.06f, paint)
            paint.textSize = size * 0.13f
            paint.color = Color.parseColor("#6EE7B7")
            canvas.drawText(caption, size / 2f, size / 2f + size * 0.24f, paint)
            paint.textAlign = Paint.Align.LEFT
        }
    }

    inner class BoardView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyphs = mapOf(
            1 to "♟", 2 to "♞", 3 to "♝", 4 to "♜", 5 to "♛", 6 to "♚"
        )

        private var dragFrom: Int = -1
        private var dragSquare: Int = -1

        private fun squareAt(event: MotionEvent): Int {
            val cell = width / 8f
            val col = (event.x / cell).toInt().coerceIn(0, 7)
            val row = (event.y / cell).toInt().coerceIn(0, 7)
            val file = if (whiteBottom) col else 7 - col
            val rank = if (whiteBottom) 7 - row else row
            return rank * 8 + file
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    // Stop the ScrollView stealing the gesture: tap AND drag must work.
                    parent?.requestDisallowInterceptTouchEvent(true)
                    dragFrom = squareAt(event)
                    dragSquare = dragFrom
                    onSquareTapped(dragFrom)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    dragSquare = squareAt(event)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val target = squareAt(event)
                    // Drag release on a different square = play the move there.
                    if (event.action == MotionEvent.ACTION_UP && target != dragFrom &&
                        selectedSquare >= 0) {
                        onSquareTapped(target)
                    }
                    dragFrom = -1
                    dragSquare = -1
                    parent?.requestDisallowInterceptTouchEvent(false)
                    invalidate()
                    return true
                }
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
                        square == selectedSquare -> Color.parseColor("#E3B341")
                        square == dragSquare && dragFrom >= 0 -> Color.parseColor("#14B8A6")
                        lastMove != null && (square == lastMove!!.from || square == lastMove!!.to) ->
                            if (light) Color.parseColor("#F2D38A") else Color.parseColor("#B98A2F")
                        light -> Color.parseColor("#E8DCC3")
                        else -> Color.parseColor("#2F5D50")
                    }
                    canvas.drawRect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell, paint)

                    // Coordinates
                    paint.textSize = cell * 0.18f
                    paint.typeface = Typeface.DEFAULT_BOLD
                    if (col == 0) {
                        paint.color = if (light) Color.parseColor("#2F5D50") else Color.parseColor("#E8DCC3")
                        canvas.drawText((rank + 1).toString(), col * cell + dp(3), row * cell + cell * 0.24f, paint)
                    }
                    if (row == 7) {
                        paint.color = if (light) Color.parseColor("#2F5D50") else Color.parseColor("#E8DCC3")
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
                paint.color = if (piece > 0) Color.parseColor("#0B1A2C") else Color.parseColor("#F3F6FB")
                canvas.drawText(glyph, cx, baseline, paint)
                // Fill
                paint.style = Paint.Style.FILL
                paint.color = if (piece > 0) Color.WHITE else Color.parseColor("#0B1A2C")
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

            // Review symbol badge on the played piece
            if (reviewReplayActive && reviewIndex in reviewEntries.indices) {
                val entry = reviewEntries[reviewIndex]
                val (bx, by) = centerOf(entry.played.to, cell)
                val badgeX = bx + cell * 0.34f
                val badgeY = by - cell * 0.34f
                paint.style = Paint.Style.FILL
                paint.color = when (entry.symbol) {
                    "!!" -> Color.parseColor("#14B8A6")
                    "!" -> Color.parseColor("#10B981")
                    "★" -> Color.parseColor("#E3B341")
                    "✓" -> Color.parseColor("#6EE7B7")
                    "?!" -> Color.parseColor("#FFD600")
                    "?" -> Color.parseColor("#FF9100")
                    else -> Color.parseColor("#E53935")
                }
                canvas.drawCircle(badgeX, badgeY, cell * 0.21f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = cell * 0.035f
                paint.color = Color.WHITE
                canvas.drawCircle(badgeX, badgeY, cell * 0.21f, paint)
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#07111F")
                paint.textAlign = Paint.Align.CENTER
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textSize = cell * (if (entry.symbol.length > 1) 0.20f else 0.26f)
                canvas.drawText(entry.symbol, badgeX, badgeY + cell * 0.09f, paint)
                paint.textAlign = Paint.Align.LEFT
            }

            // Border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2).toFloat()
            paint.color = Color.parseColor("#14B8A6")
            canvas.drawRect(1f, 1f, width - 1f, height - 1f, paint)
            paint.style = Paint.Style.FILL
        }
    }
}
