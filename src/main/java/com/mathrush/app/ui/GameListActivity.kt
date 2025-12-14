package com.mathrush.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.mathrush.app.R
import com.mathrush.app.databinding.ActivityGameListBinding
import com.mathrush.app.model.GameInfo
import com.mathrush.app.network.ConnectionState
import com.mathrush.app.viewmodel.GameViewModel

class GameListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGameListBinding
    private val viewModel: GameViewModel by viewModels()
    private lateinit var gameListAdapter: GameListAdapter
    private var username: String = ""
    private var refreshRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        username = intent.getStringExtra("USERNAME") ?: "Player"
        binding.usernameTextView.text = "Username: $username"

        setupRecyclerView()
        setupClickListeners()
        observeViewModel()

        // Connect if not already connected, then request games list
        val currentState = viewModel.connectionState.value
        if (currentState != com.mathrush.app.network.ConnectionState.Connected && 
            currentState != com.mathrush.app.network.ConnectionState.Connecting) {
            viewModel.connect()
        } else {
            // Already connected, just request games list
            viewModel.requestGamesList()
        }
    }

    private fun setupRecyclerView() {
        gameListAdapter = GameListAdapter(emptyList()) { game ->
            val currentSessionId = viewModel.sessionId.value
            // If clicking on current game, navigate to lobby
            if (currentSessionId == game.sessionId) {
                val intent = Intent(this, GameLobbyActivity::class.java)
                intent.putExtra("USERNAME", username)
                intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
                finish()
                return@GameListAdapter
            }
            // Check if already in a different game session
            if (currentSessionId != null) {
                Toast.makeText(this, "You are already in a game session. Please leave your current session first.", Toast.LENGTH_SHORT).show()
                return@GameListAdapter
            }
            // Join the selected game
            viewModel.joinGame(game.sessionId, username)
        }
        binding.gamesRecyclerView.apply {
            adapter = gameListAdapter
            layoutManager = LinearLayoutManager(this@GameListActivity)
        }
    }

    private fun setupClickListeners() {
        binding.createGameButton.setOnClickListener {
            // Check if already in a game session
            if (viewModel.sessionId.value != null) {
                Toast.makeText(this, "You are already in a game session", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            viewModel.createGame(username)
        }
        binding.refreshButton.setOnClickListener {
            viewModel.requestGamesList()
        }
        binding.leaveSessionButton.setOnClickListener {
            viewModel.leaveGame()
            Toast.makeText(this, "Left game session", Toast.LENGTH_SHORT).show()
            // Refresh games list after leaving
            viewModel.requestGamesList()
        }
    }

    private fun observeViewModel() {
        viewModel.connectionState.observe(this) { state ->
            when (state) {
                ConnectionState.Connected -> {
                    binding.connectionStatusTextView.text = "Connected"
                    binding.connectionStatusTextView.setTextColor(
                        ContextCompat.getColor(this, R.color.success_color)
                    )
                    // Request games list when connected
                    viewModel.requestGamesList()
                    // Start periodic refresh
                    startPeriodicRefresh()
                }
                ConnectionState.Connecting -> {
                    binding.connectionStatusTextView.text = "Connecting..."
                    binding.connectionStatusTextView.setTextColor(
                        ContextCompat.getColor(this, android.R.color.darker_gray)
                    )
                    stopPeriodicRefresh()
                }
                ConnectionState.Connecting -> {
                    binding.connectionStatusTextView.text = "Connecting..."
                    binding.connectionStatusTextView.setTextColor(
                        ContextCompat.getColor(this, android.R.color.darker_gray)
                    )
                    stopPeriodicRefresh()
                }
                ConnectionState.Disconnected -> {
                    binding.connectionStatusTextView.text = "Disconnected"
                    binding.connectionStatusTextView.setTextColor(
                        ContextCompat.getColor(this, R.color.error_color)
                    )
                    stopPeriodicRefresh()
                }
                ConnectionState.Error -> {
                    binding.connectionStatusTextView.text = "Connection Error"
                    binding.connectionStatusTextView.setTextColor(
                        ContextCompat.getColor(this, R.color.error_color)
                    )
                    stopPeriodicRefresh()
                }
            }
        }

        viewModel.gamesList.observe(this) { games ->
            // Always show the "Active Games" section title
            binding.activeGamesSectionTitle.visibility = View.VISIBLE
            
            if (games.isEmpty()) {
                binding.emptyGamesTextView.visibility = View.VISIBLE
                binding.gamesRecyclerView.visibility = View.GONE
            } else {
                binding.emptyGamesTextView.visibility = View.GONE
                binding.gamesRecyclerView.visibility = View.VISIBLE
                gameListAdapter.updateGames(games)
            }
        }

        // Show/hide leave session button - don't auto-navigate, let user click on their game
        viewModel.sessionId.observe(this) { sessionId ->
            if (sessionId != null) {
                // Show leave session button when in a game
                binding.leaveSessionButton.visibility = View.VISIBLE
                binding.createGameButton.isEnabled = false
                // Refresh games list to show the newly created/joined game
                viewModel.requestGamesList()
            } else {
                // Hide leave session button when not in a game
                binding.leaveSessionButton.visibility = View.GONE
                binding.createGameButton.isEnabled = true
            }
        }

        viewModel.error.observe(this) { error ->
            error?.let {
                Toast.makeText(this, it, Toast.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }
    }

    private fun startPeriodicRefresh() {
        stopPeriodicRefresh()
        refreshRunnable = Runnable {
            if (viewModel.connectionState.value == ConnectionState.Connected) {
                viewModel.requestGamesList()
                binding.root.postDelayed(refreshRunnable!!, 5000)
            }
        }
        binding.root.postDelayed(refreshRunnable!!, 5000)
    }

    private fun stopPeriodicRefresh() {
        refreshRunnable?.let {
            binding.root.removeCallbacks(it)
            refreshRunnable = null
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh games list when returning to this activity
        if (viewModel.connectionState.value == com.mathrush.app.network.ConnectionState.Connected) {
            viewModel.requestGamesList()
            startPeriodicRefresh()
        }
    }

    override fun onPause() {
        super.onPause()
        stopPeriodicRefresh()
        // Don't disconnect - keep connection for lobby
    }

    override fun onDestroy() {
        super.onDestroy()
        stopPeriodicRefresh()
        // Don't disconnect here - keep connection for lobby
        // The connection will be reused by GameLobbyActivity
    }
}

