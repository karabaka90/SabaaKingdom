package com.sabaa.quiz.tassbi7;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.tassbi7.repository.Tassbi7DailyCountRepository;
import com.sabaa.quiz.tassbi7.repository.Tassbi7GroupMemberRepository;
import com.sabaa.quiz.tassbi7.repository.Tassbi7GroupRepository;
import com.sabaa.quiz.tassbi7.security.Tassbi7RateLimiter;
import com.sabaa.quiz.tassbi7.service.Tassbi7GroupService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests d'intégration TASSBI7 (H2 en mémoire). Ils vérifient la sécurité, l'isolation entre membres,
 * l'idempotence, la concurrence, la remise à zéro quotidienne et la non-régression de la sécurité existante.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tassbi7it;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "app.quran.seed-on-startup=false",
        "app.academy.seed-on-startup=false",
        "app.malekgpt.ingest-on-startup=false",
        "app.malekgpt.enabled=false"
})
@AutoConfigureMockMvc
class Tassbi7ApiIT {

    private static final String ORIGIN = "http://localhost:5173";
    private static final Instant T0 = Instant.parse("2026-12-04T10:00:00Z");
    private static final String DAY0 = "2026-12-04";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired Tassbi7Properties props;
    @Autowired Tassbi7Clock clock;
    @Autowired Tassbi7RateLimiter limiter;
    @Autowired Tassbi7GroupService service;
    @Autowired Tassbi7GroupRepository groups;
    @Autowired Tassbi7GroupMemberRepository members;
    @Autowired Tassbi7DailyCountRepository counts;

    @BeforeEach
    void setUp() {
        clock.setClock(Clock.fixed(T0, ZoneOffset.UTC));
        limiter.reset();
    }

    @AfterEach
    void tearDown() {
        clock.setClock(null);
    }

    // ------------------------------------------------------------------ helpers

    private MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder b, String cookie, Object body) throws Exception {
        b.header(HttpHeaders.ORIGIN, ORIGIN).header("X-Tassbi7-Client", "web");
        if (cookie != null) {
            b.cookie(new Cookie(props.getCookieName(), cookie));
        }
        if (body != null) {
            b.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        }
        return b;
    }

    private MockHttpServletRequestBuilder read(String path, String cookie) {
        MockHttpServletRequestBuilder b = get(path).header(HttpHeaders.ORIGIN, ORIGIN);
        if (cookie != null) {
            b.cookie(new Cookie(props.getCookieName(), cookie));
        }
        return b;
    }

    private String newSession() throws Exception {
        MvcResult r = mvc.perform(write(post("/api/tassbi7/session"), null, null)).andExpect(status().isOk()).andReturn();
        Cookie c = r.getResponse().getCookie(props.getCookieName());
        assertThat(c).isNotNull();
        return c.getValue();
    }

    private JsonNode createGroup(String cookie, boolean sharing) throws Exception {
        MvcResult r = mvc.perform(write(post("/api/tassbi7/groups"), cookie,
                        Map.of("name", "Les amis du dhikr", "displayName", "Haroun", "sharingEnabled", sharing)))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    private JsonNode join(String cookie, String token, String name, boolean sharing) throws Exception {
        MvcResult r = mvc.perform(write(post("/api/tassbi7/groups/join"), cookie,
                        Map.of("inviteToken", token, "displayName", name, "sharingEnabled", sharing)))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    private Map<String, Object> entry(String dhikr, int count, long version) {
        return Map.of("dhikrId", dhikr, "count", count, "version", version);
    }

    @SafeVarargs
    private void sync(String cookie, String dayKey, Map<String, Object>... entries) throws Exception {
        mvc.perform(write(post("/api/tassbi7/counts/sync"), cookie,
                        Map.of("timezone", "Europe/Paris", "dayKey", dayKey, "entries", List.of(entries))))
                .andExpect(status().isOk());
    }

    private JsonNode counts(String cookie, String groupId) throws Exception {
        MvcResult r = mvc.perform(read("/api/tassbi7/groups/" + groupId + "/counts", cookie))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString());
    }

    // ------------------------------------------------------------------ accès anonyme / sécurité

    @Test
    void anonymousSession_cookieIsHttpOnlySecureSameSite() throws Exception {
        MvcResult r = mvc.perform(write(post("/api/tassbi7/session"), null, null)).andExpect(status().isOk()).andReturn();
        String setCookie = r.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains("HttpOnly").contains("Secure").contains("SameSite=").contains("Path=/api/tassbi7");
    }

    @Test
    void protectedRoutesRequireSession_andTamperedCookieIsRejected() throws Exception {
        mvc.perform(read("/api/tassbi7/groups/whatever/counts", null)).andExpect(status().isUnauthorized());
        String sid = newSession();
        String tampered = sid.substring(0, sid.length() - 3) + (sid.endsWith("AAA") ? "BBB" : "AAA");
        mvc.perform(read("/api/tassbi7/groups/whatever/counts", tampered)).andExpect(status().isUnauthorized());
        // un identifiant de session « choisi » par le client, même bien formé, n'a pas de signature valide
        mvc.perform(read("/api/tassbi7/groups/whatever/counts", "v1.victimsession.9999999999.AAAA")).andExpect(status().isUnauthorized());
    }

    @Test
    void writeRequests_withoutClientHeaderOrWithForeignOrigin_areRejected() throws Exception {
        mvc.perform(post("/api/tassbi7/session").header(HttpHeaders.ORIGIN, ORIGIN)).andExpect(status().isForbidden());
        mvc.perform(post("/api/tassbi7/session").header("X-Tassbi7-Client", "web").header(HttpHeaders.ORIGIN, "https://evil.example"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/tassbi7/session").header("X-Tassbi7-Client", "web")).andExpect(status().isForbidden());
    }

    @Test
    void oversizedBody_isRejected() throws Exception {
        String sid = newSession();
        String huge = "x".repeat(props.getMaxBodyBytes() + 10);
        mvc.perform(write(post("/api/tassbi7/groups"), sid, Map.of("name", huge))).andExpect(status().isPayloadTooLarge());
    }

    @Test
    void sessionBootstrap_isRateLimited() throws Exception {
        int ok = 0;
        int limited = 0;
        for (int i = 0; i < props.getRateLimitSessionBootstrapPerMinute() + 5; i++) {
            int s = mvc.perform(write(post("/api/tassbi7/session"), null, null)).andReturn().getResponse().getStatus();
            if (s == 200) ok++;
            if (s == 429) limited++;
        }
        assertThat(ok).isEqualTo(props.getRateLimitSessionBootstrapPerMinute());
        assertThat(limited).isEqualTo(5);
    }

    @Test
    void displayNames_areSanitized_andInviteTokenStoredHashed() throws Exception {
        String sid = newSession();
        MvcResult r = mvc.perform(write(post("/api/tassbi7/groups"), sid,
                        Map.of("name", "<script>alert(1)</script>Amis", "displayName", "<img src=x onerror=1>Ali")))
                .andExpect(status().isCreated()).andReturn();
        JsonNode g = json.readTree(r.getResponse().getContentAsString());
        assertThat(g.get("name").asText()).doesNotContain("<").doesNotContain(">");
        assertThat(g.get("displayName").asText()).doesNotContain("<").doesNotContain("=");
        String token = g.get("inviteToken").asText();
        assertThat(token).hasSizeGreaterThanOrEqualTo(43);
        var entity = groups.findById(g.get("groupId").asText()).orElseThrow();
        assertThat(entity.getInviteTokenHash()).isNotEqualTo(token).hasSize(64);
    }

    @Test
    void existingSecurityIsUntouched_dashboardStillRequiresAuth() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ groupes, partage, isolation

    @Test
    void friendsSeeSharedCounts_andCollectiveTotal() throws Exception {
        String haroun = newSession();
        JsonNode g = createGroup(haroun, true);
        String gid = g.get("groupId").asText();
        String ahmed = newSession();
        join(ahmed, g.get("inviteToken").asText(), "Ahmed", true);

        sync(haroun, DAY0, entry("subhan-allah", 120, 1000), entry("astaghfirullah", 300, 1001));
        sync(ahmed, DAY0, entry("subhan-allah", 33, 1000), entry("allahu-akbar", 34, 1001));

        JsonNode view = counts(ahmed, gid);
        assertThat(view.get("dayKey").asText()).isEqualTo(DAY0);
        assertThat(view.get("collectiveTotal").asInt()).isEqualTo(120 + 300 + 33 + 34);
        assertThat(view.get("members")).hasSize(2);
        assertThat(view.get("members").get(0).get("me").asBoolean()).isTrue(); // « moi » en premier
        assertThat(view.get("members").get(0).get("displayName").asText()).isEqualTo("Ahmed");
    }

    @Test
    void joinIsIdempotent_andWrongTokenIs404() throws Exception {
        String a = newSession();
        JsonNode g = createGroup(a, false);
        String b = newSession();
        join(b, g.get("inviteToken").asText(), "Ahmed", false);
        join(b, g.get("inviteToken").asText(), "Ahmed", false);
        assertThat(members.countByGroupId(g.get("groupId").asText())).isEqualTo(2);
        mvc.perform(write(post("/api/tassbi7/groups/join"), b,
                        Map.of("inviteToken", "A".repeat(43), "displayName", "X"))).andExpect(status().isNotFound());
    }

    @Test
    void nonMember_cannotReadOrModifyGroup() throws Exception {
        String owner = newSession();
        JsonNode g = createGroup(owner, true);
        String gid = g.get("groupId").asText();
        sync(owner, DAY0, entry("subhan-allah", 10, 1000));

        String stranger = newSession();
        mvc.perform(read("/api/tassbi7/groups/" + gid + "/counts", stranger)).andExpect(status().isNotFound());
        mvc.perform(read("/api/tassbi7/groups/" + gid + "/members", stranger)).andExpect(status().isNotFound());
        mvc.perform(write(put("/api/tassbi7/groups/" + gid + "/membership"), stranger, Map.of("sharingEnabled", false)))
                .andExpect(status().isNotFound());
        mvc.perform(write(delete("/api/tassbi7/groups/" + gid + "/membership"), stranger, null)).andExpect(status().isNotFound());

        assertThat(counts(owner, gid).get("collectiveTotal").asInt()).isEqualTo(10);
    }

    @Test
    void fraudulentMemberOrSessionIdInBody_isIgnored_userOnlyChangesOwnCounts() throws Exception {
        String victim = newSession();
        JsonNode g = createGroup(victim, true);
        String gid = g.get("groupId").asText();
        sync(victim, DAY0, entry("subhan-allah", 50, 1000));

        String attacker = newSession();
        join(attacker, g.get("inviteToken").asText(), "Mallory", true);
        long victimMemberId = members.findByGroupIdOrderByJoinedAtAscIdAsc(gid).get(0).getId();
        // champs d'identité injectés : ignorés, la cible est TOUJOURS déduite du cookie signé
        mvc.perform(write(post("/api/tassbi7/counts/sync"), attacker, Map.of(
                        "timezone", "Europe/Paris", "dayKey", DAY0,
                        "memberId", victimMemberId, "sessionId", "victim", "groupId", gid,
                        "entries", List.of(entry("subhan-allah", 99999, 9_999_999_999_999L)))))
                .andExpect(status().isBadRequest()); // version trop lointaine dans le futur
        sync(attacker, DAY0, entry("subhan-allah", 7, 2000));

        JsonNode view = counts(victim, gid);
        JsonNode me = view.get("members").get(0);
        assertThat(me.get("me").asBoolean()).isTrue();
        assertThat(me.get("total").asInt()).isEqualTo(50);
        assertThat(view.get("collectiveTotal").asInt()).isEqualTo(57);
    }

    @Test
    void syncRejectsUnknownDhikrAndAbsurdCounts() throws Exception {
        String s = newSession();
        createGroup(s, true);
        mvc.perform(write(post("/api/tassbi7/counts/sync"), s, Map.of("timezone", "Europe/Paris", "dayKey", DAY0,
                "entries", List.of(entry("evil'; DROP TABLE x;--", 1, 5))))).andExpect(status().isBadRequest());
        mvc.perform(write(post("/api/tassbi7/counts/sync"), s, Map.of("timezone", "Europe/Paris", "dayKey", DAY0,
                "entries", List.of(entry("made-up-dhikr", 1, 5))))).andExpect(status().isBadRequest());
        mvc.perform(write(post("/api/tassbi7/counts/sync"), s, Map.of("timezone", "Europe/Paris", "dayKey", DAY0,
                "entries", List.of(entry("subhan-allah", 5_000_000, 5))))).andExpect(status().isBadRequest());
    }

    @Test
    void sync_isIdempotent_andStaleVersionsDoNotOverwrite() throws Exception {
        String s = newSession();
        JsonNode g = createGroup(s, true);
        String gid = g.get("groupId").asText();
        sync(s, DAY0, entry("alhamdulillah", 10, 2000));
        sync(s, DAY0, entry("alhamdulillah", 10, 2000)); // rejeu exact
        sync(s, DAY0, entry("alhamdulillah", 4, 1500));  // message en retard
        assertThat(counts(s, gid).get("collectiveTotal").asInt()).isEqualTo(10);
        sync(s, DAY0, entry("alhamdulillah", 9, 2500));  // annulation légitime plus récente
        assertThat(counts(s, gid).get("collectiveTotal").asInt()).isEqualTo(9);
    }

    @Test
    void concurrentSyncs_neverCreateDuplicateRows() throws Exception {
        String s = newSession();
        JsonNode g = createGroup(s, true);
        String gid = g.get("groupId").asText();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> fs = new java.util.ArrayList<>();
            for (int i = 0; i < 16; i++) {
                final int n = i;
                Callable<Integer> c = () -> mvc.perform(write(post("/api/tassbi7/counts/sync"), s, Map.of(
                        "timezone", "Europe/Paris", "dayKey", DAY0,
                        "entries", List.of(entry("subhan-allah", n + 1, 3000L + n))))).andReturn().getResponse().getStatus();
                fs.add(pool.submit(c));
            }
            for (Future<Integer> f : fs) {
                assertThat(f.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }
        long memberId = members.findByGroupIdOrderByJoinedAtAscIdAsc(gid).get(0).getId();
        var rows = counts.findByMemberIdAndDayKey(memberId, DAY0);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getCountValue()).isEqualTo(16); // la version la plus récente gagne
    }

    @Test
    void hidingCounts_removesThem_andNothingIsSharedWithoutOptIn() throws Exception {
        String a = newSession();
        JsonNode g = createGroup(a, false); // pas de partage par défaut
        String gid = g.get("groupId").asText();
        sync(a, DAY0, entry("subhan-allah", 12, 1000));
        assertThat(counts(a, gid).get("collectiveTotal").asInt()).isZero();

        mvc.perform(write(put("/api/tassbi7/groups/" + gid + "/membership"), a, Map.of("sharingEnabled", true)))
                .andExpect(status().isNoContent());
        sync(a, DAY0, entry("subhan-allah", 12, 1001));
        assertThat(counts(a, gid).get("collectiveTotal").asInt()).isEqualTo(12);

        mvc.perform(write(put("/api/tassbi7/groups/" + gid + "/membership"), a, Map.of("sharingEnabled", false)))
                .andExpect(status().isNoContent());
        assertThat(counts(a, gid).get("collectiveTotal").asInt()).isZero();
        assertThat(counts.findByGroupIdAndDayKey(gid, DAY0)).isEmpty();
    }

    @Test
    void deleteMyCounts_andLeave_removeSharedData() throws Exception {
        String a = newSession();
        JsonNode g = createGroup(a, true);
        String gid = g.get("groupId").asText();
        String b = newSession();
        join(b, g.get("inviteToken").asText(), "Bilal", true);
        sync(a, DAY0, entry("subhan-allah", 5, 1000));
        sync(b, DAY0, entry("subhan-allah", 6, 1000));

        mvc.perform(write(delete("/api/tassbi7/me/counts"), b, null)).andExpect(status().isOk()).andExpect(jsonPath("$.deleted").value(1));
        assertThat(counts(a, gid).get("collectiveTotal").asInt()).isEqualTo(5);

        mvc.perform(write(delete("/api/tassbi7/groups/" + gid + "/membership"), b, null)).andExpect(status().isNoContent());
        mvc.perform(read("/api/tassbi7/groups/" + gid + "/counts", b)).andExpect(status().isNotFound());

        mvc.perform(write(delete("/api/tassbi7/groups/" + gid + "/membership"), a, null)).andExpect(status().isNoContent());
        assertThat(groups.findById(gid)).isEmpty(); // dernier membre parti : groupe supprimé
    }

    // ------------------------------------------------------------------ remise à zéro quotidienne / fuseaux

    @Test
    void midnightInGroupTimezone_resetsCollectiveCounts_evenBeforeCleanup_thenPurgeIsIdempotent() throws Exception {
        String a = newSession();
        JsonNode g = createGroup(a, true);
        String gid = g.get("groupId").asText();

        clock.setClock(Clock.fixed(Instant.parse("2026-12-04T22:59:00Z"), ZoneOffset.UTC)); // 23:59 à Paris
        sync(a, DAY0, entry("subhan-allah", 40, 5000));
        assertThat(counts(a, gid).get("collectiveTotal").asInt()).isEqualTo(40);

        clock.setClock(Clock.fixed(Instant.parse("2026-12-04T23:01:00Z"), ZoneOffset.UTC)); // 00:01 le 5
        JsonNode next = counts(a, gid);
        assertThat(next.get("dayKey").asText()).isEqualTo("2026-12-05");
        assertThat(next.get("collectiveTotal").asInt()).isZero(); // exclu avant même le nettoyage
        assertThat(counts.findByGroupIdAndDayKey(gid, DAY0)).hasSize(1); // pas encore purgé

        // jamais de synchronisation d'une journée expirée
        mvc.perform(write(post("/api/tassbi7/counts/sync"), a, Map.of("timezone", "Europe/Paris", "dayKey", DAY0,
                "entries", List.of(entry("subhan-allah", 41, 6000))))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DAY_EXPIRED"));

        var first = service.purgeExpired();
        var second = service.purgeExpired();
        assertThat(first.expiredCounts()).isGreaterThanOrEqualTo(1);
        assertThat(second.expiredCounts()).isZero();
        assertThat(counts.findByGroupIdAndDayKey(gid, DAY0)).isEmpty();
        assertThat(groups.findById(gid)).isPresent(); // le groupe et son lien survivent à minuit
        sync(a, "2026-12-05", entry("subhan-allah", 3, 7000)); // la nouvelle journée repart de zéro
        assertThat(counts(a, gid).get("collectiveTotal").asInt()).isEqualTo(3);
    }

    private String groupDayKeyAt(String instant) throws Exception {
        clock.setClock(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)); // sessions/groupes créés à cet instant
        String s = newSession();
        String gid = createGroup(s, true).get("groupId").asText();
        return counts(s, gid).get("dayKey").asText();
    }

    @Test
    void dstTransition_dayBoundariesFollowGroupZone() throws Exception {
        // Heure d'été Europe/Paris : 28/03/2027 01:00 UTC. Minuit local du 29 = 22:00 UTC le 28.
        assertThat(groupDayKeyAt("2027-03-28T21:59:00Z")).isEqualTo("2027-03-28"); // 23:59 CEST
        assertThat(groupDayKeyAt("2027-03-28T22:01:00Z")).isEqualTo("2027-03-29"); // 00:01 CEST
        // Heure d'hiver : 31/10/2027 01:00 UTC. Minuit local du 1er novembre = 23:00 UTC le 31.
        assertThat(groupDayKeyAt("2027-10-31T22:59:00Z")).isEqualTo("2027-10-31"); // 23:59 CET
        assertThat(groupDayKeyAt("2027-10-31T23:01:00Z")).isEqualTo("2027-11-01"); // 00:01 CET
    }
    @Test
    void inactiveGroupsAreDeletedAfter30Days_activeOnesAreKept() throws Exception {
        String a = newSession();
        JsonNode inactive = createGroup(a, true);
        String b = newSession();
        JsonNode active = createGroup(b, true);

        clock.setClock(Clock.fixed(T0.plusSeconds(20L * 86400), ZoneOffset.UTC));
        sync(b, "2026-12-24", entry("subhan-allah", 1, T0.plusSeconds(20L * 86400).toEpochMilli())); // activité : prolonge
        clock.setClock(Clock.fixed(T0.plusSeconds(31L * 86400), ZoneOffset.UTC));

        var r = service.purgeExpired();
        assertThat(r.expiredGroups()).isGreaterThanOrEqualTo(1);
        assertThat(groups.findById(inactive.get("groupId").asText())).isEmpty();
        assertThat(groups.findById(active.get("groupId").asText())).isPresent();
        mvc.perform(write(post("/api/tassbi7/groups/join"), newSession(),
                        Map.of("inviteToken", inactive.get("inviteToken").asText(), "displayName", "Late")))
                .andExpect(status().isNotFound());
    }

    @Test
    void usingTassbi7IsPossibleForLoggedInSabaaUser_withoutLeakingIdentity() throws Exception {
        // Un JWT Sabaa éventuel n'est ni requis ni utilisé : seule la session anonyme TASSBI7 compte.
        String sid = newSession();
        MvcResult r = mvc.perform(write(post("/api/tassbi7/groups"), sid, Map.of("name", "X", "displayName", "Y"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
                .andExpect(status().isCreated()).andReturn();
        assertThat(r.getResponse().getContentAsString()).doesNotContain("@").doesNotContain("email");
    }
}
