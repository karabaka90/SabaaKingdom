package com.sabaa.quiz.store;

import com.sabaa.quiz.model.SessionModels.SessionState;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemorySessionStore {

    private final Map<String, SessionState> sessions = new ConcurrentHashMap<>();

    public SessionState save(SessionState session) {
        sessions.put(session.getId(), session);
        return session;
    }

    public Optional<SessionState> findById(String id) {
        return Optional.ofNullable(sessions.get(id));
    }

    public Map<String, SessionState> findAll() {
        return Map.copyOf(sessions);
    }

    public void removeById(String id) {
        if (id == null || id.isBlank()) {
            return;
        }
        sessions.remove(id);
    }
}
