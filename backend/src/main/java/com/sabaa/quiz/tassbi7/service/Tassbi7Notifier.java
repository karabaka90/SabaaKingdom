package com.sabaa.quiz.tassbi7.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.Map;

/**
 * Signal temps réel (STOMP, broker existant) : « quelque chose a changé dans ce groupe ».
 * Le message ne contient AUCUNE donnée : les clients rechargent via l'API REST authentifiée.
 */
@Component
public class Tassbi7Notifier {

    public static final String TOPIC_PREFIX = "/topic/tassbi7/group/";

    private static final Map<String, String> PAYLOAD = Map.of("type", "changed");

    private final ObjectProvider<SimpMessagingTemplate> template;

    public Tassbi7Notifier(ObjectProvider<SimpMessagingTemplate> template) {
        this.template = template;
    }

    /** Publie après le commit de la transaction courante (ou immédiatement hors transaction). */
    public void groupsChanged(Collection<String> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return;
        }
        Runnable send = () -> {
            SimpMessagingTemplate t = template.getIfAvailable();
            if (t == null) {
                return;
            }
            for (String id : groupIds) {
                try {
                    t.convertAndSend(TOPIC_PREFIX + id, PAYLOAD);
                } catch (RuntimeException ignored) {
                    // signal best-effort : le client se resynchronise de toute façon à la reconnexion
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}
