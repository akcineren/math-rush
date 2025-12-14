package com.mathrush.app.model

import com.google.gson.annotations.SerializedName

/**
 * Represents information about an active game session.
 */
data class GameInfo(
    @SerializedName("sessionId") val sessionId: String,
    @SerializedName("playerCount") val playerCount: Int,
    @SerializedName("maxPlayers") val maxPlayers: Int = 10,
    @SerializedName("state") val state: String,
    @SerializedName("round") val round: Int = 0
)

