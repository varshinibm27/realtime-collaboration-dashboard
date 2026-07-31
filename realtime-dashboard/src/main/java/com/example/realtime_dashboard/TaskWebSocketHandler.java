package com.example.realtime_dashboard;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class TaskWebSocketHandler extends TextWebSocketHandler {

    private static final CopyOnWriteArrayList<WebSocketSession> sessions = new CopyOnWriteArrayList<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private TaskRepository taskRepository;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        sessions.add(session);
        
        // Resume Feature: Load all historical tasks from database for the newly connected user
        List<Task> existingTasks = taskRepository.findAll();
        for (Task task : existingTasks) {
            String formattedMessage = task.getUsername() + ": " + task.getContent();
            session.sendMessage(new TextMessage(formattedMessage));
        }
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        String payload = message.getPayload();
        
        // Message expected format: "Username|Task Content"
        if (payload.contains("|")) {
            String[] parts = payload.split("\\|", 2);
            String user = parts[0];
            String content = parts[1];

            // 1. Save data permanently to the database
            Task task = new Task();
            task.setUsername(user);
            task.setContent(content);
            taskRepository.save(task);

            // 2. Broadcast live formatted message to everyone
            String formattedBroadcast = user + ": " + content;
            for (WebSocketSession webSocketSession : sessions) {
                if (webSocketSession.isOpen()) {
                    webSocketSession.sendMessage(new TextMessage(formattedBroadcast));
                }
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, org.springframework.web.socket.CloseStatus status) throws Exception {
        sessions.remove(session);
    }
}
