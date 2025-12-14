package com.mathrush.app.repository

import android.util.Log
import com.google.gson.Gson
import com.mathrush.app.Config
import com.mathrush.app.model.GameState
import com.mathrush.app.model.GameInfo
import com.mathrush.app.model.Player
import com.mathrush.app.model.Question
import com.mathrush.app.network.ConnectionState
import com.mathrush.app.network.GameMessage
import com.mathrush.app.network.MessageType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

object GameRepository {

    private const val TAG = "GameRepository"
    private const val RECONNECT_DELAY_MS = 5000L

    private var webSocket: WebSocket? = null
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val gson = Gson()
    private val repositoryScope = CoroutineScope(Dispatchers.IO)

    // Connection State
    private val _connectionState = MutableStateFlow(ConnectionState.Disconnected)
    val connectionState = _connectionState.asStateFlow()

    // Game State
    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState = _gameState.asStateFlow()

    private val _currentQuestion = MutableStateFlow<Question?>(null)
    val currentQuestion = _currentQuestion.asStateFlow()

    private val _leaderboard = MutableStateFlow<List<Player>>(emptyList())
    val leaderboard = _leaderboard.asStateFlow()

    // Session Info
    private val _sessionId = MutableStateFlow<String?>(null)
    val sessionId = _sessionId.asStateFlow()

    private val _playerId = MutableStateFlow<String?>(null)
    val playerId = _playerId.asStateFlow()

    // Events & Errors
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _playerJoined = MutableStateFlow<Player?>(null)
    val playerJoined = _playerJoined.asStateFlow()

    private val _playerLeft = MutableStateFlow<Player?>(null)
    val playerLeft = _playerLeft.asStateFlow()

    // Round result (answer submitted confirmation)
    private val _roundResult = MutableStateFlow<Int?>(null)
    val roundResult = _roundResult.asStateFlow()

    // Games List
    private val _gamesList = MutableStateFlow<List<GameInfo>>(emptyList())
    val gamesList = _gamesList.asStateFlow()

    private val webSocketListener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.i(TAG, "WebSocket connection opened.")
            _connectionState.value = ConnectionState.Connected
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            Log.d(TAG, "Received message: $text")
            handleMessage(text)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            Log.i(TAG, "WebSocket closing: $code - $reason")
            webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.i(TAG, "WebSocket connection closed: $code - $reason")
            _connectionState.value = ConnectionState.Disconnected
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e(TAG, "WebSocket failure: ${t.message}", t)
            _connectionState.value = ConnectionState.Error
            _error.value = t.message ?: "An unknown error occurred"
            // Attempt to reconnect
            reconnect()
        }
    }

    fun connect() {
        if (_connectionState.value == ConnectionState.Connected || _connectionState.value == ConnectionState.Connecting) {
            return
        }
        val url = Config.getWebSocketUrl()
        Log.i(TAG, "Connecting to WebSocket at: $url")
        _connectionState.value = ConnectionState.Connecting
        _error.value = null // Clear previous errors
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, webSocketListener)
    }

    fun disconnect() {
        Log.i(TAG, "Disconnecting from WebSocket.")
        webSocket?.close(1000, "User disconnected")
        webSocket = null
        _connectionState.value = ConnectionState.Disconnected
        // Clear session info when disconnecting
        _sessionId.value = null
        _playerId.value = null
        _gameState.value = null
        _currentQuestion.value = null
        _leaderboard.value = emptyList()
    }
    
    fun leaveGame() {
        // Send LEAVE_GAME message to backend
        val currentSessionId = _sessionId.value
        if (currentSessionId != null) {
            val message = GameMessage(type = MessageType.LEAVE_GAME, sessionId = currentSessionId)
            sendMessage(message)
            Log.d(TAG, "Sent LEAVE_GAME message for session: $currentSessionId")
        } else {
            // No session to leave, just clear local state
            _sessionId.value = null
            _playerId.value = null
            _gameState.value = null
            _currentQuestion.value = null
            _leaderboard.value = emptyList()
            Log.d(TAG, "No active session to leave")
        }
    }

    private fun reconnect() {
        if (_connectionState.value == ConnectionState.Connecting) return
        Log.i(TAG, "Attempting to reconnect in ${RECONNECT_DELAY_MS}ms...")
        repositoryScope.launch {
            delay(RECONNECT_DELAY_MS)
            connect()
        }
    }

    private fun handleMessage(json: String) {
        try {
            val message = gson.fromJson(json, GameMessage::class.java)
            when (message.type) {
                MessageType.GAME_STATE -> {
                    if (message.sessionId == null) {
                        val wasGameEnded = _gameState.value?.state == "GAME_ENDED" || _gameState.value?.state == "FINISHED"
                        
                        // Backend confirmed we left the game, clear local state
                        _sessionId.value = null
                        _playerId.value = null
                        _gameState.value = null
                        _currentQuestion.value = null
                        
                        // Preserve leaderboard if game just ended (so it can be displayed)
                        // Only clear it if we're leaving a game that hasn't ended
                        if (!wasGameEnded) {
                            _leaderboard.value = emptyList()
                        }
                        Log.d(TAG, "Confirmed left game session. Preserving leaderboard: $wasGameEnded")
                    } else {
                        // Normal game state update
                        _sessionId.value = message.sessionId
                        _playerId.value = message.playerId
                        _gameState.value = message.gameState
                    }
                }
                MessageType.QUESTION -> {
                    _currentQuestion.value = message.question
                    _gameState.value = message.gameState
                }
                MessageType.ROUND_RESULT -> {
                    Log.d(TAG, "Round result received for answer: ${message.answer}")
                    _roundResult.value = message.answer
                }
                MessageType.LEADERBOARD -> {
                    _leaderboard.value = message.leaderboard ?: emptyList()
                    _gameState.value = message.gameState
                }
                MessageType.GAME_ENDED -> {
                    _leaderboard.value = message.leaderboard ?: emptyList()
                    // Update game state to GAME_ENDED, using provided state or creating one
                    _gameState.value = message.gameState?.copy(state = "GAME_ENDED") 
                        ?: _gameState.value?.copy(state = "GAME_ENDED")
                    _currentQuestion.value = null // Game is over
                    Log.d(TAG, "Game ended. Leaderboard size: ${message.leaderboard?.size ?: 0}")
                }
                MessageType.PLAYER_JOINED -> {
                    message.leaderboard?.let { _leaderboard.value = it }
                    message.gameState?.let { _gameState.value = it }
                }
                MessageType.PLAYER_LEFT -> {
                    message.leaderboard?.let { _leaderboard.value = it }
                    message.gameState?.let { _gameState.value = it }
                }
                MessageType.ERROR -> {
                    _error.value = message.error ?: "Unknown server error"
                }
                MessageType.GAMES_LIST -> {
                    _gamesList.value = message.gamesList ?: emptyList()
                    Log.d(TAG, "Received games list: ${message.gamesList?.size ?: 0} games")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing message: $json", e)
            _error.value = "Failed to parse server message."
        }
    }

    private fun sendMessage(message: GameMessage) {
        if (_connectionState.value != ConnectionState.Connected) {
            Log.w(TAG, "Cannot send message, WebSocket is not connected. Current state: ${_connectionState.value}")
            // Try to reconnect if disconnected
            if (_connectionState.value == ConnectionState.Disconnected || _connectionState.value == ConnectionState.Error) {
                Log.i(TAG, "Attempting to reconnect before sending message...")
                connect()
                repositoryScope.launch {
                    kotlinx.coroutines.delay(500)
                    if (_connectionState.value == ConnectionState.Connected) {
                        val jsonMessage = gson.toJson(message)
                        Log.d(TAG, "Sending message after reconnect: $jsonMessage")
                        webSocket?.send(jsonMessage)
                    } else {
                        _error.value = "Failed to connect to server. Please try again."
                    }
                }
            } else {
                _error.value = "Not connected to the server."
            }
            return
        }
        val jsonMessage = gson.toJson(message)
        Log.d(TAG, "Sending message: $jsonMessage")
        webSocket?.send(jsonMessage)
    }

    fun createGame(username: String) {
        Log.d(TAG, "createGame called for username: $username, connection state: ${_connectionState.value}")
        if (_connectionState.value != ConnectionState.Connected) {
            Log.w(TAG, "Not connected when creating game, attempting to connect...")
            connect()
            repositoryScope.launch {
                delay(1000)
                if (_connectionState.value == ConnectionState.Connected) {
                    val message = GameMessage(type = MessageType.CREATE_GAME, username = username)
                    sendMessage(message)
                } else {
                    _error.value = "Failed to connect. Please try again."
                }
            }
        } else {
            val message = GameMessage(type = MessageType.CREATE_GAME, username = username)
            sendMessage(message)
        }
    }

    fun joinGame(sessionId: String, username: String) {
        val message = GameMessage(type = MessageType.JOIN_GAME, sessionId = sessionId, username = username)
        sendMessage(message)
    }

    fun startGame() {
        _sessionId.value?.let {
            val message = GameMessage(type = MessageType.START_GAME, sessionId = it)
            sendMessage(message)
        } ?: run {
            _error.value = "Cannot start game: Session ID is missing."
        }
    }

    fun submitAnswer(answer: Int) {
        _sessionId.value?.let {
            val message = GameMessage(type = MessageType.ANSWER, sessionId = it, answer = answer)
            sendMessage(message)
        }
    }
    
    fun clearError(){
        _error.value = null
    }

    fun requestGamesList() {
        val message = GameMessage(type = MessageType.GET_GAMES_LIST)
        sendMessage(message)
    }
}