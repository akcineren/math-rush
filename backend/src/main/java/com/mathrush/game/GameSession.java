package com.mathrush.game;

import com.mathrush.concurrent.CustomLock;
import com.mathrush.concurrent.CustomAtomicInteger;
import com.mathrush.concurrent.CustomBarrier;
import com.mathrush.model.Player;
import com.mathrush.model.Question;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GameSession {
    private static final Logger logger = LoggerFactory.getLogger(GameSession.class);
    private static final int ROUND_TIME_SECONDS = 5;
    private static final int POINTS_PER_CORRECT_ANSWER = 100;
    private static final int MAX_ROUNDS = 10;

    private final String sessionId;
    private final Map<String, Player> players;
    private final CustomLock sessionLock = new CustomLock();
    private final CustomAtomicInteger activePlayers = new CustomAtomicInteger(0);
    private volatile GameState state = GameState.WAITING;
    private volatile int currentRound = 0;
    private volatile Question currentQuestion;
    private volatile long roundStartTime;
    private final QuestionGenerator questionGenerator = new QuestionGenerator();
    private final Map<String, Integer> roundAnswers = new ConcurrentHashMap<>();
    private volatile String creatorId;
    private CustomBarrier gameStartBarrier;

    public enum GameState {
        WAITING, STARTING, IN_PROGRESS, ROUND_END, FINISHED
    }

    public GameSession(String sessionId) {
        this.sessionId = sessionId;
        this.players = new ConcurrentHashMap<>();
    }

    public boolean isUsernameTaken(String username) {
        sessionLock.lock();
        try {
            for (Player p : players.values()) {
                if (p.getUsername().equalsIgnoreCase(username)) {
                    return true;
                }
            }
            return false;
        } finally {
            sessionLock.unlock();
        }
    }

    public boolean addPlayer(Player player, boolean isCreator) {
        sessionLock.lock();
        try {
            if (state != GameState.WAITING) {
                return false;
            }
            if (isUsernameTaken(player.getUsername())) {
                logger.warn("Username {} is already taken in session {}", player.getUsername(), sessionId);
                return false;
            }
            players.put(player.getPlayerId(), player);
            activePlayers.incrementAndGet();
            if (isCreator) {
                creatorId = player.getPlayerId();
            }
            logger.info("Player {} joined session {}", player.getUsername(), sessionId);
            return true;
        } finally {
            sessionLock.unlock();
        }
    }

    public boolean addPlayer(Player player) {
        return addPlayer(player, false);
    }

    public void removePlayer(String playerId) {
        sessionLock.lock();
        try {
            Player player = players.remove(playerId);
            if (player != null && !player.isEliminated()) {
                activePlayers.decrementAndGet();
            }
            logger.info("Player {} left session {}", playerId, sessionId);
        } finally {
            sessionLock.unlock();
        }
    }

    public boolean startGame() {
        sessionLock.lock();
        try {
            if (state != GameState.WAITING || players.size() < 2) {
                return false;
            }
            state = GameState.STARTING;
            int playerCount = players.size();
            gameStartBarrier = new CustomBarrier(playerCount);
            logger.info("Game session {} starting with {} players - barrier initialized", sessionId, playerCount);
            return true;
        } finally {
            sessionLock.unlock();
        }
    }
    
    public int awaitGameStart() throws InterruptedException {
        CustomBarrier barrier = gameStartBarrier;
        if (barrier == null) {
            logger.warn("Game start barrier not initialized for session {}", sessionId);
            return -1;
        }
        logger.debug("Player waiting at game start barrier for session {}", sessionId);
        int index = barrier.await();
        logger.debug("Player passed game start barrier with index {} for session {}", index, sessionId);
        return index;
    }

    public Question startRound() {
        sessionLock.lock();
        try {
            if (state == GameState.FINISHED || getActivePlayerCount() < 1) {
                state = GameState.FINISHED;
                return null;
            }
            if (currentRound >= MAX_ROUNDS) {
                logger.info("Maximum rounds ({}) reached in session {}. Ending game.", MAX_ROUNDS, sessionId);
                state = GameState.FINISHED;
                return null;
            }
            currentRound++;
            currentQuestion = questionGenerator.generateQuestion();
            roundStartTime = System.currentTimeMillis();
            roundAnswers.clear();
            state = GameState.IN_PROGRESS;
            logger.info("Round {}/{} started in session {}: {}", currentRound, MAX_ROUNDS, sessionId, currentQuestion.getQuestionText());
            return currentQuestion;
        } finally {
            sessionLock.unlock();
        }
    }

    public boolean submitAnswer(String playerId, int answer) {
        sessionLock.lock();
        try {
            if (state != GameState.IN_PROGRESS || currentQuestion == null) {
                return false;
            }
            Player player = players.get(playerId);
            if (player == null || player.isEliminated()) {
                return false;
            }
            Integer previousAnswer = roundAnswers.putIfAbsent(playerId, answer);
            if (previousAnswer != null) {
                logger.debug("Player {} already submitted answer for round {}", playerId, currentRound);
                return false;
            }
            long answerTime = System.currentTimeMillis() - roundStartTime;
            boolean isCorrect = currentQuestion.isCorrect(answer);
            if (isCorrect && answerTime <= ROUND_TIME_SECONDS * 1000) {
                int points = calculatePoints(answerTime);
                player.addScore(points);
                player.setLastAnswerTime(answerTime);
                logger.info("Player {} answered correctly in {}ms, earned {} points", player.getUsername(), answerTime, points);
                return true;
            } else {
                player.eliminate();
                activePlayers.decrementAndGet();
                logger.info("Player {} eliminated (correct: {}, time: {}ms)", player.getUsername(), isCorrect, answerTime);
                return false;
            }
        } finally {
            sessionLock.unlock();
        }
    }

    public void endRound() {
        sessionLock.lock();
        try {
            if (state != GameState.IN_PROGRESS) {
                return;
            }
            state = GameState.ROUND_END;
            for (Player player : players.values()) {
                if (!player.isEliminated() && !roundAnswers.containsKey(player.getPlayerId())) {
                    player.eliminate();
                    activePlayers.decrementAndGet();
                    logger.info("Player {} eliminated for not answering", player.getUsername());
                }
            }
            if (getActivePlayerCount() <= 1) {
                state = GameState.FINISHED;
            }
        } finally {
            sessionLock.unlock();
        }
    }

    private int calculatePoints(long responseTimeMs) {
        if (responseTimeMs <= 0) {
            return POINTS_PER_CORRECT_ANSWER;
        }
        long maxTime = ROUND_TIME_SECONDS * 1000;
        int points = (int) (POINTS_PER_CORRECT_ANSWER * (1.0 - (responseTimeMs / (double) maxTime) * 0.9));
        return Math.max(10, points);
    }

    public String getSessionId() {
        return sessionId;
    }

    public GameState getState() {
        return state;
    }

    public int getCurrentRound() {
        return currentRound;
    }

    public Question getCurrentQuestion() {
        return currentQuestion;
    }

    public long getRoundStartTime() {
        return roundStartTime;
    }

    public int getActivePlayerCount() {
        return activePlayers.get();
    }
    
    public String getCreatorId() {
        return creatorId;
    }

    public Collection<Player> getPlayers() {
        sessionLock.lock();
        try {
            return new ArrayList<>(players.values());
        } finally {
            sessionLock.unlock();
        }
    }

    public Player getPlayer(String playerId) {
        sessionLock.lock();
        try {
            return players.get(playerId);
        } finally {
            sessionLock.unlock();
        }
    }

    public List<Player> getLeaderboard() {
        sessionLock.lock();
        try {
            List<Player> leaderboard = new ArrayList<>(players.values());
            leaderboard.sort((a, b) -> {
                int eliminatedCompare = Boolean.compare(a.isEliminated(), b.isEliminated());
                if (eliminatedCompare != 0) {
                    return eliminatedCompare;
                }
                return Integer.compare(b.getScore(), a.getScore());
            });
            return leaderboard;
        } finally {
            sessionLock.unlock();
        }
    }
}
