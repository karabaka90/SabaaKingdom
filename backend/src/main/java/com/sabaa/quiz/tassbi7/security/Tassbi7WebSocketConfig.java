package com.sabaa.quiz.tassbi7.security;

import com.sabaa.quiz.tassbi7.Tassbi7Properties;
import com.sabaa.quiz.tassbi7.repository.Tassbi7GroupMemberRepository;
import com.sabaa.quiz.tassbi7.service.Tassbi7Notifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * STOMP du module, branché sur le broker existant (`/topic`) via un second configurateur : la configuration
 * WebSocket des quiz n'est pas modifiée.
 * <ul>
 *   <li>endpoint dédié {@code /api/tassbi7/ws} (couvert par la chaîne de sécurité TASSBI7 : session obligatoire,
 *       cookie limité à ce chemin, origines autorisées explicitement) ;</li>
 *   <li>abonnement autorisé seulement à {@code /topic/tassbi7/group/{id}} d'un groupe dont on est membre ;</li>
 *   <li>un client ne peut jamais publier (SEND) sur ces destinations ;</li>
 *   <li>une connexion TASSBI7 ne peut pas s'abonner aux topics des quiz ;</li>
 *   <li>les messages ne portent aucune donnée (simple signal « changé »).</li>
 * </ul>
 */
@Configuration
public class Tassbi7WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    static final String WS_SESSION_ATTR = "tassbi7.sessionId";
    private static final String TOPIC_ROOT = "/topic/tassbi7/";

    private final Tassbi7Properties props;
    private final Tassbi7GroupMemberRepository members;

    public Tassbi7WebSocketConfig(Tassbi7Properties props, Tassbi7GroupMemberRepository members) {
        this.props = props;
        this.members = members;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/api/tassbi7/ws")
                .setAllowedOrigins(props.getAllowedOrigins().toArray(String[]::new))
                .addInterceptors(new HandshakeInterceptor() {
                    @Override
                    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
                        if (request instanceof ServletServerHttpRequest servlet
                                && servlet.getServletRequest().getAttribute(Tassbi7AccessFilter.SESSION_ATTRIBUTE) instanceof String sid) {
                            attributes.put(WS_SESSION_ATTR, sid);
                            return true;
                        }
                        return false;
                    }

                    @Override
                    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                               WebSocketHandler wsHandler, Exception exception) {
                    }
                });
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null || accessor.getCommand() == null) {
                    return message;
                }
                Map<String, Object> attrs = accessor.getSessionAttributes();
                String sid = attrs == null ? null : (String) attrs.get(WS_SESSION_ATTR);
                StompCommand cmd = accessor.getCommand();
                String dest = accessor.getDestination();

                if (cmd == StompCommand.SUBSCRIBE) {
                    if (dest != null && dest.startsWith(TOPIC_ROOT)) {
                        String prefix = Tassbi7Notifier.TOPIC_PREFIX;
                        if (sid == null || !dest.startsWith(prefix)
                                || !members.existsByGroupIdAndSessionId(dest.substring(prefix.length()), sid)) {
                            throw new MessagingException("forbidden");
                        }
                    } else if (sid != null) {
                        throw new MessagingException("forbidden");
                    }
                } else if (cmd == StompCommand.SEND) {
                    if (sid != null || (dest != null && dest.startsWith(TOPIC_ROOT))) {
                        throw new MessagingException("forbidden");
                    }
                }
                return message;
            }
        });
    }
}
