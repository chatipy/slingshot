package com.siteliv.gameslingshot.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siteliv.gameslingshot.R
import com.siteliv.gameslingshot.game.BubbleColor
import com.siteliv.gameslingshot.game.GamePhase
import com.siteliv.gameslingshot.game.GameUiState
import com.siteliv.gameslingshot.game.SlingshotEngine
import com.siteliv.gameslingshot.game.formatScore
import com.siteliv.gameslingshot.ui.canvas.drawFullGameScene
import com.siteliv.gameslingshot.ui.theme.CrystalBlue
import com.siteliv.gameslingshot.ui.theme.DangerCard
import com.siteliv.gameslingshot.ui.theme.DangerRed
import com.siteliv.gameslingshot.ui.theme.ForestAccent
import com.siteliv.gameslingshot.ui.theme.ForestBorder
import com.siteliv.gameslingshot.ui.theme.ForestCard
import com.siteliv.gameslingshot.ui.theme.ForestDeep
import com.siteliv.gameslingshot.ui.theme.MedalGold
import com.siteliv.gameslingshot.ui.theme.TextSecondary

private val HexagonShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(w * 0.5f, 0f)
    lineTo(w, h * 0.25f)
    lineTo(w, h * 0.75f)
    lineTo(w * 0.5f, h)
    lineTo(0f, h * 0.75f)
    lineTo(0f, h * 0.25f)
    close()
}

@Composable
fun GameScreen(
    uiState: GameUiState,
    engine: SlingshotEngine,
    onSelectColor: (BubbleColor) -> Unit,
    onToggleSound: () -> Unit,
    onNextLevel: () -> Unit,
    onResetGame: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onReturnHome()
    }

    val density = LocalDensity.current
    val topInsetPx = WindowInsets.statusBars.getTop(density).toFloat()
    val bottomInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()

    // Drive 60fps Canvas redraws via frame clock
    var frameTick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    engine.step(dt)
                }
                lastNanos = now
                frameTick = now
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestDeep)
    ) {
        // Interactive full-screen game canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("game_playfield_canvas")
                .onSizeChanged { size ->
                    engine.onViewportChanged(
                        widthPx = size.width.toFloat(),
                        heightPx = size.height.toFloat(),
                        densityVal = density.density,
                        topInsetPx = topInsetPx,
                        bottomInsetPx = bottomInsetPx
                    )
                }
                .pointerInput(engine) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        engine.onPointerDown(down.position.x, down.position.y)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                engine.onPointerUp()
                                break
                            }
                            engine.onPointerMove(change.position.x, change.position.y)
                        }
                    }
                }
        ) {
            // Read frameTick so Compose invalidates draw pass each frame
            if (frameTick >= 0L) {
                drawFullGameScene(engine)
            }
        }

        // Top HUD Bar
        TopGameHud(
            uiState = uiState,
            onToggleSound = onToggleSound,
            onReturnHome = onReturnHome,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )

        // Launch Crystal hint badge (shown when ready to drag)
        AnimatedVisibility(
            visible = uiState.showLaunchHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 114.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ForestCard.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, ForestBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = ForestAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.launch_crystal).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = Color.White
                    )
                }
            }
        }

        // Bottom Magic Ammo Selector
        MagicAmmoDock(
            availableColors = uiState.availableColors,
            selectedColor = uiState.selectedColor,
            onSelectColor = onSelectColor,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        )

        // Level Cleared Overlay
        AnimatedVisibility(
            visible = uiState.phase == GamePhase.CLEARED,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            StatusModalOverlay(
                containerColor = ForestCard,
                borderColor = ForestAccent.copy(alpha = 0.35f),
                accentColor = ForestAccent,
                buttonTextColor = ForestDeep,
                icon = Icons.Filled.AutoAwesome,
                title = stringResource(R.string.flight_clear_title),
                description = stringResource(R.string.flight_clear_desc),
                actionLabel = stringResource(R.string.continue_action),
                actionIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                buttonTag = "next_level_button",
                onAction = onNextLevel
            )
        }

        // Game Over Overlay
        AnimatedVisibility(
            visible = uiState.phase == GamePhase.GAMEOVER,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            StatusModalOverlay(
                containerColor = DangerCard,
                borderColor = DangerRed.copy(alpha = 0.4f),
                accentColor = DangerRed,
                buttonTextColor = Color.White,
                icon = Icons.Filled.Warning,
                title = stringResource(R.string.rescue_failed_title),
                description = stringResource(R.string.rescue_failed_desc),
                actionLabel = stringResource(R.string.retry_mission),
                actionIcon = Icons.Filled.Refresh,
                buttonTag = "retry_mission_button",
                onAction = onResetGame
            )
        }
    }
}

@Composable
private fun TopGameHud(
    uiState: GameUiState,
    onToggleSound: () -> Unit,
    onReturnHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveDanger = uiState.shotsUntilWave <= 1
    val pulseAnim = rememberInfiniteTransition(label = "wavePulse")
    val pulseAlpha by pulseAnim.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Column(
        modifier = modifier.widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left group: Back + Score + Best
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = ForestCard.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ForestBorder)
                ) {
                    IconButton(
                        onClick = onReturnHome,
                        modifier = Modifier.testTag("back_to_landing_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_home),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HudStatPill(
                    icon = Icons.Filled.EmojiEvents,
                    iconTint = ForestAccent,
                    label = stringResource(R.string.score_label),
                    value = formatScore(uiState.score),
                    borderColor = ForestBorder
                )

                HudStatPill(
                    icon = Icons.Filled.WorkspacePremium,
                    iconTint = MedalGold,
                    label = stringResource(R.string.best_label),
                    value = formatScore(uiState.highScore),
                    borderColor = ForestBorder
                )
            }

            // Right group: Wave + Level + Sound
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudStatPill(
                    icon = Icons.Filled.ArrowCircleDown,
                    iconTint = if (waveDanger) DangerRed else TextSecondary,
                    label = stringResource(R.string.wave_label),
                    value = uiState.shotsUntilWave.toString(),
                    borderColor = if (waveDanger) DangerRed.copy(alpha = pulseAlpha) else ForestBorder
                )

                HudStatPill(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    iconTint = CrystalBlue,
                    label = stringResource(R.string.level_label),
                    value = uiState.level.toString(),
                    borderColor = ForestBorder
                )

                Surface(
                    shape = CircleShape,
                    color = ForestCard.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ForestBorder)
                ) {
                    IconButton(
                        onClick = onToggleSound,
                        modifier = Modifier.testTag("hud_sound_toggle")
                    ) {
                        Icon(
                            imageVector = if (uiState.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.cd_toggle_sound),
                            tint = if (uiState.soundEnabled) ForestAccent else TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudStatPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    borderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ForestCard.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.sp),
                    color = TextSecondary
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun MagicAmmoDock(
    availableColors: List<BubbleColor>,
    selectedColor: BubbleColor,
    onSelectColor: (BubbleColor) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.switch_magic_ammo).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 2.sp
            ),
            color = TextSecondary.copy(alpha = 0.85f)
        )

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = ForestCard.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, ForestBorder)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                availableColors.forEach { color ->
                    val isSelected = color == selectedColor
                    val cd = stringResource(R.string.cd_select_ammo, color.label)

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("ammo_color_${color.name.lowercase()}")
                            .semantics { contentDescription = cd }
                            .clickable(role = Role.RadioButton) { onSelectColor(color) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 44.dp else 36.dp)
                                .scale(if (isSelected) 1.06f else 1f)
                                .clip(HexagonShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(color.color, color.adjusted(-65))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusModalOverlay(
    containerColor: Color,
    borderColor: Color,
    accentColor: Color,
    buttonTextColor: Color,
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    actionIcon: ImageVector,
    buttonTag: String,
    onAction: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp),
            shape = RoundedCornerShape(36.dp),
            color = containerColor,
            border = BorderStroke(1.5.dp, borderColor),
            tonalElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontStyle = FontStyle.Italic,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag(buttonTag),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = buttonTextColor
                    )
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = actionIcon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
