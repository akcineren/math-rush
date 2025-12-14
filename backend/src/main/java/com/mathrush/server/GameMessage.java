package com.mathrush.server;

import com.google.gson.Gson;
import com.mathrush.model.Player;
import com.mathrush.model.Question;

import java.util.List;

/**
 * Message structure for WebSocket communication.
 */
public class GameMessage {
    private MessageType type;
    private String sessionId;
    private String playerId;
    private String username;
    private Integer answer;
    private Question question;
    private String error;
    private List<Player> leaderboard;
    private GameStateData gameState;
    private List<GameInfo> gamesList;

    // Getters and setters
    public MessageType getType() {
        return type;
    }

    public void setType(MessageType type) {
        this.type = type;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public Integer getAnswer() {
        return answer;
    }

    public void setAnswer(Integer answer) {
        this.answer = answer;
    }

    public Question getQuestion() {
        return question;
    }

    public void setQuestion(Question question) {
        this.question = question;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public List<Player> getLeaderboard() {
        return leaderboard;
    }

    public void setLeaderboard(List<Player> leaderboard) {
        this.leaderboard = leaderboard;
    }

    public GameStateData getGameState() {
        return gameState;
    }

    public void setGameState(GameStateData gameState) {
        this.gameState = gameState;
    }

    public List<GameInfo> getGamesList() {
        return gamesList;
    }

    public void setGamesList(List<GameInfo> gamesList) {
        this.gamesList = gamesList;
    }

    public String toJson() {
        Gson gson = new Gson();
        return gson.toJson(this);
    }

    public static GameMessage fromJson(String json) {
        Gson gson = new Gson();
        return gson.fromJson(json, GameMessage.class);
    }

    public static class GameStateData {
        private String state;
        private int round;
        private int activePlayers;
        private String creatorId;

        public GameStateData(String state, int round, int activePlayers) {
            this.state = state;
            this.round = round;
            this.activePlayers = activePlayers;
            this.creatorId = null;
        }

        public GameStateData(String state, int round, int activePlayers, String creatorId) {
            this.state = state;
            this.round = round;
            this.activePlayers = activePlayers;
            this.creatorId = creatorId;
        }

        public String getState() {
            return state;
        }

        public int getRound() {
            return round;
        }

        public int getActivePlayers() {
            return activePlayers;
        }

        public String getCreatorId() {
            return creatorId;
        }
    }
}

