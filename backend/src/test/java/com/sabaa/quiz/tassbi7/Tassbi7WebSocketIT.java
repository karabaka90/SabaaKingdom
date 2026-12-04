package com.sabaa.quiz.tassbi7;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Permissions WebSocket : vraie connexion STOMP native sur le serveur embarqué.
 * (Test de bout en bout du serveur ; la reconnaissance vocale du navigateur n'est évidemment pas concernée.)
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:tassbi7ws;DB_CLOSE_DELAY=-1",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "app.quran.seed-on-startup=false",
                "app.academy.seed-on-startup=false",
                "app.malekgpt.ingest-on-startup=false",
                "app.malekgpt.enabled=false"
        })
class Tassbi7WebSocketIT {

    private static final String ORIGIN = "http://localhost:5173";

    @LocalServerPort int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();

    private HttpResponse<String> call(String method, String path, String cookie, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Origin", ORIGIN)
                .header("X-Tassbi7-Client", "web")
                .header("Content-Type", "application/json");
        if (cookie != null) {
            b.header("Cookie", "tassbi7_sid=" + cookie);
        }
        b.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String newSession() throws Exception {
        HttpResponse<String> r = call("POST", "/api/tassbi7/session", null, null);
        assertThat(r.statusCode()).isEqualTo(200);
        String setCookie = r.headers().firstValue("Set-Cookie").orElseThrow();
        return setCookie.substring("tassbi7_sid=".length(), setCookie.indexOf(';'));
    }

    private StompSession connect(String cookie, String origin) throws Exception {
        return connect(cookie, origin, new StompSessionHandlerAdapter() {
        });
    }

    private StompSession connect(String cookie, String origin, StompSessionHandlerAdapter sessionHandler) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add("Origin", origin);
        if (cookie != null) {
            headers.add("Cookie", "tassbi7_sid=" + cookie);
        }
        return client.connectAsync("ws://localhost:" + port + "/api/tassbi7/ws", headers, new StompHeaders(), sessionHandler)
                .get(5, TimeUnit.SECONDS);
    }

    private static class Collector extends StompSessionHandlerAdapter {
        final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
        final BlockingQueue<String> errors = new LinkedBlockingQueue<>();

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return JsonNode.class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            if (headers.getFirst("message") != null) { // en-tête présent uniquement sur les trames ERROR
                errors.add(String.valueOf(headers.getFirst("message")));
            } else {
                messages.add(String.valueOf(payload)); // JsonNode.toString() = JSON brut
            }
        }

        @Override
        public void handleTransportError(StompSession session, Throwable exception) {
            errors.add("transport");
        }
    }

    @Test
    void handshakeRequiresValidSessionAndAllowedOrigin() throws Exception {
        assertThatThrownBy(() -> connect(null, ORIGIN)).isNotNull();
        String sid = newSession();
        assertThatThrownBy(() -> connect(sid, "https://evil.example")).isNotNull();
        assertThatThrownBy(() -> connect("v1.forged.9999999999.AAAA", ORIGIN)).isNotNull();
        StompSession ok = connect(sid, ORIGIN);
        assertThat(ok.isConnected()).isTrue();
        ok.disconnect();
    }

    @Test
    void onlyMembersReceiveGroupSignals_andSignalsCarryNoData() throws Exception {
        String owner = newSession();
        HttpResponse<String> created = call("POST", "/api/tassbi7/groups", owner,
                "{\"name\":\"WS\",\"displayName\":\"Owner\",\"sharingEnabled\":true}");
        assertThat(created.statusCode()).isEqualTo(201);
        String gid = json.readTree(created.body()).get("groupId").asText();

        Collector memberEvents = new Collector();
        StompSession member = connect(owner, ORIGIN);
        member.subscribe("/topic/tassbi7/group/" + gid, memberEvents);

        String stranger = newSession();
        Collector strangerEvents = new Collector();
        StompSession outsider = connect(stranger, ORIGIN, strangerEvents); // les trames ERROR vont au handler de session
        outsider.subscribe("/topic/tassbi7/group/" + gid, strangerEvents);
        assertThat(strangerEvents.errors.poll(5, TimeUnit.SECONDS)).isNotNull(); // abonnement refusé (ERROR STOMP)

        Thread.sleep(500); // laisse l'abonnement STOMP s'établir
        String paris = LocalDate.now(ZoneId.of("Europe/Paris")).toString();
        HttpResponse<String> sync = call("POST", "/api/tassbi7/counts/sync", owner,
                "{\"timezone\":\"Europe/Paris\",\"dayKey\":\"" + paris + "\",\"entries\":[{\"dhikrId\":\"subhan-allah\",\"count\":3,\"version\":" + System.currentTimeMillis() + "}]}");
        assertThat(sync.statusCode()).isEqualTo(200);

        String ping = memberEvents.messages.poll(5, TimeUnit.SECONDS);
        assertThat(ping).isNotNull();
        JsonNode node = json.readTree(ping);
        assertThat(node.get("type").asText()).isEqualTo("changed");
        assertThat(ping).doesNotContain("subhan").doesNotContain("count");
        assertThat(strangerEvents.messages.poll(1, TimeUnit.SECONDS)).isNull();

        member.disconnect();
    }
}
