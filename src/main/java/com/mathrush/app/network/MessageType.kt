package com.mathrush.app.network

object MessageType {
    // Client to Server
    const val CREATE_GAME = "CREATE_GAME"
    const val JOIN_GAME = "JOIN_GAME"
    const val START_GAME = "START_GAME"
    const val ANSWER = "ANSWER"
    const val GET_GAMES_LIST = "GET_GAMES_LIST"
    const val LEAVE_GAME = "LEAVE_GAME"

    // Server to Client
    const val GAME_STATE = "GAME_STATE"
    const val QUESTION = "QUESTION"
    const val ROUND_RESULT = "ROUND_RESULT"
    const val LEADERBOARD = "LEADERBOARD"
    const val GAME_ENDED = "GAME_ENDED"
    const val ERROR = "ERROR"
    const val PLAYER_JOINED = "PLAYER_JOINED"
    const val PLAYER_LEFT = "PLAYER_LEFT"
    const val GAMES_LIST = "GAMES_LIST"
}
