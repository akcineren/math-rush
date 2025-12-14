package com.mathrush.app.model

import com.google.gson.annotations.SerializedName

/**
 * Represents a player in the game.
 */
data class Player(
    @SerializedName("playerId") val playerId: String,
    @SerializedName("username") val username: String,
    @SerializedName("score") val score: Int = 0,
    @SerializedName("eliminated") val isEliminated: Boolean = false
)
