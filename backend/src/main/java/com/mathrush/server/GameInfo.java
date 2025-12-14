package com.mathrush.server;

import com.mathrush.game.GameSession;

/**
 * Represents information about an active game session for listing purposes.
 */
public class GameInfo {
    private String sessionId;
    private int playerCount;
    private int maxPlayers;
    private String state;
    private int round;

    public GameInfo() {
    }

    public GameInfo(GameSession gameSession) {
        this.sessionId = gameSession.getSessionId();
        this.playerCount = gameSession.getActivePlayerCount();
        this.maxPlayers = 10; // Default max players
        this.state = gameSession.getState().toString();
        this.round = gameSession.getCurrentRound();
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public int getPlayerCount() {
        return playerCount;
    }

    public void setPlayerCount(int playerCount) {
        this.playerCount = playerCount;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(int maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public int getRound() {
        return round;
    }

    public void setRound(int round) {
        this.round = round;
    }
}

