package com.mathrush.server;

import com.mathrush.concurrent.CustomLock;
import com.mathrush.game.GameSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages multiple concurrent game sessions.
 * Uses custom concurrency primitives for thread-safe session management.
 */
public class GameManager {
    private static final Logger logger = LoggerFactory.getLogger(GameManager.class);
    private final Map<String, GameSession> sessions = new ConcurrentHashMap<>();
    private final CustomLock managerLock = new CustomLock();

    /**
     * Creates a new game session.
     * @return the session ID
     */
    public String createSession() {
        managerLock.lock();
        try {
            String sessionId = UUID.randomUUID().toString();
            GameSession session = new GameSession(sessionId);
            sessions.put(sessionId, session);
            logger.info("Created new game session: {}", sessionId);
            return sessionId;
        } finally {
            managerLock.unlock();
        }
    }

    /**
     * Gets a game session by ID.
     * @param sessionId the session ID
     * @return the game session, or null if not found
     */
    public GameSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }

    /**
     * Removes a game session.
     * @param sessionId the session ID
     */
    public void removeSession(String sessionId) {
        managerLock.lock();
        try {
            sessions.remove(sessionId);
            logger.info("Removed game session: {}", sessionId);
        } finally {
            managerLock.unlock();
        }
    }

    /**
     * Gets all active sessions.
     * @return a map of all sessions
     */
    public Map<String, GameSession> getAllSessions() {
        return new ConcurrentHashMap<>(sessions);
    }
}

