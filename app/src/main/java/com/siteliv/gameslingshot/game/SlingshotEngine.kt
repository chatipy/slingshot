package com.siteliv.gameslingshot.game

import androidx.compose.ui.graphics.Color
import com.siteliv.gameslingshot.audio.ForestAudioEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure physics, hexagonal grid, matching, wave progression, and particle engine
 * for Slingshot Bird Rescue. Operates in canvas pixels scaled by device density.
 */
class SlingshotEngine(
    private val audioEngine: ForestAudioEngine,
    private val onStateSnapshot: (
        phase: GamePhase,
        score: Int,
        level: Int,
        selectedColor: BubbleColor,
        availableColors: List<BubbleColor>,
        shotsUntilWave: Int,
        showLaunchHint: Boolean
    ) -> Unit
) {
    companion object {
        const val GRID_COLS = 12
        const val GRID_ROWS = 14
        const val DANGER_ROW_LIMIT = 9
        const val MIN_FORCE_MULT = 0.16f
        const val MAX_FORCE_MULT = 0.44f
    }

    var canvasWidth: Float = 0f
        private set
    var canvasHeight: Float = 0f
        private set
    var density: Float = 2.5f
        private set
    var bubbleRadius: Float = 36f
        private set
    var topOffset: Float = 260f
        private set
    var maxDragDist: Float = 320f
        private set

    val anchorPos = Vec2()
    val ballPos = Vec2()
    val ballVel = Vec2()
    val pointerPos = Vec2()

    var isDragging: Boolean = false
        private set
    var isFlying: Boolean = false
        private set
    var bandSnap: Float = 0f
        private set
    var frameRecoil: Float = 0f
        private set
    var elapsedSec: Float = 0f
        private set

    val bubbles = mutableListOf<Bubble>()
    val particles = mutableListOf<Particle>()
    val fireflies = mutableListOf<Firefly>()
    val flyingBirds = mutableListOf<FlyingBird>()

    var phase: GamePhase = GamePhase.LANDING
        private set
    var score: Int = 0
        private set
    var level: Int = 1
        private set
    var selectedColor: BubbleColor = BubbleColor.RED
        private set
    var availableColors: List<BubbleColor> = listOf(BubbleColor.RED, BubbleColor.BLUE, BubbleColor.GREEN)
        private set
    var shotsUntilWave: Int = 6
        private set

    private var nextId: Long = 1L
    private var flightElapsedSec: Float = 0f
    private var lastTension: Float = 0f
    private var pendingDisconnectDelay: Float = -1f
    private var gridInitialized: Boolean = false

    init {
        repeat(40) {
            fireflies.add(
                Firefly(
                    x = Random.nextFloat() * 1400f,
                    y = Random.nextFloat() * 2400f,
                    vx = (Random.nextFloat() - 0.5f) * 32f,
                    vy = (Random.nextFloat() - 0.5f) * 32f,
                    size = 1.4f + Random.nextFloat() * 2.6f,
                    phase = Random.nextFloat() * (PI.toFloat() * 2f)
                )
            )
        }
    }

    fun onViewportChanged(
        widthPx: Float,
        heightPx: Float,
        densityVal: Float,
        topInsetPx: Float,
        bottomInsetPx: Float
    ) {
        if (widthPx <= 0f || heightPx <= 0f) return
        val sizeChanged = abs(widthPx - canvasWidth) > 2f || abs(heightPx - canvasHeight) > 2f
        canvasWidth = widthPx
        canvasHeight = heightPx
        density = densityVal.coerceAtLeast(1f)

        val boardWidth = min(widthPx, 600f * density)
        val horizontalPadding = 16f * density
        bubbleRadius = ((boardWidth - horizontalPadding) / (GRID_COLS * 2f))
            .coerceIn(13f * density, 24f * density)

        topOffset = topInsetPx + (if (widthPx / density < 420f) 96f else 112f) * density
        val bottomOffset = bottomInsetPx + 178f * density
        maxDragDist = min(145f * density, heightPx * 0.22f).coerceAtLeast(80f * density)

        anchorPos.x = widthPx / 2f
        anchorPos.y = (heightPx - bottomOffset).coerceAtLeast(topOffset + DANGER_ROW_LIMIT * bubbleRadius * 2.2f + bubbleRadius * 3f)

        if (!isDragging && !isFlying) {
            ballPos.x = anchorPos.x
            ballPos.y = anchorPos.y
        }
        if (pointerPos.x == 0f && pointerPos.y == 0f) {
            pointerPos.x = widthPx / 2f
            pointerPos.y = heightPx / 2f
        }

        if (sizeChanged && bubbles.isNotEmpty()) {
            bubbles.forEach { b ->
                val p = getBubblePos(b.row, b.col)
                b.x = p.x
                b.y = p.y
            }
        }

        if (phase == GamePhase.PLAYING && !gridInitialized) {
            initGrid(level)
        }
    }

    fun startMission() {
        phase = GamePhase.PLAYING
        if (canvasWidth > 0f && canvasHeight > 0f) {
            initGrid(level)
        } else {
            gridInitialized = false
        }
        emitSnapshot()
    }

    fun returnToLanding() {
        phase = GamePhase.LANDING
        isDragging = false
        isFlying = false
        emitSnapshot()
    }

    fun nextLevel() {
        level += 1
        phase = GamePhase.PLAYING
        isDragging = false
        isFlying = false
        initGrid(level)
        audioEngine.playLevelUp()
        emitSnapshot()
    }

    fun resetGame() {
        score = 0
        level = 1
        phase = GamePhase.PLAYING
        isDragging = false
        isFlying = false
        particles.clear()
        flyingBirds.clear()
        initGrid(1)
        emitSnapshot()
    }

    fun selectColor(color: BubbleColor) {
        if (selectedColor != color) {
            selectedColor = color
            emitSnapshot()
        }
    }

    fun onPointerDown(x: Float, y: Float) {
        pointerPos.x = x
        pointerPos.y = y
        if (phase != GamePhase.PLAYING || isFlying) return
        val grabRadius = max(84f * density, bubbleRadius * 3.8f)
        val dist = hypot(x - ballPos.x, y - ballPos.y)
        if (dist < grabRadius) {
            isDragging = true
            lastTension = 0f
            emitSnapshot()
        }
    }

    fun onPointerMove(x: Float, y: Float) {
        pointerPos.x = x
        pointerPos.y = y
    }

    fun onPointerUp() {
        if (!isDragging) return
        isDragging = false
        val dx = anchorPos.x - ballPos.x
        val dy = anchorPos.y - ballPos.y
        val pullDist = hypot(dx, dy)
        val minPull = 24f * density

        if (pullDist > minPull) {
            isFlying = true
            flightElapsedSec = 0f
            val p = min(pullDist / maxDragDist, 1f)
            val mult = MIN_FORCE_MULT + (MAX_FORCE_MULT - MIN_FORCE_MULT) * p * p
            ballVel.x = dx * mult
            ballVel.y = dy * mult
            audioEngine.playLaunchSound()
            bandSnap = 1f
            frameRecoil = 1f

            if (shotsUntilWave <= 1) {
                shiftBoardDown()
                shotsUntilWave = max(3, 7 - (level / 4))
            } else {
                shotsUntilWave -= 1
            }
        } else {
            ballPos.x = anchorPos.x
            ballPos.y = anchorPos.y
        }
        emitSnapshot()
    }

    fun dangerLineY(): Float {
        val rowHeight = bubbleRadius * 2.2f
        return bubbleRadius + topOffset + DANGER_ROW_LIMIT * rowHeight + bubbleRadius
    }

    fun getBubblePos(row: Int, col: Int): Vec2 {
        val rowHeight = bubbleRadius * 2.2f
        val xOffset = (canvasWidth - (GRID_COLS * bubbleRadius * 2f)) / 2f + bubbleRadius
        val isOdd = row % 2 != 0
        val x = xOffset + col * (bubbleRadius * 2f) + (if (isOdd) bubbleRadius else 0f)
        val y = bubbleRadius + topOffset + row * rowHeight
        return Vec2(x, y)
    }

    fun initGrid(currentLevel: Int) {
        bubbles.clear()
        pendingDisconnectDelay = -1f
        val allColors = BubbleColor.entries
        val speciesCount = min(3 + currentLevel / 3, allColors.size)
        val activeSpecies = allColors.subList(0, speciesCount)
        val rows = min(4 + currentLevel / 2, 8)

        for (r in 0 until rows) {
            val colsInRow = if (r % 2 != 0) GRID_COLS - 1 else GRID_COLS
            for (c in 0 until colsInRow) {
                val shouldPlace = when {
                    currentLevel % 3 == 0 -> abs(c - (colsInRow / 2f)) + abs(r - 2f) < 4f
                    currentLevel % 2 == 0 -> (c + r) % 2 == 0
                    else -> r < (if (currentLevel < 5) 3 else 5)
                }

                if (!shouldPlace) continue

                var type = BubbleType.NORMAL
                if (currentLevel >= 4 && Random.nextFloat() < 0.08f) {
                    type = BubbleType.STONE
                }
                if (type == BubbleType.NORMAL && currentLevel >= 6 && Random.nextFloat() < 0.04f) {
                    type = BubbleType.BOMB
                }

                val pos = getBubblePos(r, c)
                bubbles.add(
                    Bubble(
                        id = nextId++,
                        row = r,
                        col = c,
                        x = pos.x,
                        y = pos.y,
                        color = activeSpecies[Random.nextInt(activeSpecies.size)],
                        active = true,
                        type = type,
                        seed = Random.nextFloat()
                    )
                )
            }
        }

        // Guarantee at least one normal bubble exists
        if (bubbles.none { it.active && it.type == BubbleType.NORMAL }) {
            val pos = getBubblePos(0, GRID_COLS / 2)
            bubbles.add(
                Bubble(
                    id = nextId++,
                    row = 0,
                    col = GRID_COLS / 2,
                    x = pos.x,
                    y = pos.y,
                    color = activeSpecies.first(),
                    active = true,
                    type = BubbleType.NORMAL
                )
            )
        }

        gridInitialized = true
        shotsUntilWave = max(3, 7 - (currentLevel / 4))
        updateAvailableColors()
        ballPos.x = anchorPos.x
        ballPos.y = anchorPos.y
        emitSnapshot()
    }

    private fun updateAvailableColors() {
        val activeSet = linkedSetOf<BubbleColor>()
        for (b in bubbles) {
            if (b.active && b.type == BubbleType.NORMAL) {
                activeSet.add(b.color)
            }
        }
        val ordered = BubbleColor.entries.filter { it in activeSet }
        availableColors = ordered
        if (selectedColor !in activeSet && ordered.isNotEmpty()) {
            selectedColor = ordered.first()
        }
    }

    private fun shiftBoardDown() {
        for (b in bubbles) {
            if (!b.active) continue
            b.row += 1
            val p = getBubblePos(b.row, b.col)
            b.x = p.x
            b.y = p.y
        }

        val allColors = BubbleColor.entries
        val speciesCount = min(3 + level / 3, allColors.size)
        val activeSpecies = allColors.subList(0, speciesCount)

        for (c in 0 until GRID_COLS) {
            if (Random.nextFloat() > 0.15f) {
                val p = getBubblePos(0, c)
                val type = if (Random.nextFloat() < 0.05f && level >= 4) BubbleType.STONE else BubbleType.NORMAL
                bubbles.add(
                    Bubble(
                        id = nextId++,
                        row = 0,
                        col = c,
                        x = p.x,
                        y = p.y,
                        color = activeSpecies[Random.nextInt(activeSpecies.size)],
                        active = true,
                        type = type,
                        seed = Random.nextFloat()
                    )
                )
            }
        }

        if (bubbles.any { it.active && it.row >= DANGER_ROW_LIMIT }) {
            phase = GamePhase.GAMEOVER
        }
        updateAvailableColors()
    }

    fun step(dtSec: Float) {
        val clampedDt = dtSec.coerceIn(0.001f, 0.05f)
        val frameScale = clampedDt * 60f
        elapsedSec += clampedDt

        // Update ambient fireflies
        if (canvasWidth > 0f && canvasHeight > 0f) {
            for (f in fireflies) {
                f.x += f.vx * clampedDt
                f.y += f.vy * clampedDt
                if (f.x < 0f) f.x = canvasWidth
                if (f.x > canvasWidth) f.x = 0f
                if (f.y < 0f) f.y = canvasHeight
                if (f.y > canvasHeight) f.y = 0f
            }
        }

        // Handle delayed floating cluster cleanup
        if (pendingDisconnectDelay >= 0f) {
            pendingDisconnectDelay -= clampedDt
            if (pendingDisconnectDelay < 0f) {
                removeDisconnectedBubbles()
                updateAvailableColors()
                emitSnapshot()
            }
        }

        if (phase != GamePhase.LANDING) {
            // Update flying rescued birds
            for (i in flyingBirds.lastIndex downTo 0) {
                val fb = flyingBirds[i]
                fb.x += fb.vx * frameScale
                fb.y += fb.vy * frameScale
                fb.vy += 0.2f * density * 0.45f * frameScale
                fb.scale -= 0.015f * frameScale
                fb.flapPhase += 0.4f * frameScale
                fb.life -= 0.015f * frameScale
                if (fb.life <= 0f || fb.scale <= 0f) {
                    flyingBirds.removeAt(i)
                }
            }

            // Recoil & band snap damping
            frameRecoil *= 0.92f.pow(frameScale)
            if (frameRecoil < 0.005f) frameRecoil = 0f
            if (isFlying && bandSnap > 0f) {
                bandSnap *= 0.88f.pow(frameScale)
                if (bandSnap < 0.005f) bandSnap = 0f
            }

            // Slingshot dragging / return physics
            if (isDragging && !isFlying) {
                val dx = pointerPos.x - anchorPos.x
                val dy = pointerPos.y - anchorPos.y
                val dist = min(hypot(dx, dy), maxDragDist)
                val angle = atan2(dy, dx)
                ballPos.x = anchorPos.x + cos(angle) * dist
                ballPos.y = anchorPos.y + sin(angle) * dist

                val tension = dist / maxDragDist
                if (abs(tension - lastTension) > 0.07f) {
                    audioEngine.playPullSwoosh(tension)
                    lastTension = tension
                }
            } else if (!isFlying) {
                val lerp = (0.25f * frameScale).coerceAtMost(1f)
                ballPos.x += (anchorPos.x - ballPos.x) * lerp
                ballPos.y += (anchorPos.y - ballPos.y) * lerp
            }

            // Flying crystal projectile physics
            if (isFlying) {
                flightElapsedSec += clampedDt
                createFlightTrail(ballPos.x, ballPos.y, selectedColor.color)

                if (flightElapsedSec > 4.5f) {
                    isFlying = false
                    ballPos.x = anchorPos.x
                    ballPos.y = anchorPos.y
                    emitSnapshot()
                } else {
                    val subSteps = 5
                    val stepScale = frameScale / subSteps
                    val leftWall = max(bubbleRadius, (canvasWidth - min(canvasWidth, 600f * density)) / 2f + bubbleRadius)
                    val rightWall = canvasWidth - leftWall

                    for (s in 0 until subSteps) {
                        ballPos.x += ballVel.x * stepScale
                        ballPos.y += ballVel.y * stepScale

                        if (ballPos.x < leftWall) {
                            ballPos.x = leftWall
                            ballVel.x = abs(ballVel.x)
                        } else if (ballPos.x > rightWall) {
                            ballPos.x = rightWall
                            ballVel.x = -abs(ballVel.x)
                        }

                        val hitBubble = bubbles.firstOrNull { b ->
                            b.active && hypot(ballPos.x - b.x, ballPos.y - b.y) < bubbleRadius * 1.82f
                        }

                        if (hitBubble != null || ballPos.y <= topOffset + bubbleRadius) {
                            handleLanding(hitBubble)
                            break
                        }
                    }
                }
            }
        }

        // Update feather & spark particles
        for (i in particles.lastIndex downTo 0) {
            val p = particles[i]
            p.x += p.vx * frameScale
            p.y += p.vy * frameScale
            p.rotation = p.rotation?.plus(p.vr * frameScale)
            p.life -= 0.025f * frameScale
            if (p.life <= 0f) {
                particles.removeAt(i)
            }
        }
    }

    private fun handleLanding(hitBubble: Bubble?) {
        isFlying = false

        // Direct hit on a bomb immediately triggers its explosion!
        if (hitBubble != null && hitBubble.type == BubbleType.BOMB) {
            explodeBomb(hitBubble)
            pendingDisconnectDelay = 0.05f
            updateAvailableColors()
            ballPos.x = anchorPos.x
            ballPos.y = anchorPos.y
            emitSnapshot()
            return
        }

        // Snap to nearest unoccupied hexagonal grid slot
        var bestDist = Float.POSITIVE_INFINITY
        var bestRow = 0
        var bestCol = 0
        var bestX = ballPos.x
        var bestY = ballPos.y

        for (r in 0 until GRID_ROWS) {
            val cols = if (r % 2 != 0) GRID_COLS - 1 else GRID_COLS
            for (c in 0 until cols) {
                if (bubbles.any { it.active && it.row == r && it.col == c }) continue
                val pos = getBubblePos(r, c)
                val d = hypot(ballPos.x - pos.x, ballPos.y - pos.y)
                if (d < bestDist) {
                    bestDist = d
                    bestRow = r
                    bestCol = c
                    bestX = pos.x
                    bestY = pos.y
                }
            }
        }

        val landed = Bubble(
            id = nextId++,
            row = bestRow,
            col = bestCol,
            x = bestX,
            y = bestY,
            color = selectedColor,
            active = true,
            type = BubbleType.NORMAL,
            seed = Random.nextFloat()
        )
        bubbles.add(landed)

        // Check if adjacent to a bomb, or match-3+
        val adjacentBomb = bubbles.firstOrNull { it.active && it.type == BubbleType.BOMB && isNeighbor(landed, it) }
        if (adjacentBomb != null) {
            explodeBomb(adjacentBomb)
            pendingDisconnectDelay = 0.05f
        } else {
            checkMatches(landed)
        }

        updateAvailableColors()
        if (phase == GamePhase.PLAYING && bubbles.any { it.active && it.row >= DANGER_ROW_LIMIT }) {
            phase = GamePhase.GAMEOVER
        }
        ballPos.x = anchorPos.x
        ballPos.y = anchorPos.y
        emitSnapshot()
    }

    private fun explodeBomb(bomb: Bubble) {
        audioEngine.playExplosionSound()
        val blastRadius = bubbleRadius * 3.1f
        createFeatherExplosion(bomb.x, bomb.y, Color.White)
        createFeatherExplosion(bomb.x, bomb.y, Color(0xFFFF9800))

        for (b in bubbles) {
            if (!b.active) continue
            val d = hypot(b.x - bomb.x, b.y - bomb.y)
            if (d < blastRadius) {
                b.active = false
                if (b.type == BubbleType.NORMAL) {
                    createRescueFlightAnimation(b.x, b.y, b.color)
                    score += b.color.points
                } else {
                    createFeatherExplosion(b.x, b.y, Color(0xFF9E9E9E))
                }
            }
        }
        checkCleared()
    }

    private fun checkMatches(startBubble: Bubble): Boolean {
        if (startBubble.type == BubbleType.BOMB) {
            explodeBomb(startBubble)
            return true
        }
        if (startBubble.type == BubbleType.STONE) return false

        val stack = ArrayDeque<Bubble>()
        val visited = HashSet<Long>()
        val matches = mutableListOf<Bubble>()
        val targetColor = startBubble.color
        stack.addLast(startBubble)

        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (!visited.add(current.id)) continue
            if (current.active && current.type == BubbleType.NORMAL && current.color == targetColor) {
                matches.add(current)
                for (b in bubbles) {
                    if (b.active && b.id !in visited && isNeighbor(current, b)) {
                        stack.addLast(b)
                    }
                }
            }
        }

        if (matches.size >= 3) {
            matches.forEach { b ->
                b.active = false
                createFeatherExplosion(b.x, b.y, b.color.color)
                createRescueFlightAnimation(b.x, b.y, b.color)
                score += b.color.points
            }
            audioEngine.playPopSound()
            audioEngine.playRescueChirp()
            pendingDisconnectDelay = 0.05f
            checkCleared()
            return true
        }
        return false
    }

    private fun removeDisconnectedBubbles() {
        val connectedToCeiling = HashSet<Long>()
        val stack = ArrayDeque<Bubble>()
        for (b in bubbles) {
            if (b.active && b.row == 0) {
                stack.addLast(b)
            }
        }

        while (stack.isNotEmpty()) {
            val curr = stack.removeLast()
            if (!connectedToCeiling.add(curr.id)) continue
            for (b in bubbles) {
                if (b.active && b.id !in connectedToCeiling && isNeighbor(curr, b)) {
                    stack.addLast(b)
                }
            }
        }

        for (b in bubbles) {
            if (b.active && b.id !in connectedToCeiling) {
                b.active = false
                if (b.type == BubbleType.NORMAL) {
                    createRescueFlightAnimation(b.x, b.y, b.color)
                    score += (b.color.points * 1.5f).toInt()
                } else {
                    createFeatherExplosion(b.x, b.y, Color(0xFF9E9E9E))
                }
            }
        }
        checkCleared()
    }

    private fun checkCleared() {
        if (bubbles.none { it.active && it.type == BubbleType.NORMAL }) {
            phase = GamePhase.CLEARED
        }
    }

    private fun isNeighbor(a: Bubble, b: Bubble): Boolean {
        val dr = b.row - a.row
        val dc = b.col - a.col
        if (abs(dr) > 1) return false
        return if (dr == 0) {
            abs(dc) == 1
        } else {
            if (a.row % 2 != 0) (dc == 0 || dc == 1) else (dc == -1 || dc == 0)
        }
    }

    private fun createRescueFlightAnimation(x: Float, y: Float, color: BubbleColor) {
        val speedScale = density * 0.5f
        flyingBirds.add(
            FlyingBird(
                x = x,
                y = y,
                vx = (Random.nextFloat() - 0.5f) * 8f * speedScale,
                vy = (-5f - Random.nextFloat() * 10f) * speedScale,
                color = color,
                life = 1f,
                scale = 1f,
                flapPhase = 0f
            )
        )
    }

    private fun createFeatherExplosion(x: Float, y: Float, color: Color) {
        val speedScale = density * 0.5f
        repeat(18) {
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = (Random.nextFloat() - 0.5f) * 12f * speedScale,
                    vy = ((Random.nextFloat() - 0.5f) * 12f - 5f) * speedScale,
                    life = 1f + Random.nextFloat() * 0.5f,
                    color = color,
                    rotation = Random.nextFloat() * (PI.toFloat() * 2f),
                    vr = (Random.nextFloat() - 0.5f) * 0.2f,
                    size = (3.5f + Random.nextFloat() * 5.5f) * density * 0.55f
                )
            )
        }
    }

    private fun createFlightTrail(x: Float, y: Float, color: Color) {
        particles.add(
            Particle(
                x = x,
                y = y,
                vx = (Random.nextFloat() - 0.5f) * 2f,
                vy = (Random.nextFloat() - 0.5f) * 2f,
                life = 0.55f,
                color = color,
                rotation = null,
                vr = 0f,
                size = (2f + Random.nextFloat() * 2.5f) * density * 0.6f
            )
        )
    }

    fun currentTension(): Float {
        if (!isDragging) return 0f
        return min(hypot(ballPos.x - anchorPos.x, ballPos.y - anchorPos.y) / maxDragDist, 1f)
    }

    fun computeTrajectoryDots(): List<Pair<Vec2, Float>> {
        if (!isDragging || isFlying) return emptyList()
        val dx = anchorPos.x - ballPos.x
        val dy = anchorPos.y - ballPos.y
        val dist = hypot(dx, dy)
        if (dist <= 24f * density) return emptyList()

        val p = min(dist / maxDragDist, 1f)
        val mult = MIN_FORCE_MULT + (MAX_FORCE_MULT - MIN_FORCE_MULT) * p * p
        val tvx = dx * mult
        val tvy = dy * mult

        val leftWall = max(bubbleRadius, (canvasWidth - min(canvasWidth, 600f * density)) / 2f + bubbleRadius)
        val rightWall = canvasWidth - leftWall

        val result = ArrayList<Pair<Vec2, Float>>(12)
        var simX = ballPos.x
        var simY = ballPos.y
        var simVx = tvx
        for (i in 1..12) {
            repeat(5) {
                simX += simVx
                simY += tvy
                if (simX < leftWall) {
                    simX = leftWall + (leftWall - simX)
                    simVx = -simVx
                } else if (simX > rightWall) {
                    simX = rightWall - (simX - rightWall)
                    simVx = -simVx
                }
            }
            val alpha = (0.75f - i / 13f).coerceAtLeast(0.08f)
            result.add(Vec2(simX, simY) to alpha)
        }
        return result
    }

    private fun emitSnapshot() {
        onStateSnapshot(
            phase,
            score,
            level,
            selectedColor,
            availableColors,
            shotsUntilWave,
            phase == GamePhase.PLAYING && !isDragging && !isFlying
        )
    }
}
