package com.mathrush.model;

import com.google.gson.annotations.SerializedName;
import com.mathrush.concurrent.CustomLock;

/**
 * Represents a player in a game session.
 */
public class Player {
    private final String playerId;
    private final String username;
    private volatile int score;
    @SerializedName("eliminated")
    private volatile boolean isEliminated;
    private volatile long lastAnswerTime;
    private transient final CustomLock lock = new CustomLock();

    public Player(String playerId, String username) {
        this.playerId = playerId;
        this.username = username;
        this.score = 0;
        this.isEliminated = false;
        this.lastAnswerTime = 0;
    }

    public String getPlayerId() {
        return playerId;
    }

    public String getUsername() {
        return username;
    }

    public int getScore() {
        lock.lock();
        try {
            return score;
        } finally {
            lock.unlock();
        }
    }

    public void addScore(int points) {
        lock.lock();
        try {
            this.score += points;
        } finally {
            lock.unlock();
        }
    }

    public boolean isEliminated() {
        return isEliminated;
    }

    public void eliminate() {
        lock.lock();
        try {
            this.isEliminated = true;
        } finally {
            lock.unlock();
        }
    }

    public long getLastAnswerTime() {
        return lastAnswerTime;
    }

    public void setLastAnswerTime(long time) {
        this.lastAnswerTime = time;
    }

    @Override
    public String toString() {
        return "Player{id='" + playerId + "', username='" + username + 
               "', score=" + score + ", eliminated=" + isEliminated + "}";
    }
}

