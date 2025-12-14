package com.mathrush.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.mathrush.app.R
import com.mathrush.app.databinding.ActivityGameLobbyBinding
import com.mathrush.app.network.ConnectionState
import com.mathrush.app.viewmodel.GameViewModel

class GameLobbyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGameLobbyBinding
    private val viewModel: GameViewModel by viewModels()
    private var username: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameLobbyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        username = intent.getStringExtra("USERNAME") ?: "Player"
        binding.usernameTextView.text = "Username: $username"

        setupClickListeners()
        observeViewModel()

        // Ensure connection is active - it should persist from GameListActivity
        // but check and reconnect if needed (connection might have been lost)
        val currentState = viewModel.connectionState.value
        if (currentState != com.mathrush.app.network.ConnectionState.Connected && 
            currentState != com.mathrush.app.network.ConnectionState.Connecting) {
            // Connection was lost, reconnect
            viewModel.connect()
        }
    }

    private fun setupClickListeners() {
        binding.createGameButton.setOnClickListener { viewModel.createGame(username) }
        binding.joinGameButton.setOnClickListener { 
            val sessionId = binding.joinSessionIdEditText.text.toString().trim()
            if (sessionId.isNotEmpty()) {
                viewModel.joinGame(sessionId, username)
            } else {
                Toast.makeText(this, "Please enter a Session ID", Toast.LENGTH_SHORT).show()
            }
        }
        binding.startGameButton.setOnClickListener { viewModel.startGame() }
        binding.sessionIdTextView.setOnClickListener { copySessionIdToClipboard() }
    }

    private fun observeViewModel() {
        viewModel.connectionState.observe(this) { state ->
            when (state) {
                ConnectionState.Connected -> {
                    binding.connectionStatusTextView.text = "Connected"
                    binding.connectionStatusTextView.setTextColor(ContextCompat.getColor(this, R.color.success_color))
                }
                ConnectionState.Connecting -> {
                    binding.connectionStatusTextView.text = "Connecting..."
                    binding.connectionStatusTextView.setTextColor(ContextCompat.getColor(this, android.R.color.darker_gray))
                }
                ConnectionState.Disconnected -> {
                    binding.connectionStatusTextView.text = "Disconnected"
                    binding.connectionStatusTextView.setTextColor(ContextCompat.getColor(this, R.color.error_color))
                }
                ConnectionState.Error -> {
                    binding.connectionStatusTextView.text = "Connection Error"
                    binding.connectionStatusTextView.setTextColor(ContextCompat.getColor(this, R.color.error_color))
                }
            }
        }

        viewModel.sessionId.observe(this) { sessionId ->
            if (sessionId != null) {
                binding.sessionIdTextView.text = "Session ID: $sessionId"
                // Hide Create/Join buttons when in a session
                binding.createGameButton.visibility = View.GONE
                binding.joinSessionIdEditText.visibility = View.GONE
                binding.joinGameButton.visibility = View.GONE
            } else {
                binding.sessionIdTextView.text = "Session ID: (None)"
                // Show Create/Join buttons when not in a session
                binding.createGameButton.visibility = View.VISIBLE
                binding.joinSessionIdEditText.visibility = View.VISIBLE
                binding.joinGameButton.visibility = View.VISIBLE
                binding.startGameButton.visibility = View.GONE
                binding.waitingForCreatorTextView.visibility = View.GONE
            }
        }

        viewModel.gameState.observe(this) { gameState ->
            val sessionId = viewModel.sessionId.value
            val playerId = viewModel.playerId.value
            
            if (gameState != null && sessionId != null) {
                binding.playerCountTextView.text = "Players: ${gameState.activePlayers}"
                
                val isWaiting = gameState.state == "WAITING" || gameState.state == "WAITING_FOR_PLAYERS"
                val isCreator = playerId != null && gameState.creatorId != null && playerId == gameState.creatorId
                
                if (isWaiting) {
                    if (isCreator) {
                        // Creator sees the Start Game button
                        binding.startGameButton.visibility = View.VISIBLE
                        binding.waitingForCreatorTextView.visibility = View.GONE
                        // Enable button only if we have 2+ players
                        binding.startGameButton.isEnabled = gameState.activePlayers >= 2
                        if (gameState.activePlayers < 2) {
                            binding.startGameButton.text = "Start Game (Need 2+ players)"
                        } else {
                            binding.startGameButton.text = "Start Game"
                        }
                    } else {
                        // Non-creator sees waiting message
                        binding.startGameButton.visibility = View.GONE
                        binding.waitingForCreatorTextView.visibility = View.VISIBLE
                    }
                } else {
                    // Game is not in waiting state
                    binding.startGameButton.visibility = View.GONE
                    binding.waitingForCreatorTextView.visibility = View.GONE
                }

                if (gameState.state == "IN_PROGRESS" || gameState.state == "ROUND_START") {
                    val intent = Intent(this, GameActivity::class.java)
                    startActivity(intent)
                }
            } else {
                binding.playerCountTextView.text = "Players: 0"
                if (sessionId == null) {
                    binding.startGameButton.visibility = View.GONE
                    binding.waitingForCreatorTextView.visibility = View.GONE
                }
            }
        }

        viewModel.error.observe(this) { error ->
            error?.let {
                Toast.makeText(this, it, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }
    }

    private fun copySessionIdToClipboard() {
        val sessionId = viewModel.sessionId.value
        if (sessionId != null) {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Session ID", sessionId)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Session ID copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.disconnect()
    }
}
