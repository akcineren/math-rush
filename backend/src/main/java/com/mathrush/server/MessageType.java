package com.mathrush.server;

/**
 * Message types for WebSocket communication.
 */
public enum MessageType {
    JOIN_GAME,
    CREATE_GAME,
    START_GAME,
    QUESTION,
    ANSWER,
    ROUND_RESULT,
    GAME_STATE,
    ERROR,
    PLAYER_JOINED,
    PLAYER_LEFT,
    LEADERBOARD,
    GAME_ENDED,
    GET_GAMES_LIST,
    GAMES_LIST,
    LEAVE_GAME
}

