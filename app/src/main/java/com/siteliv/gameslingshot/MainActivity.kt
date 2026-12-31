package com.siteliv.gameslingshot

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.siteliv.gameslingshot.game.GamePhase
import com.siteliv.gameslingshot.game.SlingshotViewModel
import com.siteliv.gameslingshot.ui.screens.GameScreen
import com.siteliv.gameslingshot.ui.screens.LandingScreen
import com.siteliv.gameslingshot.ui.theme.SlingshotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SlingshotTheme {
                val viewModel: SlingshotViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                if (uiState.phase == GamePhase.LANDING) {
                    LandingScreen(
                        uiState = uiState,
                        onStartMission = viewModel::startMission,
                        onToggleSound = viewModel::toggleSound
                    )
                } else {
                    GameScreen(
                        uiState = uiState,
                        engine = viewModel.engine,
                        onSelectColor = viewModel::selectColor,
                        onToggleSound = viewModel::toggleSound,
                        onNextLevel = viewModel::nextLevel,
                        onResetGame = viewModel::resetGame,
                        onReturnHome = viewModel::returnToLanding
                    )
                }
            }
        }
    }
}
