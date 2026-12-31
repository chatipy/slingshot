package com.siteliv.gameslingshot.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siteliv.gameslingshot.R
import com.siteliv.gameslingshot.game.GameUiState
import com.siteliv.gameslingshot.game.formatScore
import com.siteliv.gameslingshot.ui.canvas.drawHeroCrystal
import com.siteliv.gameslingshot.ui.canvas.drawHeroGamePreview
import com.siteliv.gameslingshot.ui.canvas.drawNightForestBackground
import com.siteliv.gameslingshot.ui.theme.CrystalBlue
import com.siteliv.gameslingshot.ui.theme.DangerRed
import com.siteliv.gameslingshot.ui.theme.ForestAccent
import com.siteliv.gameslingshot.ui.theme.ForestDeep
import com.siteliv.gameslingshot.ui.theme.MedalGold
import com.siteliv.gameslingshot.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class TerrainVertex(val x: Float, val y: Float, val z: Float)

private data class FeatureSpec(
    val icon: ImageVector,
    val tint: Color,
    val titleRes: Int,
    val descRes: Int
)

@Composable
fun LandingScreen(
    uiState: GameUiState,
    onStartMission: () -> Unit,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier
) {
    var timeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec += dt
                }
                lastNanos = now
            }
        }
    }

    val terrainPoints = remember {
        val rng = Random(42)
        List(36) {
            TerrainVertex(
                x = (rng.nextFloat() - 0.5f) * 10f,
                y = rng.nextFloat() * 5f,
                z = rng.nextFloat() * 10f
            )
        }
    }

    val features = remember {
        listOf(
            FeatureSpec(Icons.Filled.GpsFixed, CrystalBlue, R.string.feat_precision_title, R.string.feat_precision_desc),
            FeatureSpec(Icons.Filled.Landscape, Color(0xFF9E9E9E), R.string.feat_stones_title, R.string.feat_stones_desc),
            FeatureSpec(Icons.Filled.LocalFireDepartment, DangerRed, R.string.feat_bombs_title, R.string.feat_bombs_desc),
            FeatureSpec(Icons.Filled.Shield, Color(0xFFFFB74D), R.string.feat_waves_title, R.string.feat_waves_desc)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ForestDeep)
    ) {
        // Animated Night Forest + 3D rotating wireframe terrain backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawNightForestBackground(timeSec, size.width / 2f)

            val cx = size.width / 2f
            val cy = size.height * 0.58f
            val rot = timeSec * 0.25f
            val cosR = cos(rot)
            val sinR = sin(rot)
            val fov = 420f
            val lineColor = ForestAccent.copy(alpha = 0.14f)

            terrainPoints.forEachIndexed { idx, p ->
                val tx = p.x * cosR - p.z * sinR
                val tz = p.x * sinR + p.z * cosR + 6f
                val zDepth = tz * 100f
                if (fov + zDepth <= 0f) return@forEachIndexed
                val sc = fov / (fov + zDepth)
                if (sc <= 0f) return@forEachIndexed
                val x2d = cx + tx * sc * 420f
                val y2d = cy - (p.y - 2f) * sc * 420f

                drawCircle(
                    color = ForestAccent.copy(alpha = (sc * 0.55f).coerceIn(0f, 1f)),
                    radius = (3f * sc).coerceAtLeast(1f),
                    center = Offset(x2d, y2d)
                )

                val next = terrainPoints[(idx + 1) % terrainPoints.size]
                val ntx = next.x * cosR - next.z * sinR
                val ntz = next.x * sinR + next.z * cosR + 6f
                val nzDepth = ntz * 100f
                if (fov + nzDepth > 0f) {
                    val nsc = fov / (fov + nzDepth)
                    if (nsc > 0f) {
                        val nx2d = cx + ntx * nsc * 420f
                        val ny2d = cy - (next.y - 2f) * nsc * 420f
                        drawLine(lineColor, Offset(x2d, y2d), Offset(nx2d, ny2d), strokeWidth = 1.5f)
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWide = maxWidth >= 600.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Rotating 3D sapphire crystal hero
                    Canvas(
                        modifier = Modifier
                            .size(if (isWide) 180.dp else 148.dp)
                            .testTag("hero_crystal_canvas")
                    ) {
                        drawHeroCrystal(timeSec)
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Title & Night Forest Edition banner
                    Text(
                        text = stringResource(R.string.game_title).uppercase(),
                        style = if (isWide) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
                        fontStyle = FontStyle.Italic,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, ForestAccent)
                                    )
                                )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.game_subtitle).uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = 3.2.sp,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            ),
                            color = ForestAccent
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(ForestAccent, Color.Transparent)
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Live 3D Gameplay Preview Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isWide) Modifier.aspectRatio(16f / 9f) else Modifier.height(190.dp)
                            )
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawHeroGamePreview(timeSec)
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Feature Cards (4-across on tablets, 2x2 on phones)
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            features.forEach { feat ->
                                FeatureCard(feat = feat, modifier = Modifier.weight(1f))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FeatureCard(feat = features[0], modifier = Modifier.weight(1f))
                                FeatureCard(feat = features[1], modifier = Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FeatureCard(feat = features[2], modifier = Modifier.weight(1f))
                                FeatureCard(feat = features[3], modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Primary Start Mission CTA
                    Button(
                        onClick = onStartMission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .height(60.dp)
                            .testTag("start_mission_button"),
                        shape = RoundedCornerShape(30.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ForestAccent,
                            contentColor = ForestDeep
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.start_mission),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                letterSpacing = 1.sp
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Best Score pill + Sound toggle
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = MedalGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.best_score_label).uppercase()}: ${formatScore(uiState.highScore)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 1.4.sp
                                    ),
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                        ) {
                            IconButton(
                                onClick = onToggleSound,
                                modifier = Modifier.testTag("landing_sound_toggle")
                            ) {
                                Icon(
                                    imageVector = if (uiState.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = stringResource(R.string.cd_toggle_sound),
                                    tint = if (uiState.soundEnabled) ForestAccent else TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(
    feat: FeatureSpec,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = feat.icon,
                contentDescription = null,
                tint = feat.tint,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(feat.titleRes).uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(feat.descRes),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
