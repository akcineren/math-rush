package com.mathrush.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.mathrush.app.R
import com.mathrush.app.model.GameInfo

class GameListAdapter(
    private var games: List<GameInfo>,
    private val onGameClick: (GameInfo) -> Unit
) : RecyclerView.Adapter<GameListAdapter.GameViewHolder>() {

    inner class GameViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardView: CardView = itemView as CardView
        val gameIdTextView: TextView = itemView.findViewById(R.id.gameIdTextView)
        val playersTextView: TextView = itemView.findViewById(R.id.playersTextView)
        val stateTextView: TextView = itemView.findViewById(R.id.stateTextView)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GameViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_game, parent, false)
        val holder = GameViewHolder(view)
        // Set click listener on the card view
        holder.cardView.setOnClickListener {
            onGameClick(games[holder.adapterPosition])
        }
        return holder
    }

    override fun onBindViewHolder(holder: GameViewHolder, position: Int) {
        val game = games[position]
        
        holder.gameIdTextView.text = "Game: ${game.sessionId.take(8)}..."
        holder.playersTextView.text = "Players: ${game.playerCount}/${game.maxPlayers}"
        holder.stateTextView.text = game.state
        
        // Set state color
        val stateColor = when (game.state) {
            "WAITING" -> android.R.color.holo_green_light
            "IN_PROGRESS" -> android.R.color.holo_orange_light
            else -> android.R.color.darker_gray
        }
        holder.stateTextView.setTextColor(
            ContextCompat.getColor(holder.itemView.context, stateColor)
        )
    }

    override fun getItemCount(): Int = games.size

    fun updateGames(newGames: List<GameInfo>) {
        games = newGames
        notifyDataSetChanged()
    }
}

