package com.electra.launcher

import android.os.Bundle
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.MediaPlayer
import android.media.AudioTrack
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.electra.launcher.engine.Card
import com.electra.launcher.engine.GameMode
import com.electra.launcher.engine.GameState
import com.electra.launcher.engine.RondaRules
import com.electra.launcher.engine.Side
import com.electra.launcher.engine.Suit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val Cream = Color(0xFFF5E8C9)
private val Gold = Color(0xFFD7B46A)
private val Emerald = Color(0xFF177451)
private val Ink = Color(0xFF1E211E)
private val Walnut = Color(0xFF4B291C)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(35, 23, 17)
        window.navigationBarColor = android.graphics.Color.rgb(35, 23, 17)
        setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RondaApp()
                }
            }
        }
    }
}

@Composable
private fun RondaApp() {
    val context = LocalContext.current
    val view = LocalView.current
    val preferences = remember {
        context.getSharedPreferences("ronda_settings", android.content.Context.MODE_PRIVATE)
    }
    var target by remember { mutableIntStateOf(preferences.getInt("target", 41)) }
    var mode by remember {
        mutableStateOf(GameMode.entries.getOrElse(preferences.getInt("mode", 0)) { GameMode.CASUAL })
    }
    var felt by remember { mutableStateOf(preferences.getBoolean("felt", false)) }
    var sound by remember { mutableStateOf(preferences.getBoolean("sound", true)) }
    var volume by remember { mutableFloatStateOf(preferences.getFloat("volume", 0.75f).coerceIn(0f, 1f)) }
    var seed by remember { mutableIntStateOf(41) }
    var game by remember { mutableStateOf(RondaRules.newGame(seed, target, mode)) }
    var dialog by remember { mutableStateOf<DialogType?>(null) }
    var speech by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        val tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                speech?.setLanguage(Locale("ar", "MA"))
            }
        }
        speech = tts
        onDispose {
            tts.stop()
            tts.shutdown()
            speech = null
        }
    }

    LaunchedEffect(seed) {
        kotlinx.coroutines.delay(700)
        if (sound) speak(context, speech, "السلام عليكم", volume)
    }

    LaunchedEffect(game.history.firstOrNull(), game.round, game.isFinished, sound, volume) {
        val newest = game.history.firstOrNull().orEmpty()
        if (sound && newest.isNotEmpty()) {
            when {
                game.isFinished -> speak(context, speech, "على سلامتك", volume)
                newest.contains("ميسا") -> speak(context, speech, "ميسا", volume)
                newest.contains("ترينغا") -> speak(context, speech, "ترينغا", volume)
                newest.contains("روندا") -> speak(context, speech, "روندا", volume)
            }
        }
    }

    LaunchedEffect(game.sideToPlay, game.playerHand.size, game.opponentHand.size, game.round, mode) {
        if (!game.isFinished && mode != GameMode.LOCAL && game.sideToPlay == Side.OPPONENT) {
            kotlinx.coroutines.delay(650)
            val aiIndex = RondaRules.bestMove(game)
            val captures = game.table.any { it.rank == game.opponentHand[aiIndex].rank }
            if (sound) playCardSfx(context, captures, volume)
            val turn = RondaRules.play(game, aiIndex)
            game = turn.state
        }
    }

    BackHandler(enabled = dialog != null) { dialog = null }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (felt) Brush.verticalGradient(listOf(Color(0xFF0A6045), Color(0xFF043A2B), Color(0xFF022E23)))
                else Brush.verticalGradient(listOf(Color(0xFF74462C), Walnut, Color(0xFF281711)))
            )
            .safeDrawingPadding()
    ) {
        val cardWidth = (maxWidth * 0.205f).coerceIn(64.dp, 88.dp)
        val cardHeight = cardWidth * 1.48f
        val borderWidth = if (maxWidth < 380.dp) 13.dp else 18.dp
        ZelligeEdge(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(borderWidth))
        ZelligeEdge(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(borderWidth))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = borderWidth + 7.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopHud(
                game = game,
                sound = sound,
                onSound = {
                    sound = !sound
                    preferences.edit().putBoolean("sound", sound).apply()
                },
                onRules = { dialog = DialogType.RULES },
                onHistory = { dialog = DialogType.HISTORY },
                onSettings = { dialog = DialogType.SETTINGS },
                onNewGame = {
                    seed++
                    game = RondaRules.newGame(seed, target, mode)
                }
            )

            Spacer(Modifier.height(12.dp))
            OpponentArea(game = game, cardWidth = cardWidth, cardHeight = cardHeight)
            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            if (felt) listOf(Color(0xFF0B664A).copy(alpha = 0.62f), Color(0xFF053C2E).copy(alpha = 0.28f))
                            else listOf(Color(0xFF9C653C).copy(alpha = 0.24f), Color(0xFF1D100B).copy(alpha = 0.2f))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                TabletopGrain(felt = felt)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "الجولة ${game.round}",
                        color = Cream.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DeckStack(
                                count = game.cardsRemaining,
                                width = cardWidth * 0.73f,
                                height = cardHeight * 0.78f
                            )
                            Row(
                                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                game.table.forEach { card ->
                                    PlayingCard(card, cardWidth * 0.88f, cardHeight * 0.88f)
                                }
                                if (game.table.isEmpty()) {
                                    Text("الطاولة خاوْية", color = Cream.copy(alpha = 0.6f), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    AnimatedVisibility(visible = game.announcement != null) {
                        Text(
                            text = game.announcement.orEmpty(),
                            color = Cream,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(30.dp))
                                .background(Emerald.copy(alpha = 0.95f))
                                .border(1.dp, Gold.copy(alpha = 0.85f), RoundedCornerShape(30.dp))
                                .padding(horizontal = 17.dp, vertical = 8.dp)
                        )
                    }
                }
                if (game.isFinished) {
                    GameOverOverlay(
                        playerWon = game.playerScore > game.opponentScore,
                        tied = game.playerScore == game.opponentScore,
                        onRematch = {
                            seed++
                            game = RondaRules.newGame(seed, target, mode)
                        }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            PlayerArea(
                game = game,
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                localMode = mode == GameMode.LOCAL,
                onPlay = { index ->
                    if (!game.isFinished && game.activeHand.indices.contains(index)) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (sound) {
                            val captures = game.table.any { it.rank == game.activeHand[index].rank }
                            playCardSfx(context, captures, volume)
                        }
                        game = RondaRules.play(game, index).state
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            BottomHud(game, mode)
        }
    }

    when (dialog) {
        DialogType.RULES -> InfoDialog(
            title = "قواعد الروندة",
            body = "كل لاعب كيلعب بثلاثة ديال الوراق. لعب ورقة بنفس الرقم باش تاخذها هي والوراق المتتابعة اللي من بعدها: مثلا ٥ كتاخذ ٥ و٦ و٧. إلا ماكان حتى تطابق، خلي الورقة فالطابلة.\n\nروندا: جوج بحال بحال فالتوزيعة (+١). ترينغا: ثلاثة بحال بحال (+٥). ميسا: تصفية الطابلة (+٥). مينتا: تطابق مع ورقة فالطابلة (+١). آخر لقطة كتزيد ورقة الطابلة ونقطة.",
            onDismiss = { dialog = null }
        )
        DialogType.HISTORY -> InfoDialog(
            title = "سجل اللعب",
            body = game.history.take(16).ifEmpty { listOf("مازال ما كاين حتى لعب.") }.joinToString("\n"),
            onDismiss = { dialog = null }
        )
        DialogType.SETTINGS -> SettingsDialog(
            mode = mode,
            target = target,
            felt = felt,
            volume = volume,
            onMode = {
                mode = it
                preferences.edit().putInt("mode", it.ordinal).apply()
                seed++
                game = RondaRules.newGame(seed, target, mode)
            },
            onTarget = {
                target = it
                preferences.edit().putInt("target", it).apply()
                seed++
                game = RondaRules.newGame(seed, target, mode)
            },
            onFelt = {
                felt = it
                preferences.edit().putBoolean("felt", it).apply()
            },
            onVolume = {
                volume = it
                preferences.edit().putFloat("volume", it).apply()
            },
            onDismiss = { dialog = null }
        )
        null -> Unit
    }
}

private enum class DialogType { RULES, HISTORY, SETTINGS }

@Composable
private fun TopHud(
    game: GameState,
    sound: Boolean,
    onSound: () -> Unit,
    onRules: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onNewGame: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xE9221B16))
            .border(1.dp, Gold.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text("السي عبدو", color = Cream, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("الخصم", color = Cream.copy(alpha = 0.56f), fontSize = 10.sp)
        }
        ScoreBadge(game.opponentScore)
        Text(
            "ج ${game.round}",
            color = Gold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            HudButton(if (sound) "♫" else "♪̸", "الصوت", onSound)
            HudButton("؟", "القواعد", onRules)
            HudButton("☷", "السجل", onHistory)
            HudButton("⚙", "الإعدادات", onSettings)
            HudButton("↻", "لعبة جديدة", onNewGame)
        }
    }
}

@Composable
private fun OpponentArea(game: GameState, cardWidth: Dp, cardHeight: Dp) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val reveal = game.mode == GameMode.LOCAL
            val card = game.opponentHand.getOrNull(index)
            if (reveal && card != null) {
                PlayingCard(card, cardWidth * 0.72f, cardHeight * 0.72f)
            } else {
                CardBack(cardWidth * 0.72f, cardHeight * 0.72f)
            }
            if (index < 2) Spacer(Modifier.width(6.dp))
        }
    }
}

@Composable
private fun PlayerArea(
    game: GameState,
    cardWidth: Dp,
    cardHeight: Dp,
    localMode: Boolean,
    onPlay: (Int) -> Unit
) {
    val hand = game.activeHand
    val canPlay = !game.isFinished && (localMode || game.sideToPlay == Side.PLAYER)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth().height(cardHeight + 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            hand.forEachIndexed { index, card ->
                val lift by animateFloatAsState(
                    targetValue = if (canPlay) 1f else 0f,
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    label = "card-lift-$index"
                )
                Box(modifier = Modifier.padding(horizontal = 3.dp).graphicsLift(lift)) {
                    PlayingCard(
                        card = card,
                        width = cardWidth,
                        height = cardHeight,
                        highlighted = canPlay && game.table.any { it.rank == card.rank },
                        enabled = canPlay,
                        onClick = { if (canPlay) onPlay(index) }
                    )
                }
            }
            if (hand.isEmpty() && !game.isFinished) {
                Text("استنى التوزيعة...", color = Cream.copy(alpha = 0.68f), fontSize = 12.sp)
            }
        }
    }
}

private fun Modifier.graphicsLift(progress: Float): Modifier =
    graphicsLayer { translationY = -6.dp.toPx() * progress }

@Composable
private fun BottomHud(game: GameState, mode: GameMode) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xF019231C))
            .border(1.5.dp, Emerald.copy(alpha = 0.95f), RoundedCornerShape(24.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("♛", color = Gold, fontSize = 22.sp)
        Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
            Text(
                when {
                    mode == GameMode.LOCAL && game.sideToPlay == Side.OPPONENT -> "دور الخصم"
                    mode != GameMode.LOCAL && game.sideToPlay == Side.OPPONENT -> "الخصم كيلعب"
                    else -> "نتا"
                },
                color = Cream,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text("الروندة", color = Cream.copy(alpha = 0.58f), fontSize = 10.sp)
        }
        if (mode == GameMode.LOCAL) {
            Text("الدور ${if (game.sideToPlay == Side.PLAYER) "ديالك" else "ديال الخصم"}", color = Cream.copy(alpha = 0.7f), fontSize = 10.sp)
            Spacer(Modifier.width(8.dp))
        }
        ScoreBadge(game.playerScore)
    }
}

@Composable
private fun ScoreBadge(score: Int) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFF6E5B7), Color(0xFFC9A75F))))
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(score.toString(), color = Color(0xFF342616), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

@Composable
private fun HudButton(text: String, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(31.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Cream, fontSize = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PlayingCard(
    card: Card,
    width: Dp,
    height: Dp,
    highlighted: Boolean = false,
    enabled: Boolean = false,
    onClick: () -> Unit = {}
) {
    val suitColor = when (card.suit) {
        Suit.OROS -> Color(0xFFA9781C)
        Suit.COPAS -> Color(0xFFAE4035)
        Suit.ESPADAS -> Color(0xFF345A7A)
        Suit.BASTOS -> Color(0xFF3F704B)
    }
    val cardShape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .width(width)
            .height(height)
            .shadow(if (highlighted) 12.dp else 5.dp, cardShape)
            .clip(cardShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF5DC), Cream, Color(0xFFE7D6B3))))
            .border(
                width = if (highlighted) 2.dp else 1.dp,
                color = if (highlighted) Gold else Color(0xFFB6A27E),
                shape = cardShape
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics {
                contentDescription = "${card.label} ${card.suit.arabicName}"
                if (enabled) role = Role.Button
            }
            .padding(horizontal = 5.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(card.label, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
            Spacer(Modifier.weight(1f))
            Text(card.suit.mark, color = suitColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(Modifier.weight(1f).fillMaxWidth().padding(2.dp)) {
            drawRoundRect(
                Color(0xFF79694E).copy(alpha = 0.75f),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                style = Stroke(0.8.dp.toPx())
            )
            for (notch in listOf(0.18f, 0.5f, 0.82f)) {
                drawLine(suitColor.copy(alpha = 0.72f), Offset(0f, size.height * notch), Offset(3.dp.toPx(), size.height * notch), 1.dp.toPx())
                drawLine(suitColor.copy(alpha = 0.72f), Offset(size.width - 3.dp.toPx(), size.height * notch), Offset(size.width, size.height * notch), 1.dp.toPx())
            }
            val marks = if (card.rank in 10..12) 1 else card.rank.coerceAtMost(7)
            if (card.rank in 10..12) {
                val centerX = size.width / 2
                val headY = size.height * 0.3f
                drawCircle(Gold, size.minDimension * 0.09f, Offset(centerX, headY))
                drawRoundRect(
                    suitColor,
                    topLeft = Offset(centerX - size.width * 0.15f, size.height * 0.42f),
                    size = Size(size.width * 0.3f, size.height * 0.26f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx())
                )
                drawLine(suitColor, Offset(centerX - size.width * 0.13f, size.height * 0.49f), Offset(centerX - size.width * 0.29f, size.height * 0.63f), 2.dp.toPx())
                drawLine(suitColor, Offset(centerX + size.width * 0.13f, size.height * 0.49f), Offset(centerX + size.width * 0.29f, size.height * 0.63f), 2.dp.toPx())
                drawLine(Ink, Offset(centerX - size.width * 0.07f, size.height * 0.68f), Offset(centerX - size.width * 0.11f, size.height * 0.83f), 2.dp.toPx())
                drawLine(Ink, Offset(centerX + size.width * 0.07f, size.height * 0.68f), Offset(centerX + size.width * 0.11f, size.height * 0.83f), 2.dp.toPx())
                if (card.rank == 12) {
                    val crown = Path().apply {
                        moveTo(centerX - size.width * 0.12f, headY - size.height * 0.08f)
                        lineTo(centerX - size.width * 0.08f, headY - size.height * 0.15f)
                        lineTo(centerX, headY - size.height * 0.09f)
                        lineTo(centerX + size.width * 0.08f, headY - size.height * 0.15f)
                        lineTo(centerX + size.width * 0.12f, headY - size.height * 0.08f)
                        close()
                    }
                    drawPath(crown, Gold)
                }
                if (card.rank == 11) {
                    drawLine(Gold, Offset(centerX + size.width * 0.29f, size.height * 0.36f), Offset(centerX + size.width * 0.24f, size.height * 0.79f), 1.5.dp.toPx())
                }
            } else {
                val columns = if (marks < 4) 1 else 2
                val rows = (marks + columns - 1) / columns
                for (index in 0 until marks) {
                    val col = index % columns
                    val row = index / columns
                    val x = size.width * (if (columns == 1) 0.5f else if (col == 0) 0.33f else 0.67f)
                    val y = size.height * ((row + 1f) / (rows + 1f))
                    val radius = size.minDimension * 0.08f
                    when (card.suit) {
                        Suit.OROS -> {
                            drawCircle(Gold, radius, Offset(x, y))
                            drawCircle(suitColor, radius * 0.68f, Offset(x, y), style = Stroke(1.dp.toPx()))
                        }
                        Suit.COPAS -> {
                            drawCircle(suitColor, radius * 0.78f, Offset(x, y - radius * 0.15f))
                            drawCircle(suitColor, radius * 0.65f, Offset(x - radius * 0.5f, y - radius * 0.4f))
                            drawCircle(suitColor, radius * 0.65f, Offset(x + radius * 0.5f, y - radius * 0.4f))
                            drawLine(suitColor, Offset(x, y), Offset(x, y + radius), 1.dp.toPx())
                        }
                        Suit.ESPADAS -> {
                            drawLine(suitColor, Offset(x, y - radius), Offset(x, y + radius), 2.dp.toPx())
                            drawLine(Gold, Offset(x - radius * 0.55f, y), Offset(x + radius * 0.55f, y), 1.dp.toPx())
                            drawCircle(suitColor, radius * 0.14f, Offset(x, y - radius))
                        }
                        Suit.BASTOS -> {
                            drawLine(suitColor, Offset(x, y - radius), Offset(x, y + radius), 2.dp.toPx())
                            drawLine(suitColor, Offset(x - radius * 0.6f, y - radius * 0.5f), Offset(x + radius * 0.6f, y - radius * 0.5f), 2.dp.toPx())
                            drawLine(suitColor, Offset(x - radius * 0.5f, y), Offset(x + radius * 0.5f, y), 2.dp.toPx())
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(card.suit.mark, color = suitColor, fontSize = 11.sp)
            Spacer(Modifier.weight(1f))
            Text(card.label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CardBack(width: Dp, height: Dp) {
    val shape = RoundedCornerShape(9.dp)
    Canvas(
        Modifier
            .width(width)
            .height(height)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(Color(0xFF162D45))
            .padding(4.dp)
            .border(1.dp, Color(0xFFE4DCC8), RoundedCornerShape(6.dp))
    ) {
        drawRect(Color(0xFF203D5B))
        val step = 9.dp.toPx()
        var y = 0f
        while (y < size.height) {
            var x = 0f
            while (x < size.width) {
                val diamond = Path().apply {
                    moveTo(x, y - step / 2)
                    lineTo(x + step / 2, y)
                    lineTo(x, y + step / 2)
                    lineTo(x - step / 2, y)
                    close()
                }
                drawPath(diamond, Color(0xFFB9C9CC).copy(alpha = 0.58f), style = Stroke(0.7.dp.toPx()))
                x += step
            }
            y += step
        }
        drawRoundRect(Color(0xFFC5A45F), size = Size(size.width * 0.43f, size.height * 0.43f), topLeft = Offset(size.width * 0.285f, size.height * 0.285f), style = Stroke(1.dp.toPx()))
        drawCircle(Color(0xFFE7DAB7), size.minDimension * 0.12f, Offset(size.width / 2, size.height / 2), style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun DeckStack(count: Int, width: Dp, height: Dp) {
    Box(Modifier.width(width + 8.dp).height(height + 8.dp), contentAlignment = Alignment.Center) {
        repeat(3) { index ->
            Box(
                Modifier
                    .align(Alignment.Center)
                    .padding(start = (index * 2).dp, top = (index * 2).dp)
                    .width(width)
                    .height(height)
                    .shadow(4.dp, RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1C3750))
                    .border(1.dp, Cream.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
            )
        }
        Text(
            count.toString(),
            color = Cream,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
        )
    }
}

@Composable
private fun ZelligeEdge(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val tile = 18.dp.toPx()
        drawRect(Color(0xFF143E57))
        var y = 0f
        while (y < size.height) {
            val centerX = size.width / 2f
            val diamond = Path().apply {
                moveTo(centerX, y)
                lineTo(centerX + size.width * 0.45f, y + tile / 2f)
                lineTo(centerX, y + tile)
                lineTo(centerX - size.width * 0.45f, y + tile / 2f)
                close()
            }
            drawPath(diamond, if ((y / tile).toInt() % 2 == 0) Color(0xFFC66C45) else Color(0xFF1A8061))
            drawCircle(Color(0xFFE1C57E), size.width * 0.09f, Offset(centerX, y + tile / 2f))
            y += tile
        }
        drawRect(Color(0xFFD6B96E), style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun TabletopGrain(felt: Boolean) {
    if (felt) return
    Canvas(Modifier.fillMaxSize()) {
        for (index in 0..12) {
            val y = size.height * index / 12f
            drawLine(
                Color(0xFFCB8B59).copy(alpha = if (index % 3 == 0) 0.09f else 0.035f),
                Offset(0f, y),
                Offset(size.width, y + size.height * 0.012f),
                strokeWidth = if (index % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
            )
        }
        drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, Color(0x700B0604)),
                center = Offset(size.width / 2, size.height / 2),
                radius = size.maxDimension * 0.82f
            )
        )
    }
}

@Composable
private fun GameOverOverlay(playerWon: Boolean, tied: Boolean, onRematch: () -> Unit) {
    Surface(
        color = Color(0xED1A211A),
        shape = RoundedCornerShape(22.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Gold),
        modifier = Modifier.padding(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                when {
                    tied -> "تعادل!"
                    playerWon -> "مبروك عليك!"
                    else -> "الخصم ربح هاد الجولة"
                },
                color = Cream,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("على سلامتك", color = Gold, fontSize = 13.sp)
            TextButton(onClick = onRematch) { Text("عاود اللعب", color = Cream) }
        }
    }
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = Cream) },
        text = { Text(body, color = Cream.copy(alpha = 0.88f), lineHeight = 22.sp) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("واخا", color = Gold) } },
        containerColor = Color(0xFF283229)
    )
}

@Composable
private fun SettingsDialog(
    mode: GameMode,
    target: Int,
    felt: Boolean,
    volume: Float,
    onMode: (GameMode) -> Unit,
    onTarget: (Int) -> Unit,
    onFelt: (Boolean) -> Unit,
    onVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات اللعب", color = Cream) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("نمط اللعب", color = Gold, fontWeight = FontWeight.Bold)
                SettingChoice("ساهل", mode == GameMode.CASUAL) { onMode(GameMode.CASUAL) }
                SettingChoice("تكتيكي", mode == GameMode.TACTICAL) { onMode(GameMode.TACTICAL) }
                SettingChoice("جوج لاعبين ف نفس الجهاز", mode == GameMode.LOCAL) { onMode(GameMode.LOCAL) }
                Spacer(Modifier.height(4.dp))
                Text("الهدف", color = Gold, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingChoice("٤١", target == 41) { onTarget(41) }
                    SettingChoice("٦١", target == 61) { onTarget(61) }
                }
                Text("مستوى الصوت · ${(volume * 100).toInt()}٪", color = Gold, fontWeight = FontWeight.Bold)
                Slider(
                    value = volume,
                    onValueChange = onVolume,
                    valueRange = 0f..1f
                )
                Spacer(Modifier.height(4.dp))
                SettingChoice(if (felt) "ثيم الخشب" else "ثيم اللباد", true) { onFelt(!felt) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم", color = Gold) } },
        containerColor = Color(0xFF283229)
    )
}

@Composable
private fun SettingChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) Cream else Cream.copy(alpha = 0.76f),
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Emerald.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.055f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    )
}

private fun speak(context: android.content.Context, engine: TextToSpeech?, phrase: String, volume: Float) {
    val clip = when (phrase) {
        "السلام عليكم" -> "audio/start.mp3"
        "ميسا" -> "audio/missa.mp3"
        "روندا" -> "audio/ronda.mp3"
        "ترينغا" -> "audio/tringa.mp3"
        "على سلامتك" -> "audio/end.mp3"
        else -> null
    }
    if (clip != null && playAudioAsset(context, clip, volume)) return
    engine?.setLanguage(Locale("ar", "MA"))
    val parameters = android.os.Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
    }
    engine?.speak(phrase, TextToSpeech.QUEUE_FLUSH, parameters, "ronda-${phrase.hashCode()}")
}

private fun playCardSfx(context: android.content.Context, capture: Boolean, volume: Float) {
    if (playAudioAsset(context, if (capture) "audio/capture.wav" else "audio/slide.wav", volume)) return
    Thread {
        val sampleRate = 22_050
        val duration = if (capture) 0.16f else 0.095f
        val sampleCount = (sampleRate * duration).toInt()
        val random = Random.Default
        val samples = ShortArray(sampleCount) { index ->
            val progress = index.toFloat() / sampleCount
            val envelope = (1f - progress).coerceAtLeast(0f).pow(3f)
            val noise = (random.nextFloat() * 2f - 1f) * envelope *
                if (progress < 0.2f || capture && progress in 0.55f..0.72f) 0.34f else 0.1f
            val thump = sin(2.0 * PI * (if (capture) 175.0 else 265.0) * index / sampleRate).toFloat() *
                envelope * if (capture) 0.42f else 0.18f
            ((noise + thump).coerceIn(-1f, 1f) * volume.coerceIn(0f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (error: IllegalArgumentException) {
            android.util.Log.w("RondaAudio", "Could not create card sound", error)
            return@Thread
        } catch (error: IllegalStateException) {
            android.util.Log.w("RondaAudio", "Could not create card sound", error)
            return@Thread
        }
        try {
            track.write(samples, 0, samples.size)
            track.play()
            Thread.sleep((duration * 1_000).toLong() + 25)
        } catch (error: IllegalStateException) {
            android.util.Log.w("RondaAudio", "Could not play synthesized card sound", error)
        } finally {
            track.release()
        }
    }.start()
}

private fun playAudioAsset(context: android.content.Context, path: String, volume: Float): Boolean {
    val assetName = path.substringAfterLast('/')
    if (context.assets.list("audio")?.contains(assetName) != true) return false
    val descriptor = try {
        context.assets.openFd(path)
    } catch (error: java.io.IOException) {
        android.util.Log.w("RondaAudio", "Could not open audio asset $path", error)
        return false
    }
    val player = MediaPlayer()
    return try {
        player.setDataSource(
            descriptor.fileDescriptor,
            descriptor.startOffset,
            descriptor.length
        )
        player.setOnCompletionListener { it.release() }
        player.setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
        player.setOnErrorListener { mediaPlayer, _, _ ->
            mediaPlayer.release()
            true
        }
        player.prepareAsync()
        true
    } catch (error: java.io.IOException) {
        player.release()
        android.util.Log.w("RondaAudio", "Could not play audio asset $path", error)
        false
    } catch (error: IllegalArgumentException) {
        player.release()
        android.util.Log.w("RondaAudio", "Could not play audio asset $path", error)
        false
    } catch (error: IllegalStateException) {
        player.release()
        android.util.Log.w("RondaAudio", "Could not play audio asset $path", error)
        false
    } finally {
        descriptor.close()
    }
}
