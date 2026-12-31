package com.guessword

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentHeight
import kotlinx.coroutines.delay

private object StageColors {
    val BackgroundTop = Color(0xFF0B1220)
    val BackgroundBottom = Color(0xFF111C31)
    val SurfaceCard = Color(0xFF1E293B)
    val SurfaceSubtle = Color(0xFF162033)
    val SurfaceMask = Color(0xFF172554)
    val BorderDefault = Color(0xFF334155)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TeamA = Color(0xFF38BDF8)
    val TeamAContainer = Color(0xFF0C2A42)
    val TeamB = Color(0xFFFB923C)
    val TeamBContainer = Color(0xFF3B2110)
    val AccentAct = Color(0xFFA78BFA)
    val AccentGuess = Color(0xFF34D399)
    val Danger = Color(0xFFF43F5E)
    val Warning = Color(0xFFFBBF24)
}

private const val BLUR_PLACEHOLDER_LINES = 3

private val StageColorScheme = darkColorScheme(
    primary = StageColors.TeamA,
    secondary = StageColors.TeamB,
    background = StageColors.BackgroundTop,
    surface = StageColors.SurfaceCard,
    onPrimary = Color(0xFF082032),
    onSecondary = Color(0xFF2D1405),
    onBackground = StageColors.TextPrimary,
    onSurface = StageColors.TextPrimary,
)

@Composable
fun GuessWordApp(initialCsvPath: String? = null) {
    val controller = remember { GameController() }
    var state by remember { mutableStateOf(controller.state) }
    var showImportOverlay by remember { mutableStateOf(false) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var importIsError by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun loadCsvFromPath(path: String) {
        val loaded = readTextFile(path).fold(
            onSuccess = { CsvWordParser.parse(it) },
            onFailure = { Result.failure(it) },
        )
        loaded.onSuccess { parsed ->
            state = controller.updateLists(parsed.acts, parsed.guesses)
            importStatus = "已导入：表演要求 ${parsed.acts.size} 条，猜词内容 ${parsed.guesses.size} 条"
            importIsError = false
        }.onFailure { err ->
            importStatus = err.message ?: "导入 CSV 失败"
            importIsError = true
        }
    }

    LaunchedEffect(initialCsvPath) {
        if (!initialCsvPath.isNullOrBlank()) {
            loadCsvFromPath(initialCsvPath)
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(state.phase) {
        if (state.phase == RoundPhase.ROLLING) {
            while (true) {
                delay(75)
                state = controller.rollTick()
            }
        }
    }

    LaunchedEffect(state.phase, state.roundNumber) {
        if (state.phase == RoundPhase.MEMORIZE) {
            while (state.phase == RoundPhase.MEMORIZE && state.memorizeSecondsRemaining > 0) {
                delay(1000)
                state = controller.tickMemorizeSecond()
            }
        }
    }

    LaunchedEffect(state.matchTimerRunning) {
        if (state.matchTimerRunning) {
            while (state.matchTimerRunning && state.matchSecondsRemaining > 0) {
                delay(1000)
                state = controller.tickMatchSecond()
            }
        }
    }

    MaterialTheme(colorScheme = StageColorScheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(StageColors.BackgroundTop, StageColors.BackgroundBottom),
                    ),
                )
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (showImportOverlay || event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    when (event.key) {
                        Key.Spacebar -> {
                            state = when (state.phase) {
                                RoundPhase.IDLE, RoundPhase.PERFORMING -> controller.startRolling()
                                RoundPhase.ROLLING -> controller.stopRolling()
                                RoundPhase.MEMORIZE -> controller.hideNow()
                            }
                            true
                        }
                        Key.S -> {
                            state = controller.skipRound()
                            true
                        }
                        Key.H -> {
                            state = controller.toggleReveal()
                            true
                        }
                        Key.A -> {
                            state = controller.addScoreA(1)
                            true
                        }
                        Key.B -> {
                            state = controller.addScoreB(1)
                            true
                        }
                        Key.T -> {
                            state = controller.toggleMatchTimer()
                            true
                        }
                        else -> false
                    }
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TopScoreAndTimerBar(
                    state = state,
                    onScoreAChange = { state = controller.addScoreA(it) },
                    onScoreBChange = { state = controller.addScoreB(it) },
                    onToggleTimer = { state = controller.toggleMatchTimer() },
                    onResetTimer = { state = controller.resetMatchTimer() },
                )

                CenterStage(
                    state = state,
                    modifier = Modifier.weight(1f),
                )

                BottomControlBar(
                    state = state,
                    onPrimaryAction = {
                        state = when (state.phase) {
                            RoundPhase.IDLE, RoundPhase.PERFORMING -> controller.startRolling()
                            RoundPhase.ROLLING -> controller.stopRolling()
                            RoundPhase.MEMORIZE -> controller.hideNow()
                        }
                        focusRequester.requestFocus()
                    },
                    onSkip = {
                        state = controller.skipRound()
                        focusRequester.requestFocus()
                    },
                    onToggleReveal = {
                        state = controller.toggleReveal()
                        focusRequester.requestFocus()
                    },
                    onOpenImport = {
                        showImportOverlay = true
                    },
                    onResetGame = {
                        state = controller.resetGame()
                        focusRequester.requestFocus()
                    },
                )
            }

            if (showImportOverlay) {
                CsvImportOverlay(
                    actCount = state.actList.size,
                    guessCount = state.guessList.size,
                    initialPath = initialCsvPath.orEmpty(),
                    statusMessage = importStatus,
                    isError = importIsError,
                    onPickAndImport = {
                        val picked = pickCsvFilePath()
                        if (picked != null) {
                            loadCsvFromPath(picked)
                        }
                    },
                    onImportFromPath = { path ->
                        loadCsvFromPath(path)
                    },
                    onRestoreDefault = {
                        state = controller.updateLists(
                            DefaultWordLists.defaultActList,
                            DefaultWordLists.defaultGuessList,
                        )
                        importStatus = "已恢复内置词库：表演要求 ${state.actList.size} 条，猜词内容 ${state.guessList.size} 条"
                        importIsError = false
                    },
                    onClose = {
                        showImportOverlay = false
                        focusRequester.requestFocus()
                    },
                )
            }

            if (state.matchFinished && !showImportOverlay) {
                MatchFinishedOverlay(
                    scoreA = state.scoreA,
                    scoreB = state.scoreB,
                    onRestart = {
                        state = controller.resetGame()
                        focusRequester.requestFocus()
                    },
                    onContinue = {
                        state = controller.dismissMatchFinished()
                        focusRequester.requestFocus()
                    },
                )
            }
        }
    }
}

@Composable
private fun TopScoreAndTimerBar(
    state: GameUiState,
    onScoreAChange: (Int) -> Unit,
    onScoreBChange: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeamScoreCard(
            label = "A 组",
            score = state.scoreA,
            accentColor = StageColors.TeamA,
            containerColor = StageColors.TeamAContainer,
            hotkeyHint = "A",
            onDecrement = { onScoreAChange(-1) },
            onIncrement = { onScoreAChange(1) },
            modifier = Modifier.weight(1f),
        )

        MatchTimerPanel(
            secondsRemaining = state.matchSecondsRemaining,
            isRunning = state.matchTimerRunning,
            onToggle = onToggleTimer,
            onReset = onResetTimer,
            modifier = Modifier.widthIn(min = 280.dp),
        )

        TeamScoreCard(
            label = "B 组",
            score = state.scoreB,
            accentColor = StageColors.TeamB,
            containerColor = StageColors.TeamBContainer,
            hotkeyHint = "B",
            onDecrement = { onScoreBChange(-1) },
            onIncrement = { onScoreBChange(1) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TeamScoreCard(
    label: String,
    score: Int,
    accentColor: Color,
    containerColor: Color,
    hotkeyHint: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(2.dp, accentColor.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "$label 记分区",
                    color = accentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "快捷键 $hotkeyHint 加分",
                    color = StageColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }

            Text(
                text = score.toString(),
                color = StageColors.TextPrimary,
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDecrement,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(text = "−1", color = StageColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onIncrement,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = "+1", color = Color(0xFF0F172A), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun MatchTimerPanel(
    secondsRemaining: Int,
    isRunning: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUrgent = secondsRemaining in 1..60
    val isDone = secondsRemaining == 0
    val timeColor = when {
        isDone -> StageColors.Danger
        isUrgent -> StageColors.Warning
        else -> StageColors.TextPrimary
    }
    val borderColor = when {
        isDone -> StageColors.Danger
        isUrgent -> StageColors.Warning
        isRunning -> StageColors.TeamA
        else -> StageColors.BorderDefault
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = StageColors.SurfaceCard,
        border = BorderStroke(2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "10 分钟总倒计时",
                color = StageColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = formatTime(secondsRemaining),
                color = timeColor,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onToggle,
                    enabled = secondsRemaining > 0,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) StageColors.Warning else StageColors.AccentGuess,
                    ),
                ) {
                    Text(
                        text = if (isRunning) "暂停 (T)" else "开始 (T)",
                        color = Color(0xFF0F172A),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StageColors.BorderDefault),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text(text = "重置", color = StageColors.TextPrimary, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun CenterStage(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            ActRequirementCard(
                state = state,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            GuessWordCard(
                state = state,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        StageStatusBar(state = state)
    }
}

@Composable
private fun ActRequirementCard(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    val isRolling = state.phase == RoundPhase.ROLLING
    val borderColor = when {
        isRolling -> StageColors.Warning
        state.phase == RoundPhase.IDLE -> StageColors.BorderDefault
        else -> StageColors.AccentAct
    }
    val displayText = if (state.phase == RoundPhase.IDLE && state.currentAct.isEmpty()) {
        "点击「开始抽题」滚动抽取"
    } else {
        state.currentAct
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = StageColors.SurfaceCard,
        border = BorderStroke(if (isRolling) 4.dp else 2.5.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = StageColors.AccentAct.copy(alpha = 0.18f),
            ) {
                Text(
                    text = "① 表演要求（Act）",
                    color = StageColors.AccentAct,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (isRolling) {
                    RollingActColumn(items = state.rollingActColumn)
                } else {
                    Text(
                        text = displayText,
                        color = if (state.phase == RoundPhase.IDLE && state.currentAct.isEmpty()) {
                            StageColors.TextSecondary
                        } else {
                            StageColors.TextPrimary
                        },
                        fontSize = if (state.phase == RoundPhase.IDLE) 28.sp else fontSizeForPrompt(displayText),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 56.sp,
                    )
                }
            }

            Text(
                text = when (state.phase) {
                    RoundPhase.IDLE -> "共 ${state.actList.size} 条表演规则"
                    RoundPhase.ROLLING -> "⚡ 正在高速滚动..."
                    RoundPhase.MEMORIZE, RoundPhase.PERFORMING -> "本轮保持显示 · 全场监督"
                },
                color = StageColors.TextSecondary,
                fontSize = 15.sp,
            )
        }
    }
}

@Composable
private fun GuessWordCard(
    state: GameUiState,
    modifier: Modifier = Modifier,
) {
    val isRolling = state.phase == RoundPhase.ROLLING
    val isHidden = state.phase == RoundPhase.PERFORMING && !state.guessRevealed
    val borderColor = when {
        isRolling -> StageColors.Warning
        isHidden -> StageColors.TeamA.copy(alpha = 0.7f)
        state.phase == RoundPhase.IDLE -> StageColors.BorderDefault
        else -> StageColors.AccentGuess
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = if (isHidden) StageColors.SurfaceMask else StageColors.SurfaceCard,
        border = BorderStroke(if (isRolling) 4.dp else 2.5.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isHidden) {
                    StageColors.TeamA.copy(alpha = 0.2f)
                } else {
                    StageColors.AccentGuess.copy(alpha = 0.18f)
                },
            ) {
                Text(
                    text = "② 猜词内容（Guess）",
                    color = if (isHidden) StageColors.TeamA else StageColors.AccentGuess,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    state.phase == RoundPhase.IDLE && state.currentGuess.isEmpty() -> {
                        Text(
                            text = "按「停！」后显示 10 秒记忆",
                            color = StageColors.TextSecondary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                    }
                    state.phase == RoundPhase.ROLLING -> {
                        BlurredGuessPlaceholder(text = state.currentGuess)
                    }
                    isHidden -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "🔒",
                                fontSize = 54.sp,
                            )
                            Text(
                                text = "已隐藏 · 请开始表演",
                                color = StageColors.TextPrimary,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "按「揭晓答案」或 H 键可查看原词",
                                color = StageColors.TextSecondary,
                                fontSize = 18.sp,
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = state.currentGuess,
                            color = StageColors.TextPrimary,
                            fontSize = fontSizeForPrompt(state.currentGuess),
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            lineHeight = 58.sp,
                        )
                    }
                }
            }

            Text(
                text = when (state.phase) {
                    RoundPhase.IDLE -> "剩余 ${state.remainingGuessCount} / ${state.guessList.size} 词"
                    RoundPhase.ROLLING -> "⚡ 正在高速滚动..."
                    RoundPhase.MEMORIZE -> "👀 请表演者抓紧记忆（${state.memorizeSecondsRemaining} 秒后自动隐藏）"
                    RoundPhase.PERFORMING -> if (state.guessRevealed) "当前为揭晓状态" else "A / B 组请抢答！"
                },
                color = if (state.phase == RoundPhase.MEMORIZE && state.memorizeSecondsRemaining <= 3) {
                    StageColors.Danger
                } else {
                    StageColors.TextSecondary
                },
                fontSize = 15.sp,
                fontWeight = if (state.phase == RoundPhase.MEMORIZE) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

@Composable
private fun StageStatusBar(state: GameUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = StageColors.SurfaceSubtle,
        border = BorderStroke(1.dp, StageColors.BorderDefault),
    ) {
        if (state.phase == RoundPhase.MEMORIZE) {
            val progress = (state.memorizeSecondsRemaining.toFloat() / DEFAULT_MEMORIZE_SECONDS.toFloat())
                .coerceIn(0f, 1f)
            val isUrgent = state.memorizeSecondsRemaining <= 3
            val barColor = if (isUrgent) StageColors.Danger else StageColors.AccentGuess

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text(
                    text = "记忆倒计时",
                    color = StageColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    color = barColor,
                    trackColor = StageColors.BorderDefault,
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(999.dp)),
                )
                Text(
                    text = "${state.memorizeSecondsRemaining} s",
                    color = barColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.width(72.dp),
                    textAlign = TextAlign.End,
                )
            }
        } else {
            val statusMessage = when (state.phase) {
                RoundPhase.IDLE -> "准备就绪 · 点击「开始抽题」或按空格键启动滚动"
                RoundPhase.ROLLING -> "滚动抽题中 · 点击「停！」或按空格键定格抽取"
                RoundPhase.PERFORMING -> {
                    val suffix = if (state.wordsExhausted) "（本轮词库已全部抽完，下一题自动重置）" else ""
                    "第 ${state.roundNumber} 题表演中 · 猜对请点击 A 组 / B 组 +1 记分$suffix"
                }
                RoundPhase.MEMORIZE -> ""
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusMessage,
                    color = StageColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "剩余词条：${state.remainingGuessCount} / ${state.guessList.size}",
                    color = StageColors.TeamA,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun BottomControlBar(
    state: GameUiState,
    onPrimaryAction: () -> Unit,
    onSkip: () -> Unit,
    onToggleReveal: () -> Unit,
    onOpenImport: () -> Unit,
    onResetGame: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "快捷键：空格 开始/停 · S 跳过 · H 揭晓 · A/B 加分 · T 计时",
            color = StageColors.TextSecondary,
            fontSize = 13.sp,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val primaryLabel = when (state.phase) {
                RoundPhase.IDLE -> "开始抽题"
                RoundPhase.ROLLING -> "停！"
                RoundPhase.MEMORIZE -> "立即隐藏"
                RoundPhase.PERFORMING -> "下一题（滚动）"
            }
            val primaryColor = when (state.phase) {
                RoundPhase.ROLLING -> StageColors.Danger
                RoundPhase.MEMORIZE -> StageColors.Warning
                else -> StageColors.AccentGuess
            }

            Button(
                onClick = onPrimaryAction,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 16.dp),
            ) {
                Text(
                    text = primaryLabel,
                    color = if (state.phase == RoundPhase.ROLLING) Color.White else Color(0xFF0F172A),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            OutlinedButton(
                onClick = onSkip,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, StageColors.BorderDefault),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "跳过 (S)",
                    color = StageColors.TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            OutlinedButton(
                onClick = onToggleReveal,
                enabled = state.phase == RoundPhase.PERFORMING,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    2.dp,
                    if (state.phase == RoundPhase.PERFORMING) StageColors.TeamA else StageColors.BorderDefault.copy(alpha = 0.5f),
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            ) {
                Text(
                    text = if (state.guessRevealed) "隐藏答案 (H)" else "揭晓答案 (H)",
                    color = if (state.phase == RoundPhase.PERFORMING) StageColors.TeamA else StageColors.TextSecondary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onOpenImport) {
                Text(text = "导入 CSV", color = StageColors.TeamA, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onResetGame) {
                Text(text = "重置游戏", color = StageColors.TextSecondary, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun CsvImportOverlay(
    actCount: Int,
    guessCount: Int,
    initialPath: String,
    statusMessage: String?,
    isError: Boolean,
    onPickAndImport: () -> Unit,
    onImportFromPath: (String) -> Unit,
    onRestoreDefault: () -> Unit,
    onClose: () -> Unit,
) {
    var pathText by remember(initialPath) { mutableStateOf(initialPath) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .widthIn(min = 520.dp, max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = StageColors.SurfaceCard,
            border = BorderStroke(2.dp, StageColors.BorderDefault),
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text(
                    text = "导入词库 CSV（不展示词条，防止剧透）",
                    color = StageColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StageColors.SurfaceSubtle,
                    border = BorderStroke(1.dp, StageColors.BorderDefault),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "格式要求：一行一组，逗号分隔 → 表演要求,猜词内容",
                            color = StageColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "支持 UTF-8 CSV、可选表头、英文双引号转义；两列不等长时对应列留空即可。",
                            color = StageColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = "当前词库：表演要求 $actCount 条 · 猜词内容 $guessCount 条",
                            color = StageColors.TeamA,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Button(
                    onClick = onPickAndImport,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StageColors.AccentGuess),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "选择 CSV 文件...",
                        color = Color(0xFF0F172A),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = pathText,
                        onValueChange = { pathText = it },
                        singleLine = true,
                        label = { Text("或输入 CSV 文件路径") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StageColors.TeamA,
                            unfocusedBorderColor = StageColors.BorderDefault,
                            focusedTextColor = StageColors.TextPrimary,
                            unfocusedTextColor = StageColors.TextPrimary,
                        ),
                    )
                    OutlinedButton(
                        onClick = { onImportFromPath(pathText) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, StageColors.TeamA),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        Text(
                            text = "从路径加载",
                            color = StageColors.TeamA,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (statusMessage != null) {
                    Text(
                        text = statusMessage,
                        color = if (isError) StageColors.Danger else StageColors.AccentGuess,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onRestoreDefault) {
                        Text(text = "恢复内置词库", color = StageColors.Warning, fontSize = 15.sp)
                    }

                    OutlinedButton(
                        onClick = onClose,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StageColors.BorderDefault),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text(text = "关闭", color = StageColors.TextPrimary, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchFinishedOverlay(
    scoreA: Int,
    scoreB: Int,
    onRestart: () -> Unit,
    onContinue: () -> Unit,
) {
    val winnerText = when {
        scoreA > scoreB -> "🎉 A 组获胜！"
        scoreB > scoreA -> "🎉 B 组获胜！"
        else -> "🤝 双方平局！"
    }
    val winnerColor = when {
        scoreA > scoreB -> StageColors.TeamA
        scoreB > scoreA -> StageColors.TeamB
        else -> StageColors.Warning
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(min = 480.dp, max = 640.dp),
            shape = RoundedCornerShape(28.dp),
            color = StageColors.SurfaceCard,
            border = BorderStroke(3.dp, winnerColor),
        ) {
            Column(
                modifier = Modifier.padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Text(
                    text = "⏰ 时间到！",
                    color = StageColors.Danger,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = winnerText,
                    color = winnerColor,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "A 组", color = StageColors.TeamA, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(text = "$scoreA", color = StageColors.TextPrimary, fontSize = 54.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(text = "VS", color = StageColors.TextSecondary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "B 组", color = StageColors.TeamB, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(text = "$scoreB", color = StageColors.TextPrimary, fontSize = 54.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton(
                        onClick = onContinue,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, StageColors.BorderDefault),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Text(text = "继续游戏", color = StageColors.TextPrimary, fontSize = 18.sp)
                    }
                    Button(
                        onClick = onRestart,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StageColors.AccentGuess),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "再来一局",
                            color = Color(0xFF0F172A),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RollingActColumn(
    items: List<String>,
) {
    val itemHeight = 88.dp
    val itemHeightPx = with(LocalDensity.current) { itemHeight.toPx() }
    val visibleHeight = itemHeight * ROLLING_VISIBLE_ROWS.toFloat()
    val scrollOffset = remember { Animatable(0f) }

    LaunchedEffect(items) {
        scrollOffset.snapTo(itemHeightPx)
        scrollOffset.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 75, easing = LinearEasing),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(visibleHeight)
            .clipToBounds(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight * items.size.toFloat())
                .graphicsLayer { translationY = -scrollOffset.value },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
        ) {
            items.forEach { item ->
                Text(
                    text = item,
                    color = StageColors.TextPrimary.copy(alpha = 0.55f),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .background(StageColors.Warning.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = items.getOrElse(ROLLING_HIGHLIGHT_INDEX) { "" },
                color = StageColors.Warning,
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BlurredGuessPlaceholder(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.86f)
            .height(140.dp),
        contentAlignment = Alignment.Center,
    ) {
        repeat(BLUR_PLACEHOLDER_LINES) { lineIndex ->
            val widths = listOf(0.72f, 0.5f, 0.64f)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 38.dp * (lineIndex - 1).toFloat())
                    .fillMaxWidth(widths[lineIndex % widths.size])
                    .height(22.dp)
                    .blur(14.dp)
                    .background(
                        Color(0xFFCBD5E1).copy(alpha = 0.55f),
                        RoundedCornerShape(999.dp),
                    ),
            )
        }
    }
}

private fun fontSizeForPrompt(text: String) = when {
    text.length <= 6 -> 52.sp
    text.length <= 12 -> 42.sp
    text.length <= 18 -> 34.sp
    else -> 28.sp
}
