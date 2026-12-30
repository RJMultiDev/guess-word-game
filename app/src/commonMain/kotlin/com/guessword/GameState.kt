package com.guessword

import kotlin.random.Random

const val DEFAULT_MATCH_SECONDS = 10 * 60
const val DEFAULT_MEMORIZE_SECONDS = 10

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
        state = pickPreview(next)
        return state
    }

    fun rollTick(): GameUiState {
        if (state.phase != RoundPhase.ROLLING) return state
        state = pickPreview(state)
        return state
    }

    fun stopRolling(): GameUiState {
        val current = state
        if (current.phase != RoundPhase.ROLLING) return current

        val actIndex = pickActIndex(current.actList, current.lastActIndex)
        val availableGuessIndices = availableGuessIndices(current.guessList, current.usedGuessIndices)
        val guessIndex = if (availableGuessIndices.isNotEmpty()) {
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

    private fun pickPreview(current: GameUiState): GameUiState {
        val act = if (current.actList.isNotEmpty()) {
            current.actList[random.nextInt(current.actList.size)]
        } else {
            ""
        }
        val available = availableGuessIndices(current.guessList, current.usedGuessIndices)
        val guess = when {
            available.isNotEmpty() -> current.guessList[available[random.nextInt(available.size)]]
            current.guessList.isNotEmpty() -> current.guessList[random.nextInt(current.guessList.size)]
            else -> ""
        }
        return current.copy(currentAct = act, currentGuess = guess)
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
