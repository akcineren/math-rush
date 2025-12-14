package com.mathrush.app.ui

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.mathrush.app.databinding.ActivityGameBinding
import com.mathrush.app.viewmodel.GameViewModel

class GameActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGameBinding
    private val viewModel: GameViewModel by viewModels()
    private var timer: CountDownTimer? = null
    private var hasNavigatedToEnd = false // Prevent multiple navigations

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupClickListeners()
        observeViewModel()
    }

    private fun setupClickListeners() {
        // Answer buttons will be set up dynamically when question is received
        binding.answerButton1.setOnClickListener { submitAnswerFromButton(binding.answerButton1) }
        binding.answerButton2.setOnClickListener { submitAnswerFromButton(binding.answerButton2) }
        binding.answerButton3.setOnClickListener { submitAnswerFromButton(binding.answerButton3) }
        binding.answerButton4.setOnClickListener { submitAnswerFromButton(binding.answerButton4) }
        binding.answerButton5.setOnClickListener { submitAnswerFromButton(binding.answerButton5) }
        binding.answerButton6.setOnClickListener { submitAnswerFromButton(binding.answerButton6) }
    }
    
    private fun submitAnswerFromButton(button: android.widget.Button) {
        val answerText = button.text.toString()
        if (answerText.isNotEmpty()) {
            try {
                val answer = answerText.toInt()
                viewModel.submitAnswer(answer)
                // Disable all buttons after submission
                disableAllAnswerButtons()
            } catch (e: NumberFormatException) {
                // Should not happen, but handle gracefully
            }
        }
    }
    
    private fun disableAllAnswerButtons() {
        binding.answerButton1.isEnabled = false
        binding.answerButton2.isEnabled = false
        binding.answerButton3.isEnabled = false
        binding.answerButton4.isEnabled = false
        binding.answerButton5.isEnabled = false
        binding.answerButton6.isEnabled = false
    }
    
    private fun enableAllAnswerButtons() {
        binding.answerButton1.isEnabled = true
        binding.answerButton2.isEnabled = true
        binding.answerButton3.isEnabled = true
        binding.answerButton4.isEnabled = true
        binding.answerButton5.isEnabled = true
        binding.answerButton6.isEnabled = true
    }

    private fun observeViewModel() {
        viewModel.currentQuestion.observe(this) { question ->
            // Don't show questions if player is eliminated
            val gameState = viewModel.gameState.value
            if (gameState?.state == "ELIMINATED") {
                return@observe
            }
            
            if (question != null) {
                binding.questionTextView.text = "${question.questionText} = ?"
                binding.questionTextView.setTextColor(getColor(android.R.color.holo_blue_light))
                
                // Set up answer buttons with options
                val answerOptions = question.answerOptions ?: emptyList()
                val buttons = listOf(
                    binding.answerButton1,
                    binding.answerButton2,
                    binding.answerButton3,
                    binding.answerButton4,
                    binding.answerButton5,
                    binding.answerButton6
                )
                
                // Enable all buttons and set text
                enableAllAnswerButtons()
                for (i in buttons.indices) {
                    if (i < answerOptions.size) {
                        buttons[i].text = answerOptions[i].toString()
                        buttons[i].visibility = android.view.View.VISIBLE
                    } else {
                        buttons[i].visibility = android.view.View.GONE
                    }
                }
                
                startRoundTimer()
            } else {
                // Hide answer buttons when no question
                binding.answerButton1.visibility = android.view.View.GONE
                binding.answerButton2.visibility = android.view.View.GONE
                binding.answerButton3.visibility = android.view.View.GONE
                binding.answerButton4.visibility = android.view.View.GONE
                binding.answerButton5.visibility = android.view.View.GONE
                binding.answerButton6.visibility = android.view.View.GONE
            }
        }

        viewModel.gameState.observe(this) { state ->
            if (state != null) {
                binding.roundTextView.text = "Round: ${state.round}"
                
                // Handle eliminated state - show waiting screen
                if (state.state == "ELIMINATED") {
                    showEliminatedScreen()
                }
                
                // Navigate to game end screen when game ends
                if ((state.state == "GAME_ENDED" || state.state == "FINISHED") && !hasNavigatedToEnd) {
                    hasNavigatedToEnd = true
                    navigateToGameEnd()
                }
            }
        }

        viewModel.leaderboard.observe(this) { leaderboard ->
            val gameState = viewModel.gameState.value
            val isGameEnded = gameState?.state == "GAME_ENDED" || gameState?.state == "FINISHED"
            val isEliminated = gameState?.state == "ELIMINATED"
            
            // If game ended and we have leaderboard, navigate to end screen
            if (isGameEnded && leaderboard.isNotEmpty() && !hasNavigatedToEnd) {
                hasNavigatedToEnd = true
                navigateToGameEnd()
            } 
            // Show leaderboard between rounds (not when game is ended or eliminated)
            // Eliminated players stay on waiting screen and will see final leaderboard when game ends
            else if (leaderboard.isNotEmpty() 
                && viewModel.currentQuestion.value == null 
                && !isGameEnded
                && !isEliminated) {
                // Navigate to leaderboard between rounds
                val intent = Intent(this, LeaderboardActivity::class.java)
                startActivity(intent)
            }
        }

        viewModel.error.observe(this) { error ->
            error?.let {
                Toast.makeText(this, it, Toast.LENGTH_SHORT).show()
                viewModel.clearError()
            }
        }
        
        viewModel.playerId.observe(this){playerId ->
            if(playerId != null){
                val player = viewModel.leaderboard.value?.find { it.playerId == playerId }
                if(player != null){
                    binding.scoreTextView.text = "Score: ${player.score}"
                }
            }
        }
    }

    private fun showEliminatedScreen() {
        // Hide question and answer buttons
        binding.questionTextView.text = "You've been eliminated!\n\nWaiting for game to end..."
        binding.questionTextView.setTextColor(getColor(android.R.color.holo_red_light))
        binding.timerTextView.text = ""
        
        // Hide all answer buttons
        binding.answerButton1.visibility = android.view.View.GONE
        binding.answerButton2.visibility = android.view.View.GONE
        binding.answerButton3.visibility = android.view.View.GONE
        binding.answerButton4.visibility = android.view.View.GONE
        binding.answerButton5.visibility = android.view.View.GONE
        binding.answerButton6.visibility = android.view.View.GONE
        
        // Cancel timer if running
        timer?.cancel()
    }

    private fun startRoundTimer() {
        timer?.cancel()
        timer = object : CountDownTimer(5000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                binding.timerTextView.text = (millisUntilFinished / 1000).toString()
            }

            override fun onFinish() {
                binding.timerTextView.text = "0"
                 // Time's up! The server will handle elimination.
            }
        }.start()
    }


    private fun navigateToGameEnd() {
        val intent = Intent(this, GameEndActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        timer?.cancel()
    }
}
