package com.siteliv.gameslingshot.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.siteliv.gameslingshot.audio.ForestAudioEngine
import com.siteliv.gameslingshot.data.ScorePreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SlingshotViewModel(application: Application) : AndroidViewModel(application) {

    private val scorePrefs = ScorePreferences(application.applicationContext)
    val audioEngine = ForestAudioEngine()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    val engine: SlingshotEngine = SlingshotEngine(
        audioEngine = audioEngine,
        onStateSnapshot = { phase, score, level, selectedColor, availableColors, shotsUntilWave, showHint ->
            val currentHigh = _uiState.value.highScore
            val newHigh = maxOf(currentHigh, score)
            if (score > currentHigh) {
                viewModelScope.launch { scorePrefs.saveHighScore(score) }
            }
            _uiState.update { state ->
                state.copy(
                    phase = phase,
                    score = score,
                    highScore = newHigh,
                    level = level,
                    selectedColor = selectedColor,
                    availableColors = availableColors,
                    shotsUntilWave = shotsUntilWave,
                    showLaunchHint = showHint
                )
            }
        }
    )

    init {
        viewModelScope.launch {
            scorePrefs.highScoreFlow.collect { savedHigh ->
                _uiState.update { state ->
                    state.copy(highScore = maxOf(state.highScore, savedHigh))
                }
            }
        }
        viewModelScope.launch {
            scorePrefs.soundEnabledFlow.collect { enabled ->
                audioEngine.soundEnabled = enabled
                _uiState.update { it.copy(soundEnabled = enabled) }
            }
        }
    }

    fun startMission() {
        if (_uiState.value.soundEnabled) {
            audioEngine.startAmbientLoop()
        }
        engine.startMission()
    }

    fun returnToLanding() {
        engine.returnToLanding()
    }

    fun nextLevel() {
        engine.nextLevel()
    }

    fun resetGame() {
        engine.resetGame()
    }

    fun selectColor(color: BubbleColor) {
        engine.selectColor(color)
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        audioEngine.soundEnabled = next
        _uiState.update { it.copy(soundEnabled = next) }
        viewModelScope.launch {
            scorePrefs.saveSoundEnabled(next)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
