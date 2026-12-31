package com.siteliv.gameslingshot.ui.canvas

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.siteliv.gameslingshot.game.BubbleColor
import com.siteliv.gameslingshot.game.BubbleType
import com.siteliv.gameslingshot.game.Firefly
import com.siteliv.gameslingshot.game.Particle
import com.siteliv.gameslingshot.game.SlingshotEngine
import com.siteliv.gameslingshot.game.Vec2
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

fun DrawScope.drawNightForestBackground(
    timeSec: Float,
    pointerX: Float
) {
    val w = size.width
    val h = size.height
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF050705), Color(0xFF0C120C))
        ),
        size = size
    )

    val mouseRatio = if (w > 0f) ((pointerX - w / 2f) / (w / 2f)).coerceIn(-1f, 1f) else 0f

    // Layer 1: Distant rolling hills
    val l1Offset = mouseRatio * 20f + sin(timeSec * 0.5f) * 10f
    val hillPath = Path().apply {
        moveTo(0f, h)
        var x = -100f
        while (x <= w + 150f) {
            val hillH = h * 0.16f + sin(x / 260f + timeSec * 0.1f) * (h * 0.045f)
            lineTo(x + l1Offset, h - hillH)
            x += 90f
        }
        lineTo(w + 150f, h)
        close()
    }
    drawPath(hillPath, color = Color(0xFF081008))

    // Layer 2: Midground pine silhouettes
    val l2Offset = mouseRatio * 45f + sin(timeSec * 0.67f) * 14f
    val pineStep = max(90f, w / 6f)
    var px = -pineStep * 2f
    while (px < w + pineStep * 2f) {
        val x = px + l2Offset
        val yBase = h - h * 0.09f + sin(px / 200f) * 18f
        val treeW = pineStep * 0.7f
        val treeH = h * 0.17f
        val pine = Path().apply {
            moveTo(x, yBase)
            lineTo(x + treeW * 0.5f, yBase - treeH)
            lineTo(x + treeW, yBase)
            close()
        }
        drawPath(pine, color = Color(0xFF0A160A))
        px += pineStep
    }

    // Layer 3: Foreground rounded trees
    val l3Offset = mouseRatio * 95f + sin(timeSec) * 18f
    val bushStep = max(180f, w / 3.2f)
    var bx = -bushStep * 2f
    while (bx < w + bushStep * 2f) {
        val x = bx + l3Offset
        val yBase = h - h * 0.03f
        val p1 = Path().apply {
            moveTo(x, yBase)
            quadraticTo(x + bushStep * 0.25f, yBase - h * 0.22f, x + bushStep * 0.5f, yBase)
            close()
        }
        drawPath(p1, color = Color(0xFF0C1A0C))
        val p2 = Path().apply {
            moveTo(x + bushStep * 0.35f, yBase)
            quadraticTo(x + bushStep * 0.6f, yBase - h * 0.19f, x + bushStep * 0.85f, yBase)
            close()
        }
        drawPath(p2, color = Color(0xFF0C1A0C))
        bx += bushStep
    }
}

fun DrawScope.drawFireflies(fireflies: List<Firefly>, timeSec: Float, density: Float) {
    for (f in fireflies) {
        val glow = (sin(timeSec * 2f + f.phase) + 1f) * 0.5f
        val r = f.size * density * 0.6f
        val center = Offset(f.x, f.y)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF59D).copy(alpha = glow * 0.75f),
                    Color(0xFFFFF59D).copy(alpha = 0f)
                ),
                center = center,
                radius = r * 4f
            ),
            radius = r * 4f,
            center = center
        )
        drawCircle(
            color = Color(0xFFFFF59D).copy(alpha = glow * 0.9f),
            radius = r,
            center = center
        )
    }
}

fun DrawScope.drawProjectileCrystal(
    x: Float,
    y: Float,
    radius: Float,
    colorKey: BubbleColor,
    timeSec: Float,
    glow: Boolean = false
) {
    val baseColor = colorKey.color
    val r = radius * 0.88f

    if (glow) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(baseColor.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(x, y),
                radius = r * 2.2f
            ),
            radius = r * 2.2f,
            center = Offset(x, y)
        )
    }

    withTransform({
        translate(left = x, top = y)
        rotate(degrees = (timeSec * 115f) % 360f, pivot = Offset.Zero)
    }) {
        val hexPath = Path().apply {
            for (i in 0 until 6) {
                val ang = (i * PI * 2.0 / 6.0).toFloat()
                val px = cos(ang) * r
                val py = sin(ang) * r
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        drawPath(
            path = hexPath,
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.White,
                    0.35f to baseColor,
                    1f to colorKey.adjusted(-65)
                ),
                center = Offset.Zero,
                radius = r
            )
        )
        drawPath(
            path = hexPath,
            color = Color.White.copy(alpha = 0.45f),
            style = Stroke(width = max(1.5f, radius * 0.06f))
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.9f),
            radius = r * 0.16f,
            center = Offset(r * 0.3f, -r * 0.3f)
        )
    }
}

fun DrawScope.drawBirdEntity(
    x: Float,
    y: Float,
    radius: Float,
    colorKey: BubbleColor,
    timeSec: Float,
    overrideScale: Float = 1f,
    flapPhase: Float = 0f,
    type: BubbleType = BubbleType.NORMAL,
    seed: Float = 0.5f
) {
    if (type == BubbleType.STONE) {
        val r = radius * overrideScale
        val stonePath = Path().apply {
            for (i in 0 until 8) {
                val ang = (i * PI * 2.0 / 8.0).toFloat()
                val jitter = 0.82f + ((sin(seed * 23f + i * 2.7f) + 1f) * 0.5f) * 0.18f
                val px = x + cos(ang) * r * jitter
                val py = y + sin(ang) * r * jitter
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
        drawPath(
            path = stonePath,
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF757575), Color(0xFF424242)),
                center = Offset(x - r * 0.2f, y - r * 0.2f),
                radius = r * 1.2f
            )
        )
        drawPath(
            path = stonePath,
            color = Color(0xFF2B2B2B),
            style = Stroke(width = max(2f, r * 0.09f))
        )
        return
    }

    if (type == BubbleType.BOMB) {
        val r = radius * overrideScale * (1f + sin(timeSec * 10f) * 0.06f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFEF5350).copy(alpha = 0.35f), Color.Transparent),
                center = Offset(x, y),
                radius = r * 1.6f
            ),
            radius = r * 1.6f,
            center = Offset(x, y)
        )
        drawCircle(color = Color(0xFF212121), radius = r, center = Offset(x, y))
        drawCircle(
            color = Color(0xFFEF5350),
            radius = r,
            center = Offset(x, y),
            style = Stroke(width = max(2f, r * 0.1f))
        )
        drawLine(
            color = Color(0xFF8D6E63),
            start = Offset(x, y - r),
            end = Offset(x + r * 0.45f, y - r * 1.45f),
            strokeWidth = max(2f, r * 0.11f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color(0xFFFFEB3B),
            radius = max(3f, r * 0.18f),
            center = Offset(x + r * 0.45f, y - r * 1.45f)
        )
        return
    }

    val baseColor = colorKey.color
    val movementVal = if (flapPhase > 0f) {
        (sin(flapPhase) + 1f) * 0.5f
    } else {
        (sin(timeSec * 3f + seed * 6f) + 1f) * 0.5f
    }
    val breatheScale = 1f + if (flapPhase > 0f) movementVal * 0.2f else movementVal * 0.03f
    val fr = radius * overrideScale * breatheScale
    if (fr <= 1f) return

    // Soft shadow under perched bird
    if (overrideScale >= 0.98f) {
        drawOval(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(x - fr * 0.6f, y + fr * 0.9f),
            size = Size(fr * 1.2f, fr * 0.36f)
        )
    }

    // Flapping wings during rescue flight
    if (flapPhase > 0f) {
        val wingColor = colorKey.adjusted(-42)
        val wingW = fr * 0.85f
        val wingH = max(fr * 0.12f, fr * 0.45f * (1f - movementVal))
        withTransform({
            translate(x - fr * 0.8f, y - fr * 0.2f)
            rotate(-22f, pivot = Offset.Zero)
        }) {
            drawOval(
                color = wingColor,
                topLeft = Offset(-wingW, -wingH),
                size = Size(wingW * 2f, wingH * 2f)
            )
        }
        withTransform({
            translate(x + fr * 0.8f, y - fr * 0.2f)
            rotate(22f, pivot = Offset.Zero)
        }) {
            drawOval(
                color = wingColor,
                topLeft = Offset(-wingW, -wingH),
                size = Size(wingW * 2f, wingH * 2f)
            )
        }
    }

    // Bird body
    drawOval(
        color = baseColor,
        topLeft = Offset(x - fr, y - fr * 0.75f),
        size = Size(fr * 2f, fr * 1.7f)
    )

    // Lighter belly patch
    drawOval(
        color = colorKey.adjusted(52),
        topLeft = Offset(x - fr * 0.65f, y - fr * 0.1f),
        size = Size(fr * 1.3f, fr * 0.9f)
    )

    // Orange triangular beak
    val beak = Path().apply {
        moveTo(x - fr * 0.2f, y - fr * 0.1f)
        lineTo(x + fr * 0.2f, y - fr * 0.1f)
        lineTo(x, y + fr * 0.22f)
        close()
    }
    drawPath(beak, color = Color(0xFFFF9800))

    // Expressive blinking eyes
    val blink = if (sin(timeSec * 0.55f + seed * 10f) > 0.95f) 0.15f else 1f
    val eyeR = fr * 0.18f
    val eyeY = y - fr * 0.35f
    drawOval(
        color = Color.White,
        topLeft = Offset(x - fr * 0.3f - eyeR, eyeY - eyeR * blink),
        size = Size(eyeR * 2f, eyeR * 2f * blink)
    )
    drawOval(
        color = Color.White,
        topLeft = Offset(x + fr * 0.3f - eyeR, eyeY - eyeR * blink),
        size = Size(eyeR * 2f, eyeR * 2f * blink)
    )
    if (blink > 0.5f) {
        drawCircle(color = Color.Black, radius = fr * 0.085f, center = Offset(x - fr * 0.3f, eyeY))
        drawCircle(color = Color.Black, radius = fr * 0.085f, center = Offset(x + fr * 0.3f, eyeY))
    }
}

fun DrawScope.drawSlingshot3D(
    anchor: Vec2,
    pouch: Vec2,
    pointerX: Float,
    timeSec: Float,
    tensionVal: Float,
    bandSnap: Float,
    frameRecoil: Float,
    isDraggingNow: Boolean,
    isFlyingNow: Boolean,
    selectedColor: BubbleColor,
    bubbleRadius: Float,
    scale: Float
) {
    val baseRecoilY = if (frameRecoil > 0f) sin(timeSec * 50f) * frameRecoil * 14f * scale else 0f
    val lean = if (isDraggingNow) ((pointerX - anchor.x) * 0.05f).coerceIn(-18f * scale, 18f * scale) else 0f

    val forkSpread = 56f * scale
    val forkLift = 60f * scale
    val gripDrop = 104f * scale

    val leftFork = Offset(anchor.x - forkSpread + lean * 0.6f, anchor.y - forkLift + baseRecoilY)
    val rightFork = Offset(anchor.x + forkSpread + lean * 0.6f, anchor.y - forkLift + baseRecoilY)
    val leftMid = Offset(anchor.x - 25f * scale + lean, anchor.y - 2f * scale + baseRecoilY)
    val rightMid = Offset(anchor.x + 25f * scale + lean, anchor.y - 2f * scale + baseRecoilY)
    val leftGrip = Offset(anchor.x - 34f * scale + lean, anchor.y + gripDrop + baseRecoilY)
    val rightGrip = Offset(anchor.x + 34f * scale + lean, anchor.y + gripDrop + baseRecoilY)

    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.36f),
        topLeft = Offset(anchor.x + lean * 0.2f - 72f * scale, anchor.y + gripDrop + 4f * scale),
        size = Size(144f * scale, 36f * scale)
    )

    fun drawWoodenArm(p0: Offset, p1: Offset, p2: Offset) {
        val shadowPath = Path().apply {
            moveTo(p0.x + 4f * scale, p0.y + 6f * scale)
            lineTo(p1.x + 4f * scale, p1.y + 6f * scale)
            lineTo(p2.x + 4f * scale, p2.y + 6f * scale)
        }
        drawPath(
            path = shadowPath,
            color = Color.Black.copy(alpha = 0.55f),
            style = Stroke(width = 24f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        val armPath = Path().apply {
            moveTo(p0.x, p0.y)
            lineTo(p1.x, p1.y)
            lineTo(p2.x, p2.y)
        }
        drawPath(
            path = armPath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF2A1610),
                    0.35f to Color(0xFF6D3F2F),
                    0.65f to Color(0xFF4B291E),
                    1f to Color(0xFF24120C)
                ),
                startX = p2.x - 38f * scale,
                endX = p2.x + 38f * scale
            ),
            style = Stroke(width = 20f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Specular highlight
        val specPath = Path().apply {
            moveTo(p0.x - 2.5f * scale, p0.y - 2.5f * scale)
            lineTo(p1.x - 2f * scale, p1.y - 2.5f * scale)
            lineTo(p2.x - 2f * scale, p2.y - 2.5f * scale)
        }
        drawPath(
            path = specPath,
            color = Color.White.copy(alpha = 0.16f),
            style = Stroke(width = 5f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    drawWoodenArm(leftGrip, leftMid, leftFork)
    drawWoodenArm(rightGrip, rightMid, rightFork)

    // Fork wraps
    listOf(leftFork, rightFork).forEach { p ->
        drawCircle(color = Color(0xFF1D1D1D), radius = 8.5f * scale, center = p)
        drawCircle(
            color = Color.White.copy(alpha = 0.18f),
            radius = 3.2f * scale,
            center = Offset(p.x - 2.5f * scale, p.y - 2.5f * scale)
        )
    }

    val bandWidth = max(3f * scale, (9.5f - tensionVal * 4.5f) * scale)
    fun drawRubberBand(fork: Offset, isLeft: Boolean) {
        val wobble = if (bandSnap > 0f) sin(timeSec * 90f) * bandSnap * 48f * scale else 0f
        val mid = Offset(
            anchor.x + (if (isLeft) -16f else 16f) * scale,
            anchor.y - 64f * scale + wobble + baseRecoilY
        )
        val end = if (!isFlyingNow) Offset(pouch.x, pouch.y) else fork

        val bandPath = Path().apply {
            moveTo(fork.x, fork.y)
            quadraticTo(mid.x, mid.y, end.x, end.y)
        }
        drawPath(
            path = bandPath,
            color = Color.Black.copy(alpha = 0.55f),
            style = Stroke(width = bandWidth + 3f * scale, cap = StrokeCap.Round)
        )
        drawPath(
            path = bandPath,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF151515), Color(0xFF2D2D2D), Color(0xFF0E0E0E)),
                start = fork,
                end = end
            ),
            style = Stroke(width = bandWidth, cap = StrokeCap.Round)
        )
        drawPath(
            path = bandPath,
            color = Color.White.copy(alpha = 0.14f),
            style = Stroke(width = max(1f, bandWidth * 0.25f), cap = StrokeCap.Round)
        )
    }

    if (!isFlyingNow || bandSnap > 0.01f) {
        drawRubberBand(rightFork, false)
        drawRubberBand(leftFork, true)
    }

    if (!isFlyingNow || isDraggingNow) {
        val angleDeg = (atan2(pouch.y - anchor.y, pouch.x - anchor.x) * 180.0 / PI).toFloat()
        val pw = 36f * scale
        val ph = 22f * scale
        withTransform({
            translate(left = pouch.x, top = pouch.y)
            rotate(degrees = angleDeg, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.45f),
                topLeft = Offset(-pw / 2f + 2f * scale, -ph / 2f + 3f * scale),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(7f * scale, 7f * scale)
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color(0xFF2B1A12),
                        0.45f to Color(0xFF6D4C41),
                        1f to Color(0xFF1B100C)
                    ),
                    startX = -pw / 2f,
                    endX = pw / 2f
                ),
                topLeft = Offset(-pw / 2f, -ph / 2f),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(7f * scale, 7f * scale)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.16f),
                topLeft = Offset(-pw * 0.36f, -ph * 0.28f),
                size = Size(pw * 0.72f, ph * 0.56f),
                cornerRadius = CornerRadius(5f * scale, 5f * scale),
                style = Stroke(
                    width = 1.2f * scale,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * scale, 3f * scale))
                )
            )
        }
        drawProjectileCrystal(
            x = pouch.x,
            y = pouch.y,
            radius = bubbleRadius,
            colorKey = selectedColor,
            timeSec = timeSec,
            glow = isDraggingNow
        )
    }
}

fun DrawScope.drawParticles(particles: List<Particle>) {
    for (p in particles) {
        val alpha = p.life.coerceIn(0f, 1f)
        val rot = p.rotation
        if (rot != null) {
            withTransform({
                translate(p.x, p.y)
                rotate((rot * 180.0 / PI).toFloat(), pivot = Offset.Zero)
            }) {
                drawOval(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(-p.size, -p.size * 0.4f),
                    size = Size(p.size * 2f, p.size * 0.8f)
                )
            }
        } else {
            drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = max(1f, p.size),
                center = Offset(p.x, p.y)
            )
        }
    }
}

fun DrawScope.drawFullGameScene(engine: SlingshotEngine) {
    val timeSec = engine.elapsedSec
    drawNightForestBackground(timeSec, engine.pointerPos.x)
    drawFireflies(engine.fireflies, timeSec, engine.density)

    // Danger zone warning gradient
    val dangerY = engine.dangerLineY()
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFEF5350).copy(alpha = 0.40f), Color.Transparent),
            startY = dangerY,
            endY = dangerY + 64f * engine.density
        ),
        topLeft = Offset(0f, dangerY),
        size = Size(size.width, 64f * engine.density)
    )
    drawLine(
        color = Color(0xFFEF5350).copy(alpha = 0.55f),
        start = Offset(0f, dangerY),
        end = Offset(size.width, dangerY),
        strokeWidth = 1.5f * engine.density,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * engine.density, 8f * engine.density))
    )

    // Trajectory preview dots while aiming
    val dots = engine.computeTrajectoryDots()
    dots.forEachIndexed { idx, (pt, alpha) ->
        val r = max(1.8f * engine.density, (4.2f - idx * 0.25f) * engine.density)
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = r,
            center = Offset(pt.x, pt.y)
        )
    }

    // Slingshot & pouch
    val slingScale = (engine.density * 0.42f).coerceIn(0.65f, 1.35f)
    drawSlingshot3D(
        anchor = engine.anchorPos,
        pouch = engine.ballPos,
        pointerX = engine.pointerPos.x,
        timeSec = timeSec,
        tensionVal = engine.currentTension(),
        bandSnap = engine.bandSnap,
        frameRecoil = engine.frameRecoil,
        isDraggingNow = engine.isDragging,
        isFlyingNow = engine.isFlying,
        selectedColor = engine.selectedColor,
        bubbleRadius = engine.bubbleRadius,
        scale = slingScale
    )

    // Flying projectile crystal
    if (engine.isFlying) {
        drawProjectileCrystal(
            x = engine.ballPos.x,
            y = engine.ballPos.y,
            radius = engine.bubbleRadius,
            colorKey = engine.selectedColor,
            timeSec = timeSec,
            glow = true
        )
    }

    // Active bird/stone/bomb grid
    for (b in engine.bubbles) {
        if (b.active) {
            drawBirdEntity(
                x = b.x,
                y = b.y,
                radius = engine.bubbleRadius,
                colorKey = b.color,
                timeSec = timeSec,
                overrideScale = 1f,
                flapPhase = 0f,
                type = b.type,
                seed = b.seed
            )
        }
    }

    // Rescued birds flying off
    for (fb in engine.flyingBirds) {
        drawBirdEntity(
            x = fb.x,
            y = fb.y,
            radius = engine.bubbleRadius,
            colorKey = fb.color,
            timeSec = timeSec,
            overrideScale = fb.scale.coerceAtLeast(0f),
            flapPhase = fb.flapPhase,
            type = BubbleType.NORMAL
        )
    }

    // Feathers & flight trail sparks
    drawParticles(engine.particles)
}

fun DrawScope.drawHeroCrystal(timeSec: Float) {
    val cx = size.width / 2f
    val cy = size.height / 2f + sin(timeSec * 1.25f) * (size.height * 0.045f)
    val baseColor = BubbleColor.BLUE.color
    val r = min(size.width, size.height) * 0.28f

    withTransform({
        translate(cx, cy)
        rotate(degrees = (timeSec * 48f) % 360f, pivot = Offset.Zero)
    }) {
        // Soft layered aura glow
        for (j in 4 downTo 1) {
            val glowR = r * (1f + j * 0.26f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(baseColor.copy(alpha = 0.14f / j), Color.Transparent),
                    center = Offset.Zero,
                    radius = glowR
                ),
                radius = glowR,
                center = Offset.Zero
            )
        }

        val hex = Path().apply {
            for (i in 0 until 6) {
                val ang = (i * PI * 2.0 / 6.0).toFloat()
                val px = cos(ang) * r
                val py = sin(ang) * r
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }

        drawPath(
            path = hex,
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.White,
                    0.32f to baseColor,
                    1f to BubbleColor.BLUE.adjusted(-95)
                ),
                center = Offset.Zero,
                radius = r
            )
        )
        drawPath(
            path = hex,
            color = Color.White.copy(alpha = 0.72f),
            style = Stroke(width = max(2f, r * 0.045f))
        )
        for (i in 0 until 6) {
            val ang = (i * PI * 2.0 / 6.0).toFloat()
            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset.Zero,
                end = Offset(cos(ang) * r, sin(ang) * r),
                strokeWidth = max(1f, r * 0.02f)
            )
        }
    }
}

fun DrawScope.drawHeroGamePreview(timeSec: Float) {
    val w = size.width
    val h = size.height

    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF050705), Color(0xFF0C120C))),
        size = size
    )

    val horizonY = h * 0.26f
    val gridColor = Color(0xFF81C784).copy(alpha = 0.12f)
    for (i in -8..8) {
        val x0 = w / 2f + i * (w * 0.10f)
        drawLine(gridColor, Offset(x0, h), Offset(w / 2f, horizonY), strokeWidth = 1.5f)
    }
    for (i in 0 until 9) {
        val p = i / 9f
        val y = horizonY + p.pow(1.6f) * (h - horizonY)
        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
    }

    // Perspective playboard plane
    val planeTop = horizonY + h * 0.05f
    val planeBottom = h * 0.92f
    val planePath = Path().apply {
        moveTo(w * 0.18f, planeTop)
        lineTo(w * 0.82f, planeTop)
        lineTo(w * 0.94f, planeBottom)
        lineTo(w * 0.06f, planeBottom)
        close()
    }
    drawPath(
        path = planePath,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.3f)),
            startY = planeTop,
            endY = planeBottom
        )
    )
    drawPath(planePath, color = Color.White.copy(alpha = 0.10f), style = Stroke(width = 2f))

    // Depth-scaled floating forest birds
    val baseR = min(w, h) * 0.062f
    val wave = sin(timeSec * 1.1f) * (h * 0.025f)
    val previewBirds = listOf(
        Triple(Offset(w * 0.65f, h * 0.40f + wave * 0.7f), BubbleColor.RED, 0.28f),
        Triple(Offset(w * 0.36f, h * 0.44f + wave), BubbleColor.BLUE, 0.35f),
        Triple(Offset(w * 0.51f, h * 0.48f - wave * 0.4f), BubbleColor.GREEN, 0.45f),
        Triple(Offset(w * 0.59f, h * 0.58f), BubbleColor.PURPLE, 0.60f),
        Triple(Offset(w * 0.43f, h * 0.60f - wave * 0.3f), BubbleColor.YELLOW, 0.64f)
    )
    for ((pos, color, depth) in previewBirds) {
        val scale = 0.72f + depth * 0.65f
        drawBirdEntity(
            x = pos.x,
            y = pos.y,
            radius = baseR * scale,
            colorKey = color,
            timeSec = timeSec
        )
    }

    // Slingshot preview at bottom
    val previewScale = (min(w, h) / 300f).coerceIn(0.45f, 1.1f)
    drawSlingshot3D(
        anchor = Vec2(w / 2f, h * 0.85f),
        pouch = Vec2(w / 2f, h * 0.76f),
        pointerX = w / 2f,
        timeSec = timeSec,
        tensionVal = 0.35f,
        bandSnap = 0f,
        frameRecoil = 0f,
        isDraggingNow = true,
        isFlyingNow = false,
        selectedColor = BubbleColor.BLUE,
        bubbleRadius = baseR * 1.05f,
        scale = previewScale
    )

    // Vignette
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
            center = Offset(w / 2f, h / 2f),
            radius = max(w, h) * 0.72f
        ),
        size = size
    )
}
