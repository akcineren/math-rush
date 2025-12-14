package com.mathrush.server;

import com.mathrush.game.GameSession;
import com.mathrush.model.Player;
import org.eclipse.jetty.websocket.api.Session;
import org.eclipse.jetty.websocket.api.annotations.OnWebSocketClose;
import org.eclipse.jetty.websocket.api.annotations.OnWebSocketConnect;
import org.eclipse.jetty.websocket.api.annotations.OnWebSocketMessage;
import org.eclipse.jetty.websocket.api.annotations.WebSocket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket handler for game communication.
 * Handles concurrent connections from multiple players.
 */
@WebSocket
public class GameWebSocketHandler {
    private static final Logger logger = LoggerFactory.getLogger(GameWebSocketHandler.class);
    private static final GameManager gameManager = new GameManager();
    
    // Map of WebSocket session to player info
    private static final Map<Session, PlayerSession> playerSessions = new ConcurrentHashMap<>();
    
    // Map of player ID to WebSocket session
    private static final Map<String, Session> playerToSession = new ConcurrentHashMap<>();

    @OnWebSocketConnect
    public void onConnect(Session session) {
        logger.info("WebSocket connection opened: {}", session.getRemoteAddress());
    }

    @OnWebSocketClose
    public void onClose(Session session, int statusCode, String reason) {
        logger.info("WebSocket connection closed: {} ({}: {})", session.getRemoteAddress(), statusCode, reason);
        
        PlayerSession playerSession = playerSessions.remove(session);
        if (playerSession != null) {
            playerToSession.remove(playerSession.getPlayerId());
            
            GameSession gameSession = gameManager.getSession(playerSession.getSessionId());
            if (gameSession != null) {
                gameSession.removePlayer(playerSession.getPlayerId());
                
                // Check if game is now empty and should be removed
                // Only remove if game is in WAITING state (not started) and has no players
                // Use a delayed removal to handle brief disconnections during navigation
                if (gameSession.getActivePlayerCount() == 0 && gameSession.getState() == GameSession.GameState.WAITING) {
                    final String sessionIdToRemove = playerSession.getSessionId();
                    // Delay removal by 2 seconds to handle brief disconnections
                    new Thread(() -> {
                        try {
                            Thread.sleep(2000);
                            // Double-check the game is still empty before removing
                            GameSession checkSession = gameManager.getSession(sessionIdToRemove);
                            if (checkSession != null && checkSession.getActivePlayerCount() == 0 
                                    && checkSession.getState() == GameSession.GameState.WAITING) {
                                logger.info("Removing empty game session: {}", sessionIdToRemove);
                                gameManager.removeSession(sessionIdToRemove);
                            }
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }).start();
                } else if (gameSession.getActivePlayerCount() > 0) {
                    // Notify other players with updated game state
                    broadcastToSession(playerSession.getSessionId(), 
                        createPlayerLeftMessage(gameSession, playerSession.getPlayerId(), playerSession.getUsername()));
                }
            }
        }
    }

    @OnWebSocketMessage
    public void onMessage(Session session, String message) {
        try {
            logger.debug("Raw message received: {}", message);
            GameMessage msg = GameMessage.fromJson(message);
            if (msg == null) {
                logger.error("Failed to parse message: {}", message);
                sendError(session, "Invalid message format");
                return;
            }
            
            MessageType type = msg.getType();
            if (type == null) {
                logger.error("Message type is null. Raw message: {}", message);
                sendError(session, "Message type is required");
                return;
            }
            
            logger.debug("Received message type: {}", type);

            switch (type) {
                case CREATE_GAME:
                    handleCreateGame(session, msg);
                    break;
                case JOIN_GAME:
                    handleJoinGame(session, msg);
                    break;
                case START_GAME:
                    handleStartGame(session, msg);
                    break;
                case ANSWER:
                    handleAnswer(session, msg);
                    break;
                case GET_GAMES_LIST:
                    handleGetGamesList(session);
                    break;
                case LEAVE_GAME:
                    handleLeaveGame(session);
                    break;
                default:
                    sendError(session, "Unknown message type: " + type);
            }
        } catch (Exception e) {
            logger.error("Error processing message", e);
            sendError(session, "Error processing message: " + e.getMessage());
        }
    }

    private void handleCreateGame(Session session, GameMessage msg) {
        // Check if player is already in a game session
        PlayerSession existingSession = playerSessions.get(session);
        if (existingSession != null) {
            sendError(session, "You are already in a game session. Please leave your current game first.");
            return;
        }
        
        String sessionId = gameManager.createSession();
        GameSession gameSession = gameManager.getSession(sessionId);
        String playerId = UUID.randomUUID().toString();
        
        Player player = new Player(playerId, msg.getUsername());
        if (!gameSession.addPlayer(player, true)) { // true = isCreator
            sendError(session, "Could not create game");
            gameManager.removeSession(sessionId);
            return;
        }
        
        PlayerSession playerSession = new PlayerSession(playerId, sessionId, msg.getUsername());
        playerSessions.put(session, playerSession);
        playerToSession.put(playerId, session);

        GameMessage response = new GameMessage();
        response.setType(MessageType.GAME_STATE);
        response.setSessionId(sessionId);
        response.setPlayerId(playerId);
        response.setGameState(new GameMessage.GameStateData("WAITING", 0, gameSession.getActivePlayerCount(), gameSession.getCreatorId()));
        
        sendMessage(session, response);
    }

    private void handleJoinGame(Session session, GameMessage msg) {
        // Check if player is already in a game session
        PlayerSession existingSession = playerSessions.get(session);
        if (existingSession != null) {
            sendError(session, "You are already in a game session. Please leave your current game first.");
            return;
        }
        
        GameSession gameSession = gameManager.getSession(msg.getSessionId());
        if (gameSession == null) {
            sendError(session, "Game session not found");
            return;
        }

        if (gameSession.getState() != GameSession.GameState.WAITING) {
            sendError(session, "Game already started");
            return;
        }

        // Check if username is already taken
        if (gameSession.isUsernameTaken(msg.getUsername())) {
            sendError(session, "Username already taken. Please choose a different username.");
            return;
        }

        String playerId = UUID.randomUUID().toString();
        Player player = new Player(playerId, msg.getUsername());
        
        if (!gameSession.addPlayer(player)) {
            sendError(session, "Could not join game");
            return;
        }

        PlayerSession playerSession = new PlayerSession(playerId, msg.getSessionId(), msg.getUsername());
        playerSessions.put(session, playerSession);
        playerToSession.put(playerId, session);

        // Send confirmation to joining player
        GameMessage response = new GameMessage();
        response.setType(MessageType.GAME_STATE);
        response.setSessionId(msg.getSessionId());
        response.setPlayerId(playerId);
        response.setGameState(new GameMessage.GameStateData(
            gameSession.getState().toString(), 
            gameSession.getCurrentRound(), 
            gameSession.getActivePlayerCount(),
            gameSession.getCreatorId()));
        
        sendMessage(session, response);

        // Notify other players with updated game state
        broadcastToSession(msg.getSessionId(), 
            createPlayerJoinedMessage(gameSession, playerId, msg.getUsername()));
    }

    private void handleStartGame(Session session, GameMessage msg) {
        PlayerSession playerSession = playerSessions.get(session);
        if (playerSession == null) {
            sendError(session, "Not in a game session");
            return;
        }

        GameSession gameSession = gameManager.getSession(playerSession.getSessionId());
        if (gameSession == null) {
            sendError(session, "Game session not found");
            return;
        }

        // Only the creator can start the game
        if (!playerSession.getPlayerId().equals(gameSession.getCreatorId())) {
            sendError(session, "Only the game creator can start the game");
            return;
        }

        if (!gameSession.startGame()) {
            sendError(session, "Could not start game");
            return;
        }

        // Notify all players that game is starting
        GameMessage startMsg = new GameMessage();
        startMsg.setType(MessageType.GAME_STATE);
        startMsg.setSessionId(gameSession.getSessionId());
        startMsg.setGameState(new GameMessage.GameStateData(
            "STARTING",
            gameSession.getCurrentRound(),
            gameSession.getActivePlayerCount(),
            gameSession.getCreatorId()));
        
        // Broadcast to all players in the session
        broadcastToSession(gameSession.getSessionId(), startMsg);
        
        // Synchronize all players using barrier before starting the round
        // This ensures all players receive the first question at the same time
        new Thread(() -> {
            try {
                // Collect all player sessions for this game
                final List<Session> playerSessionsList = new java.util.ArrayList<>();
                for (Map.Entry<Session, PlayerSession> entry : playerSessions.entrySet()) {
                    if (entry.getValue().getSessionId().equals(gameSession.getSessionId())) {
                        playerSessionsList.add(entry.getKey());
                    }
                }
                
                logger.info("Synchronizing {} players at game start barrier for session {}", 
                    playerSessionsList.size(), gameSession.getSessionId());
                
                // Create a thread for each player to await at the barrier
                // This represents each player being "ready" to start
                List<Thread> awaitThreads = new java.util.ArrayList<>();
                for (Session playerWebSocketSession : playerSessionsList) {
                    Thread awaitThread = new Thread(() -> {
                        try {
                            int index = gameSession.awaitGameStart();
                            logger.debug("Player thread passed barrier with index {} for session {}", 
                                index, gameSession.getSessionId());
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            logger.error("Interrupted while waiting at game start barrier", e);
                        }
                    });
                    awaitThread.start();
                    awaitThreads.add(awaitThread);
                }
                
                // Wait for all threads to complete (barrier releases when all N threads arrive)
                for (Thread t : awaitThreads) {
                    t.join();
                }
                
                // All players have passed the barrier - start the first round simultaneously
                logger.info("All {} players passed game start barrier - starting round for session {}", 
                    playerSessionsList.size(), gameSession.getSessionId());
                startRound(gameSession);
                
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Interrupted while synchronizing game start", e);
                sendError(session, "Game start synchronization interrupted");
            } catch (Exception e) {
                logger.error("Error synchronizing game start", e);
                sendError(session, "Error starting game: " + e.getMessage());
            }
        }).start();
    }

    private void handleAnswer(Session session, GameMessage msg) {
        PlayerSession playerSession = playerSessions.get(session);
        if (playerSession == null) {
            sendError(session, "Not in a game session");
            return;
        }

        GameSession gameSession = gameManager.getSession(playerSession.getSessionId());
        if (gameSession == null) {
            sendError(session, "Game session not found");
            return;
        }

        if (msg.getAnswer() == null) {
            sendError(session, "Answer is required");
            return;
        }

        gameSession.submitAnswer(playerSession.getPlayerId(), msg.getAnswer());
        
        // Check if player was eliminated by this answer
        com.mathrush.model.Player player = gameSession.getPlayer(playerSession.getPlayerId());
        boolean isEliminated = (player != null && player.isEliminated());
        
        if (isEliminated) {
            // Player was eliminated - send eliminated state message
            GameMessage eliminatedMsg = new GameMessage();
            eliminatedMsg.setType(MessageType.GAME_STATE);
            eliminatedMsg.setSessionId(playerSession.getSessionId());
            eliminatedMsg.setPlayerId(playerSession.getPlayerId());
            eliminatedMsg.setGameState(new GameMessage.GameStateData(
                "ELIMINATED",
                gameSession.getCurrentRound(),
                gameSession.getActivePlayerCount(),
                gameSession.getCreatorId()));
            eliminatedMsg.setLeaderboard(gameSession.getLeaderboard());
            sendMessage(session, eliminatedMsg);
        } else {
            // Send immediate feedback for correct answer
            GameMessage response = new GameMessage();
            response.setType(MessageType.ROUND_RESULT);
            response.setSessionId(playerSession.getSessionId());
            response.setAnswer(msg.getAnswer());
            // Note: We'll send full round results when round ends
            sendMessage(session, response);
        }
    }

    private void handleGetGamesList(Session session) {
        // Get all active games that are in WAITING state
        Map<String, GameSession> allSessions = gameManager.getAllSessions();
        List<GameInfo> activeGames = new java.util.ArrayList<>();
        
        for (GameSession gameSession : allSessions.values()) {
            // Only include games that are waiting for players
            if (gameSession.getState() == GameSession.GameState.WAITING && gameSession.getActivePlayerCount() > 0) {
                activeGames.add(new GameInfo(gameSession));
            }
        }
        
        // Send games list to client
        GameMessage response = new GameMessage();
        response.setType(MessageType.GAMES_LIST);
        response.setGamesList(activeGames);
        sendMessage(session, response);
        
        logger.debug("Sent {} active games to client", activeGames.size());
    }

    private void handleLeaveGame(Session session) {
        PlayerSession playerSession = playerSessions.get(session);
        if (playerSession == null) {
            sendError(session, "You are not in any game session");
            return;
        }

        GameSession gameSession = gameManager.getSession(playerSession.getSessionId());
        if (gameSession != null) {
            gameSession.removePlayer(playerSession.getPlayerId());
            
            // Remove from tracking maps
            playerSessions.remove(session);
            playerToSession.remove(playerSession.getPlayerId());
            
            logger.info("Player {} left game session {}", playerSession.getUsername(), playerSession.getSessionId());
            
            // If game still has players, notify them
            if (gameSession.getActivePlayerCount() > 0) {
                broadcastToSession(playerSession.getSessionId(), 
                    createPlayerLeftMessage(gameSession, playerSession.getPlayerId(), playerSession.getUsername()));
            }
            
            // Check if game should be removed (empty and in WAITING state)
            if (gameSession.getActivePlayerCount() == 0 && gameSession.getState() == GameSession.GameState.WAITING) {
                final String sessionIdToRemove = playerSession.getSessionId();
                // Delay removal by 2 seconds to handle brief reconnections
                new Thread(() -> {
                    try {
                        Thread.sleep(2000);
                        GameSession checkSession = gameManager.getSession(sessionIdToRemove);
                        if (checkSession != null && checkSession.getActivePlayerCount() == 0 
                                && checkSession.getState() == GameSession.GameState.WAITING) {
                            logger.info("Removing empty game session: {}", sessionIdToRemove);
                            gameManager.removeSession(sessionIdToRemove);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }).start();
            }
        } else {
            // Game session doesn't exist, just remove from tracking
            playerSessions.remove(session);
            playerToSession.remove(playerSession.getPlayerId());
        }
        
        // Send confirmation to the player
        GameMessage response = new GameMessage();
        response.setType(MessageType.GAME_STATE);
        response.setSessionId(null);
        response.setPlayerId(null);
        response.setGameState(null);
        sendMessage(session, response);
    }

    private void startRound(GameSession gameSession) {
        com.mathrush.model.Question question = gameSession.startRound();
        if (question == null) {
            // Game ended
            endGame(gameSession);
            return;
        }

        // Send question to active players, waiting message to eliminated players
        for (Map.Entry<Session, PlayerSession> entry : playerSessions.entrySet()) {
            if (entry.getValue().getSessionId().equals(gameSession.getSessionId())) {
                com.mathrush.model.Player player = gameSession.getPlayer(entry.getValue().getPlayerId());
                
                if (player != null && player.isEliminated()) {
                    // Send waiting message to eliminated players
                    GameMessage waitingMsg = new GameMessage();
                    waitingMsg.setType(MessageType.GAME_STATE);
                    waitingMsg.setSessionId(gameSession.getSessionId());
                    waitingMsg.setPlayerId(entry.getValue().getPlayerId());
                    waitingMsg.setGameState(new GameMessage.GameStateData(
                        "ELIMINATED",
                        gameSession.getCurrentRound(),
                        gameSession.getActivePlayerCount(),
                        gameSession.getCreatorId()));
                    waitingMsg.setLeaderboard(gameSession.getLeaderboard());
                    sendMessage(entry.getKey(), waitingMsg);
                } else {
                    // Send question to active players
                    GameMessage questionMsg = new GameMessage();
                    questionMsg.setType(MessageType.QUESTION);
                    questionMsg.setSessionId(gameSession.getSessionId());
                    questionMsg.setQuestion(question);
                    questionMsg.setGameState(new GameMessage.GameStateData(
                        gameSession.getState().toString(),
                        gameSession.getCurrentRound(),
                        gameSession.getActivePlayerCount(),
                        gameSession.getCreatorId()));
                    sendMessage(entry.getKey(), questionMsg);
                }
            }
        }

        // Schedule round end after 5 seconds
        new Thread(() -> {
            try {
                Thread.sleep(5000);
                endRound(gameSession);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }).start();
    }

    private void endRound(GameSession gameSession) {
        gameSession.endRound();

        // Broadcast leaderboard
        GameMessage leaderboardMsg = new GameMessage();
        leaderboardMsg.setType(MessageType.LEADERBOARD);
        leaderboardMsg.setSessionId(gameSession.getSessionId());
        leaderboardMsg.setLeaderboard(gameSession.getLeaderboard());
        leaderboardMsg.setGameState(new GameMessage.GameStateData(
            gameSession.getState().toString(),
            gameSession.getCurrentRound(),
            gameSession.getActivePlayerCount(),
            gameSession.getCreatorId()));

        broadcastToSession(gameSession.getSessionId(), leaderboardMsg);

        // If game is still in progress, start next round after a delay
        if (gameSession.getState() == GameSession.GameState.ROUND_END) {
            try {
                Thread.sleep(2000); // 2 second pause between rounds
                startRound(gameSession);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        } else if (gameSession.getState() == GameSession.GameState.FINISHED) {
            endGame(gameSession);
        }
    }

    private void endGame(GameSession gameSession) {
        String sessionId = gameSession.getSessionId();
        
        // Send GAME_ENDED message to all players
        GameMessage endMsg = new GameMessage();
        endMsg.setType(MessageType.GAME_ENDED);
        endMsg.setSessionId(sessionId);
        endMsg.setLeaderboard(gameSession.getLeaderboard());
        // Include game state so clients know the game has ended
        endMsg.setGameState(new GameMessage.GameStateData(
            gameSession.getState().toString(),
            gameSession.getCurrentRound(),
            gameSession.getActivePlayerCount(),
            gameSession.getCreatorId()));

        broadcastToSession(sessionId, endMsg);
        
        // Collect all sessions for this game before removing
        final List<Session> sessionsToKick = new java.util.ArrayList<>();
        final List<String> playerIdsToRemove = new java.util.ArrayList<>();
        
        for (Map.Entry<Session, PlayerSession> entry : playerSessions.entrySet()) {
            if (entry.getValue().getSessionId().equals(sessionId)) {
                sessionsToKick.add(entry.getKey());
                playerIdsToRemove.add(entry.getValue().getPlayerId());
            }
        }
        
        // Wait a bit before clearing session to allow clients to process GAME_ENDED and show leaderboard
        // Then kick all players and remove the session
        new Thread(() -> {
            try {
                // Give clients 3 seconds to process GAME_ENDED message and navigate to end screen
                Thread.sleep(3000);
                
                // Send GAME_STATE with null sessionId to clear session state on clients
                GameMessage clearSessionMsg = new GameMessage();
                clearSessionMsg.setType(MessageType.GAME_STATE);
                clearSessionMsg.setSessionId(null);
                clearSessionMsg.setPlayerId(null);
                clearSessionMsg.setGameState(null);
                
                for (Session session : sessionsToKick) {
                    try {
                        sendMessage(session, clearSessionMsg);
                    } catch (Exception e) {
                        logger.warn("Failed to send clear session message to player", e);
                    }
                }
                
                // Remove all players from tracking
                for (Session session : sessionsToKick) {
                    playerSessions.remove(session);
                }
                for (String playerId : playerIdsToRemove) {
                    playerToSession.remove(playerId);
                }
                
                // Remove the game session
                logger.info("Game ended. Removing session {} and kicking all players", sessionId);
                gameManager.removeSession(sessionId);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.error("Interrupted while waiting to clear session", e);
            }
        }).start();
    }

    private void broadcastToSession(String sessionId, GameMessage message) {
        for (Map.Entry<Session, PlayerSession> entry : playerSessions.entrySet()) {
            if (entry.getValue().getSessionId().equals(sessionId)) {
                sendMessage(entry.getKey(), message);
            }
        }
    }

    private void sendMessage(Session session, GameMessage message) {
        try {
            if (session.isOpen()) {
                session.getRemote().sendString(message.toJson());
            }
        } catch (IOException e) {
            logger.error("Error sending message", e);
        }
    }

    private void sendError(Session session, String error) {
        GameMessage errorMsg = new GameMessage();
        errorMsg.setType(MessageType.ERROR);
        errorMsg.setError(error);
        sendMessage(session, errorMsg);
    }

    private GameMessage createPlayerJoinedMessage(GameSession gameSession, String playerId, String username) {
        GameMessage msg = new GameMessage();
        msg.setType(MessageType.PLAYER_JOINED);
        msg.setPlayerId(playerId);
        msg.setUsername(username);
        msg.setSessionId(gameSession.getSessionId());
        // Include updated game state with current player count
        msg.setGameState(new GameMessage.GameStateData(
            gameSession.getState().toString(),
            gameSession.getCurrentRound(),
            gameSession.getActivePlayerCount(),
            gameSession.getCreatorId()));
        // Include updated leaderboard
        msg.setLeaderboard(gameSession.getLeaderboard());
        return msg;
    }

    private GameMessage createPlayerLeftMessage(GameSession gameSession, String playerId, String username) {
        GameMessage msg = new GameMessage();
        msg.setType(MessageType.PLAYER_LEFT);
        msg.setPlayerId(playerId);
        msg.setUsername(username);
        msg.setSessionId(gameSession.getSessionId());
        // Include updated game state with current player count
        msg.setGameState(new GameMessage.GameStateData(
            gameSession.getState().toString(),
            gameSession.getCurrentRound(),
            gameSession.getActivePlayerCount(),
            gameSession.getCreatorId()));
        // Include updated leaderboard
        msg.setLeaderboard(gameSession.getLeaderboard());
        return msg;
    }

    private static class PlayerSession {
        private final String playerId;
        private final String sessionId;
        private final String username;

        public PlayerSession(String playerId, String sessionId, String username) {
            this.playerId = playerId;
            this.sessionId = sessionId;
            this.username = username;
        }

        public String getPlayerId() {
            return playerId;
        }

        public String getSessionId() {
            return sessionId;
        }

        public String getUsername() {
            return username;
        }
    }
}

