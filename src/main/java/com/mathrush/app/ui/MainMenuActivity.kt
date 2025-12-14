package com.mathrush.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mathrush.app.databinding.ActivityMainMenuBinding

class MainMenuActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainMenuBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Load saved username
        val savedUsername = getUsername()
        if (savedUsername.isNotEmpty()) {
            binding.usernameEditText.setText(savedUsername)
        }

        binding.startPlayingButton.setOnClickListener {
            val username = binding.usernameEditText.text.toString().trim()
            if (validateUsername(username)) {
                saveUsername(username)
                val intent = Intent(this, GameListActivity::class.java)
                intent.putExtra("USERNAME", username)
                startActivity(intent)
            }
        }
    }

    private fun validateUsername(username: String): Boolean {
        if (username.isEmpty()) {
            Toast.makeText(this, "Username cannot be empty", Toast.LENGTH_SHORT).show()
            return false
        }
        if (username.length > 20) {
            Toast.makeText(this, "Username cannot exceed 20 characters", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    private fun saveUsername(username: String) {
        val sharedPreferences = getSharedPreferences("MathRushPrefs", Context.MODE_PRIVATE)
        sharedPreferences.edit().putString("USERNAME", username).apply()
    }

    private fun getUsername(): String {
        val sharedPreferences = getSharedPreferences("MathRushPrefs", Context.MODE_PRIVATE)
        return sharedPreferences.getString("USERNAME", "") ?: ""
    }
}
