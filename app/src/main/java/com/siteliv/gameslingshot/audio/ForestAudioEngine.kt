package com.siteliv.gameslingshot.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class BirdSpecies {
    CARDINAL,
    SPARROW,
    WOODPECKER,
    WARBLER,
    ROBIN
}

/**
 * Procedural synthesizer porting the original Web Audio API sound effects
 * (slingshot pull/launch, pops, bomb explosions, bird chirps, owl hoots, and level-up fanfare)
 * to native Android AudioTrack without requiring external audio asset files.
 */
class ForestAudioEngine {

    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ambientJob: Job? = null

    @Volatile
    var soundEnabled: Boolean = true
        set(value) {
            field = value
            if (value) {
                startAmbientLoop()
            } else {
                stopAmbientLoop()
            }
        }

    @Volatile
    private var chorusIntensity: Float = 0f

    fun startAmbientLoop() {
        if (!soundEnabled || ambientJob?.isActive == true) return
        ambientJob = scope.launch {
            delay(2000L)
            while (isActive && soundEnabled) {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val isNight = hour < 6 || hour > 20
                if (isNight && Random.nextFloat() > 0.85f) {
                    playOwlHoot()
                } else {
                    playAmbientChirp(isNight)
                }
                chorusIntensity = max(0f, chorusIntensity - 0.1f)
                val baseDelay = if (isNight) 8000L else 3500L
                val jitter = Random.nextLong(if (isNight) 8000L else 4000L)
                val waitMs = ((baseDelay + jitter) / (1f + chorusIntensity * 2f)).toLong().coerceAtLeast(1500L)
                delay(waitMs)
            }
        }
    }

    fun stopAmbientLoop() {
        ambientJob?.cancel()
        ambientJob = null
    }

    fun playLaunchSound() {
        if (!soundEnabled) return
        playToneAsync(
            startFreq = 100f,
            endFreq = 800f,
            durationSec = 0.25f,
            volume = 0.22f,
            waveform = Waveform.TRIANGLE
        )
    }

    fun playPopSound() {
        if (!soundEnabled) return
        val startFreq = 300f + Random.nextFloat() * 300f
        playToneAsync(
            startFreq = startFreq,
            endFreq = 45f,
            durationSec = 0.14f,
            volume = 0.30f,
            waveform = Waveform.SINE
        )
    }

    fun playExplosionSound() {
        if (!soundEnabled) return
        playToneAsync(
            startFreq = 150f,
            endFreq = 38f,
            durationSec = 0.36f,
            volume = 0.25f,
            waveform = Waveform.SAWTOOTH
        )
    }

    fun playPullSwoosh(intensity: Float) {
        if (!soundEnabled || intensity < 0.1f) return
        scope.launch {
            val samples = (sampleRate * 0.08f).toInt()
            val pcm = ShortArray(samples)
            val vol = (intensity * 0.08f).coerceAtMost(0.12f)
            var prev = 0f
            val alpha = (0.15f + intensity * 0.35f).coerceIn(0.1f, 0.6f)
            for (i in 0 until samples) {
                val env = (1f - i.toFloat() / samples) * vol
                val white = Random.nextFloat() * 2f - 1f
                prev += alpha * (white - prev)
                pcm[i] = (prev * env * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playRescueChirp() {
        if (!soundEnabled) return
        chorusIntensity = min(1f, chorusIntensity + 0.3f)
        playBirdSound(BirdSpecies.WARBLER, 1.1f)
        scope.launch {
            delay(200L)
            playBirdSound(BirdSpecies.ROBIN, 0.8f)
        }
    }

    fun playLevelUp() {
        if (!soundEnabled) return
        chorusIntensity = 1f
        val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.50f)
        scope.launch {
            notes.forEach { freq ->
                playToneBlocking(freq, freq, 0.22f, 0.08f, Waveform.SQUARE)
                delay(40L)
            }
        }
    }

    private fun playAmbientChirp(isNight: Boolean) {
        val list = if (isNight) {
            listOf(BirdSpecies.WOODPECKER, BirdSpecies.ROBIN)
        } else {
            listOf(BirdSpecies.CARDINAL, BirdSpecies.SPARROW, BirdSpecies.WARBLER, BirdSpecies.ROBIN)
        }
        val picked = list[Random.nextInt(list.size)]
        val vol = 0.45f + chorusIntensity * 0.45f
        playBirdSound(picked, vol)
    }

    fun playBirdSound(species: BirdSpecies, volumeScale: Float = 1f) {
        if (!soundEnabled) return
        scope.launch {
            when (species) {
                BirdSpecies.CARDINAL -> {
                    playToneBlocking(1200f, 1600f, 0.18f, 0.06f * volumeScale, Waveform.SINE)
                    delay(80L)
                    playToneBlocking(1400f, 1000f, 0.18f, 0.06f * volumeScale, Waveform.SINE)
                }
                BirdSpecies.SPARROW -> {
                    playToneBlocking(2800f, 2800f, 0.07f, 0.04f * volumeScale, Waveform.SINE)
                    delay(45L)
                    playToneBlocking(2800f, 2800f, 0.07f, 0.04f * volumeScale, Waveform.SINE)
                }
                BirdSpecies.WOODPECKER -> {
                    repeat(5) {
                        playToneBlocking(400f, 380f, 0.028f, 0.08f * volumeScale, Waveform.SINE)
                        delay(28L)
                    }
                }
                BirdSpecies.WARBLER -> {
                    for (i in 0 until 4) {
                        playToneBlocking(1800f + i * 200f, 1900f + i * 200f, 0.055f, 0.06f * volumeScale, Waveform.SINE)
                        delay(20L)
                    }
                }
                BirdSpecies.ROBIN -> {
                    playToneBlocking(1100f, 1300f, 0.13f, 0.06f * volumeScale, Waveform.SINE)
                    delay(40L)
                    playToneBlocking(1300f, 1400f, 0.09f, 0.06f * volumeScale, Waveform.SINE)
                    delay(40L)
                    playToneBlocking(1200f, 900f, 0.16f, 0.06f * volumeScale, Waveform.SINE)
                }
            }
        }
    }

    private fun playOwlHoot() {
        if (!soundEnabled) return
        scope.launch {
            playToneBlocking(220f, 200f, 0.34f, 0.05f, Waveform.SINE)
            delay(160L)
            playToneBlocking(225f, 195f, 0.36f, 0.05f, Waveform.SINE)
        }
    }

    private enum class Waveform { SINE, TRIANGLE, SAWTOOTH, SQUARE }

    private fun playToneAsync(
        startFreq: Float,
        endFreq: Float,
        durationSec: Float,
        volume: Float,
        waveform: Waveform
    ) {
        scope.launch {
            playToneBlocking(startFreq, endFreq, durationSec, volume, waveform)
        }
    }

    private fun playToneBlocking(
        startFreq: Float,
        endFreq: Float,
        durationSec: Float,
        volume: Float,
        waveform: Waveform
    ) {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val pcm = ShortArray(count)
        var phase = 0.0
        val safeEnd = endFreq.coerceAtLeast(20f)
        val safeStart = startFreq.coerceAtLeast(20f)
        val ratio = safeEnd / safeStart

        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = safeStart * exp(t * kotlin.math.ln(ratio.toDouble())).toFloat()
            phase += 2.0 * PI * freq / sampleRate
            val raw = when (waveform) {
                Waveform.SINE -> sin(phase)
                Waveform.TRIANGLE -> (2.0 / PI) * asin(sin(phase))
                Waveform.SAWTOOTH -> 2.0 * ((phase / (2.0 * PI)) % 1.0) - 1.0
                Waveform.SQUARE -> if (sin(phase) >= 0.0) 1.0 else -1.0
            }
            val attack = min(1f, t / 0.12f)
            val decay = (1f - t).coerceAtLeast(0f)
            val env = attack * decay * decay * volume
            pcm[i] = (raw * env * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        writePcm(pcm)
    }

    private fun writePcm(pcm: ShortArray) {
        if (!soundEnabled) return
        val byteSize = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteSize)

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(pcm, 0, pcm.size)
            track.play()
            val durationMs = (pcm.size * 1000L / sampleRate) + 30L
            Thread.sleep(durationMs)
        } catch (_: Throwable) {
            // Audio device unavailable or interrupted
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        stopAmbientLoop()
        scope.cancel()
    }
}
