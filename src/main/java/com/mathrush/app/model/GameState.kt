package com.mathrush.app.model

import com.google.gson.annotations.SerializedName

data class GameState(
    @SerializedName("state") val state: String,
    @SerializedName("round") val round: Int,
    @SerializedName("activePlayers") val activePlayers: Int,
    @SerializedName("creatorId") val creatorId: String? = null
)
