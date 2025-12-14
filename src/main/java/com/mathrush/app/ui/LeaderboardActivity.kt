package com.mathrush.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.mathrush.app.databinding.ActivityLeaderboardBinding
import com.mathrush.app.viewmodel.GameViewModel

class LeaderboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLeaderboardBinding
    private val viewModel: GameViewModel by viewModels()
    private lateinit var leaderboardAdapter: LeaderboardAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLeaderboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        observeViewModel()

        binding.continueButton.setOnClickListener {
            // The GameActivity will handle the next question or game end
            finish()
        }
    }

    private fun setupRecyclerView() {
        leaderboardAdapter = LeaderboardAdapter(emptyList())
        binding.leaderboardRecyclerView.apply {
            adapter = leaderboardAdapter
            layoutManager = LinearLayoutManager(this@LeaderboardActivity)
        }
    }

    private fun observeViewModel() {
        viewModel.leaderboard.observe(this) { players ->
            leaderboardAdapter.updatePlayers(players)
        }

        viewModel.gameState.observe(this) { gameState ->
            if (gameState?.state == "GAME_ENDED") {
                val intent = Intent(this, GameEndActivity::class.java)
                startActivity(intent)
                finishAffinity() // Finish all activities in the task
            }
        }
    }
}
