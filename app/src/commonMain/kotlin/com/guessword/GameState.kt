package com.guessword

import kotlin.random.Random

const val DEFAULT_MATCH_SECONDS = 10 * 60
const val DEFAULT_MEMORIZE_SECONDS = 10
const val ROLLING_COLUMN_SIZE = 5
const val ROLLING_HIGHLIGHT_INDEX = 2
const val ROLLING_VISIBLE_ROWS = 3

enum class RoundPhase {
    IDLE,
    ROLLING,
    MEMORIZE,
    PERFORMING,
}

data class GameUiState(
    val scoreA: Int = 0,
    val scoreB: Int = 0,
    val matchSecondsRemaining: Int = DEFAULT_MATCH_SECONDS,
    val matchTimerRunning: Boolean = false,
    val matchFinished: Boolean = false,
    val phase: RoundPhase = RoundPhase.IDLE,
    val memorizeSecondsRemaining: Int = DEFAULT_MEMORIZE_SECONDS,
    val currentAct: String = "",
    val currentGuess: String = "",
    val rollingActColumn: List<String> = emptyList(),
    val rollingGuessColumn: List<String> = emptyList(),
    val guessRevealed: Boolean = false,
    val actList: List<String> = DefaultWordLists.defaultActList,
    val guessList: List<String> = DefaultWordLists.defaultGuessList,
    val usedGuessIndices: Set<Int> = emptySet(),
    val lastActIndex: Int = -1,
    val roundNumber: Int = 0,
    val wordsExhausted: Boolean = false,
) {
    val remainingGuessCount: Int
        get() = (guessList.size - usedGuessIndices.size).coerceAtLeast(0)

    val isGuessVisible: Boolean
        get() = when (phase) {
            RoundPhase.IDLE -> false
            RoundPhase.ROLLING -> true
            RoundPhase.MEMORIZE -> true
            RoundPhase.PERFORMING -> guessRevealed
        }
}

class GameController(
    initialActs: List<String> = DefaultWordLists.defaultActList,
    initialGuesses: List<String> = DefaultWordLists.defaultGuessList,
    private val random: Random = Random.Default,
) {
    var state: GameUiState = GameUiState(
        actList = normalizeList(initialActs, DefaultWordLists.defaultActList),
        guessList = normalizeList(initialGuesses, DefaultWordLists.defaultGuessList),
    )
        private set

    fun startRolling(): GameUiState {
        val current = state
        val usedIndices = if (current.usedGuessIndices.size >= current.guessList.size) {
            emptySet()
        } else {
            current.usedGuessIndices
        }
        val next = current.copy(
            phase = RoundPhase.ROLLING,
            usedGuessIndices = usedIndices,
            wordsExhausted = false,
            guessRevealed = false,
            memorizeSecondsRemaining = DEFAULT_MEMORIZE_SECONDS,
        )
        state = pickPreview(next, columns = true)
        return state
    }

    fun rollTick(): GameUiState {
        if (state.phase != RoundPhase.ROLLING) return state
        val act = nextRollingItem(state.actList, state.currentAct)
        val guess = nextRollingGuess(state.guessList, state.usedGuessIndices, state.currentGuess)
        state = state.copy(
            currentAct = act,
            currentGuess = guess,
            rollingActColumn = shiftedColumn(state.actList, state.actList.indexOf(act)),
            rollingGuessColumn = shiftedColumn(state.guessList, state.guessList.indexOf(guess)),
        )
        return state
    }

    private fun nextRollingItem(list: List<String>, current: String): String {
        if (list.isEmpty()) return ""
        if (list.size == 1) return list[0]
        val currentIndex = list.indexOf(current)
        if (currentIndex < 0) return list[random.nextInt(list.size)]
        return list[(currentIndex + 1) % list.size]
    }

    private fun nextRollingGuess(list: List<String>, used: Set<Int>, current: String): String {
        if (list.isEmpty()) return ""
        val available = availableGuessIndices(list, used).ifEmpty { list.indices.toList() }
        val currentIndex = list.indexOf(current)
        val next = available.firstOrNull { it > currentIndex } ?: available.first()
        return list[next]
    }

    fun stopRolling(): GameUiState {
        val current = state
        if (current.phase != RoundPhase.ROLLING) return current

        val availableGuessIndices = availableGuessIndices(current.guessList, current.usedGuessIndices)
        val actIndex = current.actList.indexOf(current.currentAct).takeIf { it >= 0 }
            ?: pickActIndex(current.actList, current.lastActIndex)
        val guessIndex = current.guessList.indexOf(current.currentGuess).takeIf { it >= 0 }
            ?: if (availableGuessIndices.isNotEmpty()) {
                availableGuessIndices[random.nextInt(availableGuessIndices.size)]
            } else {
                random.nextInt(current.guessList.size)
            }
        val nextUsed = if (current.usedGuessIndices.size >= current.guessList.size) {
            setOf(guessIndex)
        } else {
            current.usedGuessIndices + guessIndex
        }

        state = current.copy(
            phase = RoundPhase.MEMORIZE,
            currentAct = current.actList[actIndex],
            currentGuess = current.guessList[guessIndex],
            rollingActColumn = emptyList(),
            rollingGuessColumn = emptyList(),
            lastActIndex = actIndex,
            usedGuessIndices = nextUsed,
            memorizeSecondsRemaining = DEFAULT_MEMORIZE_SECONDS,
            guessRevealed = false,
            roundNumber = current.roundNumber + 1,
            wordsExhausted = nextUsed.size >= current.guessList.size,
        )
        return state
    }

    fun tickMemorizeSecond(): GameUiState {
        val current = state
        if (current.phase != RoundPhase.MEMORIZE) return current
        val nextSeconds = (current.memorizeSecondsRemaining - 1).coerceAtLeast(0)
        state = if (nextSeconds == 0) {
            current.copy(
                phase = RoundPhase.PERFORMING,
                memorizeSecondsRemaining = 0,
                guessRevealed = false,
            )
        } else {
            current.copy(memorizeSecondsRemaining = nextSeconds)
        }
        return state
    }

    fun hideNow(): GameUiState {
        if (state.phase != RoundPhase.MEMORIZE) return state
        state = state.copy(
            phase = RoundPhase.PERFORMING,
            memorizeSecondsRemaining = 0,
            guessRevealed = false,
        )
        return state
    }

    fun skipRound(): GameUiState = startRolling()

    fun toggleReveal(): GameUiState {
        if (state.phase != RoundPhase.PERFORMING) return state
        state = state.copy(guessRevealed = !state.guessRevealed)
        return state
    }

    fun addScoreA(delta: Int): GameUiState {
        state = state.copy(scoreA = (state.scoreA + delta).coerceAtLeast(0))
        return state
    }

    fun addScoreB(delta: Int): GameUiState {
        state = state.copy(scoreB = (state.scoreB + delta).coerceAtLeast(0))
        return state
    }

    fun toggleMatchTimer(): GameUiState {
        val current = state
        if (current.matchFinished || current.matchSecondsRemaining <= 0) {
            return current
        }
        state = current.copy(matchTimerRunning = !current.matchTimerRunning)
        return state
    }

    fun resetMatchTimer(): GameUiState {
        state = state.copy(
            matchSecondsRemaining = DEFAULT_MATCH_SECONDS,
            matchTimerRunning = false,
            matchFinished = false,
        )
        return state
    }

    fun dismissMatchFinished(): GameUiState {
        state = state.copy(matchFinished = false)
        return state
    }

    fun tickMatchSecond(): GameUiState {
        val current = state
        if (!current.matchTimerRunning) return current
        val nextSeconds = (current.matchSecondsRemaining - 1).coerceAtLeast(0)
        state = if (nextSeconds == 0) {
            current.copy(
                matchSecondsRemaining = 0,
                matchTimerRunning = false,
                matchFinished = true,
            )
        } else {
            current.copy(matchSecondsRemaining = nextSeconds)
        }
        return state
    }

    fun updateLists(acts: List<String>, guesses: List<String>): GameUiState {
        val current = state
        val normalizedActs = normalizeList(acts, current.actList)
        val normalizedGuesses = normalizeList(guesses, current.guessList)
        state = current.copy(
            actList = normalizedActs,
            guessList = normalizedGuesses,
            usedGuessIndices = emptySet(),
            lastActIndex = -1,
            wordsExhausted = false,
            phase = if (current.phase == RoundPhase.ROLLING) RoundPhase.IDLE else current.phase,
        )
        return state
    }

    fun resetGame(): GameUiState {
        val current = state
        state = GameUiState(
            actList = current.actList,
            guessList = current.guessList,
        )
        return state
    }

    private fun pickPreview(current: GameUiState, columns: Boolean): GameUiState {
        val actStart = if (current.actList.isNotEmpty()) random.nextInt(current.actList.size) else -1
        val available = availableGuessIndices(current.guessList, current.usedGuessIndices)
            .ifEmpty { current.guessList.indices.toList() }
        val guessStart = if (available.isNotEmpty()) available[random.nextInt(available.size)] else -1
        if (!columns) {
            return current
        }
        val act = if (actStart >= 0) current.actList[actStart] else ""
        val guess = if (guessStart >= 0) current.guessList[guessStart] else ""
        return current.copy(
            currentAct = act,
            currentGuess = guess,
            rollingActColumn = shiftedColumn(current.actList, actStart),
            rollingGuessColumn = shiftedColumn(current.guessList, guessStart),
        )
    }

    private fun shiftedColumn(list: List<String>, centerIndex: Int): List<String> {
        if (list.isEmpty()) return emptyList()
        val before = (ROLLING_HIGHLIGHT_INDEX downTo 1).map { offset ->
            list[(centerIndex - offset + list.size * 2) % list.size]
        }
        val after = (1..(ROLLING_COLUMN_SIZE - ROLLING_HIGHLIGHT_INDEX - 1)).map { offset ->
            list[(centerIndex + offset) % list.size]
        }
        return before + list[centerIndex % list.size] + after
    }

    private fun pickActIndex(list: List<String>, lastIndex: Int): Int {
        if (list.size <= 1) return 0
        var candidate = random.nextInt(list.size)
        if (candidate == lastIndex) {
            candidate = (candidate + 1 + random.nextInt(list.size - 1)) % list.size
        }
        return candidate
    }

    private fun availableGuessIndices(list: List<String>, used: Set<Int>): List<Int> =
        list.indices.filter { it !in used }

    private fun normalizeList(raw: List<String>, fallback: List<String>): List<String> {
        val cleaned = raw.map { it.trim() }.filter { it.isNotEmpty() }
        return cleaned.ifEmpty { fallback }
    }
}

fun formatTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val minutes = safe / 60
    val seconds = safe % 60
    val mm = minutes.toString().padStart(2, '0')
    val ss = seconds.toString().padStart(2, '0')
    return "$mm:$ss"
}
