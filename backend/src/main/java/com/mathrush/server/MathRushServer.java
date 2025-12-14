package com.mathrush.server;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.eclipse.jetty.websocket.server.config.JettyWebSocketServletContainerInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;


public class MathRushServer {
    private static final Logger logger = LoggerFactory.getLogger(MathRushServer.class);
    private static final int DEFAULT_PORT = 8080;
    // Idle timeout in milliseconds (30 minutes = 1800000ms)
    private static final long IDLE_TIMEOUT_MS = 30 * 60 * 1000L;
    private static final Duration IDLE_TIMEOUT = Duration.ofMinutes(30);

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                logger.warn("Invalid port number, using default: {}", DEFAULT_PORT);
            }
        }

        Server server = new Server();

 
        ServerConnector connector = new ServerConnector(server);
        connector.setHost("0.0.0.0");  // Listen on all network interfaces
        connector.setPort(port);
        connector.setIdleTimeout(IDLE_TIMEOUT_MS);
        server.addConnector(connector);

        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.SESSIONS);
        context.setContextPath("/");
        server.setHandler(context);

        JettyWebSocketServletContainerInitializer.configure(context, (servletContext, wsContainer) -> {
            wsContainer.setMaxTextMessageSize(65535);
            wsContainer.setIdleTimeout(IDLE_TIMEOUT);
            wsContainer.addMapping("/", GameWebSocketHandler.class);
        });

        try {
            server.start();
            logger.info("Math Rush Server started on port {}", port);
            server.join();
        } catch (Exception e) {
            logger.error("Failed to start server", e);
            System.exit(1);
        }
    }
}
