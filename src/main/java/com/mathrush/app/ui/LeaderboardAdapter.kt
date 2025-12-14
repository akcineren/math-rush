package com.mathrush.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.mathrush.app.R
import com.mathrush.app.databinding.ItemLeaderboardPlayerBinding
import com.mathrush.app.model.Player

class LeaderboardAdapter(private var players: List<Player>) : RecyclerView.Adapter<LeaderboardAdapter.PlayerViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlayerViewHolder {
        val binding = ItemLeaderboardPlayerBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PlayerViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PlayerViewHolder, position: Int) {
        holder.bind(players[position], position + 1)
    }

    override fun getItemCount() = players.size

    fun updatePlayers(newPlayers: List<Player>) {
        // Sort: non-eliminated players first (by score descending), then eliminated players (by score descending)
        this.players = newPlayers.sortedWith(compareByDescending<Player> { !it.isEliminated }
            .thenByDescending { it.score })
        notifyDataSetChanged()
    }

    inner class PlayerViewHolder(private val binding: ItemLeaderboardPlayerBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(player: Player, rank: Int) {
            binding.rankTextView.text = "#$rank"
            // Show "(Eliminated)" next to the username if player is eliminated
            binding.usernameTextView.text = if (player.isEliminated) {
                "${player.username} (Eliminated)"
            } else {
                player.username
            }
            binding.scoreTextView.text = player.score.toString()

            // Hide the separate eliminated TextView since we're showing it in the username
            binding.eliminatedTextView.visibility = View.GONE
        }
    }
}
