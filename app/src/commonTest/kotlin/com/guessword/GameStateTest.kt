package com.guessword

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameStateTest {
    @Test
    fun rollAndStopLocksValidItemsAndTransitionsToMemorize() {
        val controller = GameController(random = Random(42))
        val rolling = controller.startRolling()
        assertEquals(RoundPhase.ROLLING, rolling.phase)
        assertTrue(rolling.isGuessVisible)

        val stopped = controller.stopRolling()
        assertEquals(RoundPhase.MEMORIZE, stopped.phase)
        assertEquals(10, stopped.memorizeSecondsRemaining)
        assertEquals(1, stopped.roundNumber)
        assertTrue(stopped.currentAct in DefaultWordLists.defaultActList)
        assertTrue(stopped.currentGuess in DefaultWordLists.defaultGuessList)
        assertTrue(stopped.isGuessVisible)
    }

    @Test
    fun memorizeCountdownHidesGuessWordAndToggleRevealWorks() {
        val controller = GameController(random = Random(1))
        controller.startRolling()
        controller.stopRolling()

        repeat(9) {
            val s = controller.tickMemorizeSecond()
            assertEquals(RoundPhase.MEMORIZE, s.phase)
            assertTrue(s.isGuessVisible)
        }

        val performing = controller.tickMemorizeSecond()
        assertEquals(RoundPhase.PERFORMING, performing.phase)
        assertEquals(0, performing.memorizeSecondsRemaining)
        assertFalse(performing.isGuessVisible)

        val revealed = controller.toggleReveal()
        assertTrue(revealed.guessRevealed)
        assertTrue(revealed.isGuessVisible)

        val hiddenAgain = controller.toggleReveal()
        assertFalse(hiddenAgain.guessRevealed)
        assertFalse(hiddenAgain.isGuessVisible)
    }

    @Test
    fun guessWordsDoNotRepeatUntilExhaustedThenAutoReset() {
        val guesses = listOf("词一", "词二", "词三")
        val acts = listOf("动作一", "动作二")
        val controller = GameController(initialActs = acts, initialGuesses = guesses, random = Random(7))

        val drawn = mutableSetOf<String>()
        repeat(guesses.size) {
            controller.startRolling()
            val stopped = controller.stopRolling()
            assertTrue(drawn.add(stopped.currentGuess), "Duplicate word drawn before exhaustion: ${stopped.currentGuess}")
        }
        assertEquals(guesses.toSet(), drawn)
        assertTrue(controller.state.wordsExhausted)

        val nextRolling = controller.startRolling()
        assertFalse(nextRolling.wordsExhausted)
        assertTrue(nextRolling.usedGuessIndices.isEmpty())
    }

    @Test
    fun skipRoundStartsRollingAgain() {
        val controller = GameController(random = Random(3))
        controller.startRolling()
        controller.stopRolling()
        val skipped = controller.skipRound()
        assertEquals(RoundPhase.ROLLING, skipped.phase)
        assertFalse(skipped.guessRevealed)
        assertEquals(10, skipped.memorizeSecondsRemaining)
    }

    @Test
    fun rollingShowsIndependentColumnsAndStopPicksHighlightedItems() {
        val controller = GameController(random = Random(11))
        val rolling = controller.startRolling()
        assertEquals(ROLLING_COLUMN_SIZE, rolling.rollingActColumn.size)
        assertEquals(ROLLING_COLUMN_SIZE, rolling.rollingGuessColumn.size)
        assertEquals(rolling.currentAct, rolling.rollingActColumn[ROLLING_HIGHLIGHT_INDEX])
        assertEquals(rolling.currentGuess, rolling.rollingGuessColumn[ROLLING_HIGHLIGHT_INDEX])
        assertEquals(ROLLING_COLUMN_SIZE, rolling.rollingActColumn.toSet().size)
        assertEquals(ROLLING_COLUMN_SIZE, rolling.rollingGuessColumn.toSet().size)

        val stopped = controller.stopRolling()
        assertTrue(stopped.rollingActColumn.isEmpty())
        assertTrue(stopped.rollingGuessColumn.isEmpty())
        assertTrue(stopped.currentAct in stopped.actList)
        assertTrue(stopped.currentGuess in stopped.guessList)
    }

    @Test
    fun scoresClampAtZero() {
        val controller = GameController()
        assertEquals(0, controller.addScoreA(-5).scoreA)
        assertEquals(2, controller.addScoreA(2).scoreA)
        assertEquals(1, controller.addScoreA(-1).scoreA)

        assertEquals(0, controller.addScoreB(-1).scoreB)
        assertEquals(3, controller.addScoreB(3).scoreB)
    }

    @Test
    fun matchTimerReachesZeroAndMarksFinished() {
        val controller = GameController()
        assertTrue(controller.toggleMatchTimer().matchTimerRunning)

        repeat(DEFAULT_MATCH_SECONDS - 1) {
            val s = controller.tickMatchSecond()
            assertTrue(s.matchTimerRunning)
            assertFalse(s.matchFinished)
        }

        val done = controller.tickMatchSecond()
        assertEquals(0, done.matchSecondsRemaining)
        assertFalse(done.matchTimerRunning)
        assertTrue(done.matchFinished)
    }

    @Test
    fun updateListsFiltersBlanksAndResetsUsedWords() {
        val controller = GameController(random = Random(5))
        controller.startRolling()
        controller.stopRolling()
        assertEquals(1, controller.state.usedGuessIndices.size)

        val updated = controller.updateLists(
            acts = listOf("  新动作1 ", "", "新动作2"),
            guesses = listOf("  ", "新词1", "新词2  "),
        )
        assertEquals(listOf("新动作1", "新动作2"), updated.actList)
        assertEquals(listOf("新词1", "新词2"), updated.guessList)
        assertTrue(updated.usedGuessIndices.isEmpty())

        // Empty replacement falls back to previous non-empty lists
        val fallback = controller.updateLists(acts = listOf("   "), guesses = emptyList())
        assertEquals(listOf("新动作1", "新动作2"), fallback.actList)
        assertEquals(listOf("新词1", "新词2"), fallback.guessList)
    }

    @Test
    fun formatTimeFormatsCorrectly() {
        assertEquals("10:00", formatTime(600))
        assertEquals("00:59", formatTime(59))
        assertEquals("00:00", formatTime(0))
        assertEquals("00:00", formatTime(-5))
    }
}
