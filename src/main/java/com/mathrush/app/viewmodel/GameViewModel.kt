package com.mathrush.app.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.mathrush.app.model.GameState
import com.mathrush.app.model.Player
import com.mathrush.app.model.Question
import com.mathrush.app.network.ConnectionState
import com.mathrush.app.repository.GameRepository
import kotlinx.coroutines.launch

class GameViewModel : ViewModel() {

    private val repository = GameRepository

    // --- LiveData for UI Observation ---
    val connectionState: LiveData<ConnectionState> = repository.connectionState.asLiveData()
    val gameState: LiveData<GameState?> = repository.gameState.asLiveData()
    val currentQuestion: LiveData<Question?> = repository.currentQuestion.asLiveData()
    val leaderboard: LiveData<List<Player>> = repository.leaderboard.asLiveData()
    val sessionId: LiveData<String?> = repository.sessionId.asLiveData()
    val playerId: LiveData<String?> = repository.playerId.asLiveData()
    val error: LiveData<String?> = repository.error.asLiveData()
    val playerJoined: LiveData<Player?> = repository.playerJoined.asLiveData()
    val playerLeft: LiveData<Player?> = repository.playerLeft.asLiveData()
    val gamesList: LiveData<List<com.mathrush.app.model.GameInfo>> = repository.gamesList.asLiveData()

    // --- UI Actions ---

    fun connect() {
        viewModelScope.launch {
            repository.connect()
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            repository.disconnect()
        }
    }

    fun createGame(username: String) {
        repository.createGame(username)
    }

    fun joinGame(sessionId: String, username: String) {
        repository.joinGame(sessionId, username)
    }

    fun startGame() {
        repository.startGame()
    }

    fun submitAnswer(answer: Int) {
        repository.submitAnswer(answer)
    }

    fun clearError() {
        repository.clearError()
    }

    fun requestGamesList() {
        repository.requestGamesList()
    }

    fun leaveGame() {
        repository.leaveGame()
    }

    override fun onCleared() {
        super.onCleared()
        // Don't disconnect here - GameRepository is a singleton and should persist
        // across activities. Only disconnect explicitly when needed (e.g., app exit)
    }
}
