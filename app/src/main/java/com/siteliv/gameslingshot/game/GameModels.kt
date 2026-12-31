package com.siteliv.gameslingshot.game

import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

enum class BubbleColor(
    val color: Color,
    val points: Int,
    val label: String,
    val birdName: String
) {
    RED(Color(0xFFEF5350), 100, "Red", "Cardinal"),
    BLUE(Color(0xFF42A5F5), 150, "Blue", "Blue Jay"),
    GREEN(Color(0xFF66BB6A), 200, "Green", "Parrot"),
    YELLOW(Color(0xFFFFEE58), 250, "Yellow", "Canary"),
    PURPLE(Color(0xFFAB47BC), 300, "Purple", "Martin"),
    ORANGE(Color(0xFFFFA726), 500, "Orange", "Oriole");

    fun adjusted(amount: Int): Color {
        val delta = amount / 255f
        return Color(
            red = (color.red + delta).coerceIn(0f, 1f),
            green = (color.green + delta).coerceIn(0f, 1f),
            blue = (color.blue + delta).coerceIn(0f, 1f),
            alpha = color.alpha
        )
    }
}

enum class BubbleType {
    NORMAL,
    STONE,
    BOMB
}

enum class GamePhase {
    LANDING,
    PLAYING,
    CLEARED,
    GAMEOVER
}

data class Vec2(
    var x: Float = 0f,
    var y: Float = 0f
) {
    fun copyOf(): Vec2 = Vec2(x, y)
}

data class Bubble(
    val id: Long,
    var row: Int,
    var col: Int,
    var x: Float,
    var y: Float,
    val color: BubbleColor,
    var active: Boolean = true,
    val type: BubbleType = BubbleType.NORMAL,
    val seed: Float = 0.5f
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val color: Color,
    var rotation: Float? = null,
    val vr: Float = 0f,
    val size: Float = 4f
)

data class Firefly(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val phase: Float
)

data class FlyingBird(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: BubbleColor,
    var life: Float = 1f,
    var scale: Float = 1f,
    var flapPhase: Float = 0f
)

data class GameUiState(
    val phase: GamePhase = GamePhase.LANDING,
    val score: Int = 0,
    val highScore: Int = 0,
    val level: Int = 1,
    val selectedColor: BubbleColor = BubbleColor.RED,
    val availableColors: List<BubbleColor> = listOf(BubbleColor.RED, BubbleColor.BLUE, BubbleColor.GREEN),
    val soundEnabled: Boolean = true,
    val shotsUntilWave: Int = 6,
    val showLaunchHint: Boolean = true
)

fun formatScore(value: Int): String {
    val s = value.toString()
    val sb = StringBuilder()
    for (i in s.indices) {
        if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
        sb.append(s[i])
    }
    return sb.toString()
}
