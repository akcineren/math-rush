package com.mathrush.app.network

import com.google.gson.annotations.SerializedName
import com.mathrush.app.model.Player
import com.mathrush.app.model.Question
import com.mathrush.app.model.GameState
import com.mathrush.app.model.GameInfo

data class GameMessage(
    @SerializedName("type") val type: String,
    @SerializedName("sessionId") val sessionId: String? = null,
    @SerializedName("playerId") val playerId: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("answer") val answer: Int? = null,
    @SerializedName("question") val question: Question? = null,
    @SerializedName("error") val error: String? = null,
    @SerializedName("leaderboard") val leaderboard: List<Player>? = null,
    @SerializedName("gameState") val gameState: GameState? = null,
    @SerializedName("gamesList") val gamesList: List<GameInfo>? = null
)
