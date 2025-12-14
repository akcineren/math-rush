package com.mathrush.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.mathrush.app.databinding.ActivityGameEndBinding
import com.mathrush.app.viewmodel.GameViewModel

class GameEndActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGameEndBinding
    private val viewModel: GameViewModel by viewModels()
    private lateinit var leaderboardAdapter: LeaderboardAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameEndBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        observeViewModel()

        binding.playAgainButton.setOnClickListener {
            // Get username from leaderboard or use saved username
            val username = viewModel.leaderboard.value?.find { it.playerId == viewModel.playerId.value }?.username 
                ?: getSavedUsername() 
                ?: "Player"
            val intent = Intent(this, GameListActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            intent.putExtra("USERNAME", username)
            startActivity(intent)
            finish()
        }

        binding.backToMenuButton.setOnClickListener {
            val intent = Intent(this, MainMenuActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun setupRecyclerView() {
        leaderboardAdapter = LeaderboardAdapter(emptyList())
        binding.finalLeaderboardRecyclerView.apply {
            adapter = leaderboardAdapter
            layoutManager = LinearLayoutManager(this@GameEndActivity)
        }
    }

    private fun observeViewModel() {
        viewModel.leaderboard.observe(this) { players ->
            leaderboardAdapter.updatePlayers(players)
            // Announce winner
            if (players.isNotEmpty()) {
                // Check if all players have score 0
                val allZero = players.all { it.score == 0 }
                if (allZero) {
                    binding.winnerTextView.text = "No winners :/"
                } else {
                    val nonEliminatedPlayers = players.filter { !it.isEliminated }
                    val winners = when {
                        // If only one player is not eliminated: They win!
                        nonEliminatedPlayers.size == 1 -> {
                            listOf(nonEliminatedPlayers[0])
                        }
                        // If more than one player is not eliminated: The not eliminated player with highest score wins
                        nonEliminatedPlayers.size > 1 -> {
                            val maxScore = nonEliminatedPlayers.maxOfOrNull { it.score } ?: 0
                            nonEliminatedPlayers.filter { it.score == maxScore }
                        }
                        // If all players are eliminated: The player with highest score wins
                        else -> {
                            val maxScore = players.maxOfOrNull { it.score } ?: 0
                            players.filter { it.score == maxScore }
                        }
                    }
                    
                    when {
                        winners.isEmpty() -> {
                            binding.winnerTextView.text = "Game Over!"
                        }
                        winners.size == 1 -> {
                            // Single winner
                            binding.winnerTextView.text = "${winners[0].username} Wins!"
                        }
                        else -> {
                            // Multiple winners - show all their names
                            val winnerNames = winners.joinToString(" & ") { it.username }
                            binding.winnerTextView.text = "$winnerNames Winners!"
                        }
                    }
                }
            }
        }
    }

    private fun getSavedUsername(): String? {
        val sharedPreferences = getSharedPreferences("MathRushPrefs", Context.MODE_PRIVATE)
        return sharedPreferences.getString("USERNAME", null)
    }
}
