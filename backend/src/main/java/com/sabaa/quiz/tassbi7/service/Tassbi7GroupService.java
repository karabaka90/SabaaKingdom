package com.sabaa.quiz.tassbi7.service;

import com.sabaa.quiz.tassbi7.Tassbi7Clock;
import com.sabaa.quiz.tassbi7.Tassbi7Exception;
import com.sabaa.quiz.tassbi7.Tassbi7Properties;
import com.sabaa.quiz.tassbi7.Tassbi7Text;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.CountEntry;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.CountsResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.CreateGroupRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.DhikrCount;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.GroupResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.JoinGroupRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.MemberCounts;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.MemberView;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.MembersResponse;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SharingRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SyncRequest;
import com.sabaa.quiz.tassbi7.dto.Tassbi7Dtos.SyncResponse;
import com.sabaa.quiz.tassbi7.entity.Tassbi7DailyCountEntity;
import com.sabaa.quiz.tassbi7.entity.Tassbi7GroupEntity;
import com.sabaa.quiz.tassbi7.entity.Tassbi7GroupMemberEntity;
import com.sabaa.quiz.tassbi7.repository.Tassbi7DailyCountRepository;
import com.sabaa.quiz.tassbi7.repository.Tassbi7GroupMemberRepository;
import com.sabaa.quiz.tassbi7.repository.Tassbi7GroupRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Règles métier des groupes. L'identité vient TOUJOURS de la session authentifiée (cookie signé),
 * jamais d'un identifiant fourni par le client. Un non-membre reçoit 404 (pas de fuite d'existence).
 */
@Service
public class Tassbi7GroupService {

    private static final SecureRandom RNG = new SecureRandom();
    private static final String DEFAULT_GROUP_NAME = "Les amis du dhikr";
    private static final String DEFAULT_MEMBER_NAME = "Ami";
    private static final long MAX_FUTURE_VERSION_SKEW_MS = Duration.ofDays(1).toMillis();

    private final Tassbi7GroupRepository groups;
    private final Tassbi7GroupMemberRepository members;
    private final Tassbi7DailyCountRepository counts;
    private final Tassbi7Properties props;
    private final Tassbi7Clock clock;
    private final Tassbi7Notifier notifier;
    private final TransactionTemplate tx;

    public Tassbi7GroupService(
            Tassbi7GroupRepository groups,
            Tassbi7GroupMemberRepository members,
            Tassbi7DailyCountRepository counts,
            Tassbi7Properties props,
            Tassbi7Clock clock,
            Tassbi7Notifier notifier,
            PlatformTransactionManager txManager
    ) {
        this.groups = groups;
        this.members = members;
        this.counts = counts;
        this.props = props;
        this.clock = clock;
        this.notifier = notifier;
        this.tx = new TransactionTemplate(txManager);
    }

    // ------------------------------------------------------------------ création / adhésion

    @Transactional
    public GroupResponse createGroup(String sessionId, CreateGroupRequest req) {
        if (members.countBySessionId(sessionId) >= props.getMaxGroupsPerSession()) {
            throw new Tassbi7Exception(HttpStatus.CONFLICT, "TOO_MANY_GROUPS");
        }
        Instant now = clock.now();
        String token = randomToken();

        Tassbi7GroupEntity g = new Tassbi7GroupEntity();
        g.setId(java.util.UUID.randomUUID().toString());
        g.setName(Tassbi7Text.sanitize(req.name(), 40, DEFAULT_GROUP_NAME));
        g.setInviteTokenHash(Tassbi7Text.sha256Hex(token));
        g.setTimezone(resolveZone(req.timezone()).getId());
        g.setCreatedAt(now);
        g.setExpiresAt(now.plus(Duration.ofDays(props.getGroupInactivityDays())));
        groups.save(g);

        Tassbi7GroupMemberEntity m = newMember(g.getId(), sessionId, req.displayName(), Boolean.TRUE.equals(req.sharingEnabled()), now);
        members.save(m);
        return toResponse(g, m, token);
    }

    /** Idempotent : rejoindre un groupe déjà rejoint renvoie l'adhésion existante. */
    public GroupResponse join(String sessionId, JoinGroupRequest req) {
        try {
            return tx.execute(status -> doJoin(sessionId, req));
        } catch (DataIntegrityViolationException race) {
            // deux jointures simultanées de la même session : la 2e retrouve l'adhésion créée par la 1re
            return tx.execute(status -> doJoin(sessionId, req));
        }
    }

    private GroupResponse doJoin(String sessionId, JoinGroupRequest req) {
        Instant now = clock.now();
        Tassbi7GroupEntity g = groups.findByInviteTokenHash(Tassbi7Text.sha256Hex(req.inviteToken()))
                .filter(x -> x.getExpiresAt().isAfter(now))
                .orElseThrow(() -> new Tassbi7Exception(HttpStatus.NOT_FOUND, "INVITE_INVALID"));

        var existing = members.findByGroupIdAndSessionId(g.getId(), sessionId);
        if (existing.isPresent()) {
            Tassbi7GroupMemberEntity m = existing.get();
            touch(g, now);
            return toResponse(g, m, null);
        }
        if (members.countBySessionId(sessionId) >= props.getMaxGroupsPerSession()) {
            throw new Tassbi7Exception(HttpStatus.CONFLICT, "TOO_MANY_GROUPS");
        }
        if (members.countByGroupId(g.getId()) >= props.getMaxMembersPerGroup()) {
            throw new Tassbi7Exception(HttpStatus.CONFLICT, "GROUP_FULL");
        }
        Tassbi7GroupMemberEntity m = members.saveAndFlush(
                newMember(g.getId(), sessionId, req.displayName(), Boolean.TRUE.equals(req.sharingEnabled()), now));
        touch(g, now);
        notifier.groupsChanged(List.of(g.getId()));
        return toResponse(g, m, null);
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public MembersResponse listMembers(String sessionId, String groupId) {
        Tassbi7GroupEntity g = requireActiveGroup(groupId);
        Tassbi7GroupMemberEntity me = requireMember(g.getId(), sessionId);
        List<MemberView> views = members.findByGroupIdOrderByJoinedAtAscIdAsc(g.getId()).stream()
                .map(m -> new MemberView(m.getDisplayName(), m.getId().equals(me.getId()), m.isSharingEnabled(), m.getJoinedAt()))
                .toList();
        return new MembersResponse(g.getId(), g.getName(), views);
    }

    /** Compteurs du jour courant du groupe uniquement : les jours expirés sont exclus même avant le nettoyage. */
    @Transactional(readOnly = true)
    public CountsResponse getCounts(String sessionId, String groupId) {
        Tassbi7GroupEntity g = requireActiveGroup(groupId);
        Tassbi7GroupMemberEntity me = requireMember(g.getId(), sessionId);
        String dayKey = clock.today(ZoneId.of(g.getTimezone())).toString();

        Map<Long, List<Tassbi7DailyCountEntity>> byMember = new HashMap<>();
        for (Tassbi7DailyCountEntity c : counts.findByGroupIdAndDayKey(g.getId(), dayKey)) {
            byMember.computeIfAbsent(c.getMemberId(), k -> new ArrayList<>()).add(c);
        }

        List<Tassbi7GroupMemberEntity> all = new ArrayList<>(members.findByGroupIdOrderByJoinedAtAscIdAsc(g.getId()));
        all.sort(Comparator.comparing((Tassbi7GroupMemberEntity m) -> !m.getId().equals(me.getId())));

        Map<String, Integer> collective = new TreeMap<>();
        int collectiveTotal = 0;
        List<MemberCounts> out = new ArrayList<>();
        for (Tassbi7GroupMemberEntity m : all) {
            boolean isMe = m.getId().equals(me.getId());
            List<DhikrCount> list = List.of();
            int total = 0;
            if (m.isSharingEnabled()) {
                list = byMember.getOrDefault(m.getId(), List.of()).stream()
                        .filter(c -> c.getCountValue() > 0)
                        .sorted(Comparator.comparing(Tassbi7DailyCountEntity::getDhikrId))
                        .map(c -> new DhikrCount(c.getDhikrId(), c.getCountValue()))
                        .toList();
                for (DhikrCount dc : list) {
                    total += dc.count();
                    collective.merge(dc.dhikrId(), dc.count(), Integer::sum);
                }
                collectiveTotal += total;
            }
            out.add(new MemberCounts(m.getDisplayName(), isMe, m.isSharingEnabled(), list, total));
        }
        List<DhikrCount> collectiveList = collective.entrySet().stream()
                .map(e -> new DhikrCount(e.getKey(), e.getValue()))
                .toList();
        return new CountsResponse(g.getId(), dayKey, g.getTimezone(), out, collectiveList, collectiveTotal);
    }

    // ------------------------------------------------------------------ synchronisation

    /**
     * Applique l'état du jour de l'appelant à TOUS les groupes où il a activé le partage.
     * <ul>
     *   <li>idempotent : une entrée n'écrase une valeur existante que si sa version est strictement plus récente ;</li>
     *   <li>transactionnel et sérialisé par membre (verrou de ligne) : pas de doublon sous concurrence ;</li>
     *   <li>refuse un jour expiré côté client (jamais de synchronisation d'une journée révolue).</li>
     * </ul>
     */
    @Transactional
    public SyncResponse sync(String sessionId, SyncRequest req) {
        Instant now = clock.now();
        ZoneId clientZone = resolveZone(req.timezone());
        String clientToday = clock.today(clientZone).toString();
        if (!clientToday.equals(req.dayKey())) {
            throw new Tassbi7Exception(HttpStatus.CONFLICT, "DAY_EXPIRED");
        }

        // Dédoublonnage des entrées : on garde la version la plus récente par dhikr.
        Map<String, CountEntry> entries = new LinkedHashMap<>();
        for (CountEntry e : req.entries()) {
            if (!Tassbi7Text.DHIKR_IDS.contains(e.dhikrId())) {
                throw Tassbi7Exception.badRequest("UNKNOWN_DHIKR");
            }
            if (e.count() > props.getMaxCountPerDhikr()) {
                throw Tassbi7Exception.badRequest("COUNT_OUT_OF_RANGE");
            }
            if (e.version() > now.toEpochMilli() + MAX_FUTURE_VERSION_SKEW_MS) {
                throw Tassbi7Exception.badRequest("VERSION_OUT_OF_RANGE");
            }
            entries.merge(e.dhikrId(), e, (a, b) -> a.version() >= b.version() ? a : b);
        }

        int groupsSynced = 0;
        int applied = 0;
        Set<String> changedGroups = new LinkedHashSet<>();
        for (Tassbi7GroupMemberEntity candidate : members.findBySessionIdAndSharingEnabledTrue(sessionId)) {
            Tassbi7GroupMemberEntity m = members.findByIdForUpdate(candidate.getId()).orElse(null);
            if (m == null || !m.isSharingEnabled()) {
                continue;
            }
            Tassbi7GroupEntity g = groups.findById(m.getGroupId()).orElse(null);
            if (g == null || !g.getExpiresAt().isAfter(now)) {
                continue;
            }
            String groupDay = clock.today(ZoneId.of(g.getTimezone())).toString();
            Map<String, Tassbi7DailyCountEntity> existing = new HashMap<>();
            for (Tassbi7DailyCountEntity c : counts.findByMemberIdAndDayKey(m.getId(), groupDay)) {
                existing.put(c.getDhikrId(), c);
            }
            int changed = 0;
            for (CountEntry e : entries.values()) {
                Tassbi7DailyCountEntity row = existing.get(e.dhikrId());
                if (row == null) {
                    if (e.count() == 0) {
                        continue;
                    }
                    row = new Tassbi7DailyCountEntity();
                    row.setGroupId(g.getId());
                    row.setMemberId(m.getId());
                    row.setDhikrId(e.dhikrId());
                    row.setDayKey(groupDay);
                } else if (e.version() <= row.getVersion()) {
                    continue; // doublon ou message en retard : on ignore
                }
                row.setCountValue(e.count());
                row.setVersion(e.version());
                row.setUpdatedAt(now);
                counts.save(row);
                changed++;
            }
            groupsSynced++;
            applied += changed;
            if (changed > 0) {
                touch(g, now);
                changedGroups.add(g.getId());
            }
        }
        notifier.groupsChanged(changedGroups);
        return new SyncResponse(req.dayKey(), groupsSynced, applied);
    }

    // ------------------------------------------------------------------ partage / sortie / suppression

    /** Activer ou masquer le partage. Masquer supprime immédiatement les compteurs partagés de ce groupe. */
    @Transactional
    public void setSharing(String sessionId, String groupId, SharingRequest req) {
        Tassbi7GroupEntity g = requireActiveGroup(groupId);
        Tassbi7GroupMemberEntity m = requireMember(g.getId(), sessionId);
        if (req.displayName() != null) {
            m.setDisplayName(Tassbi7Text.sanitize(req.displayName(), 24, m.getDisplayName()));
        }
        boolean enable = Boolean.TRUE.equals(req.sharingEnabled());
        if (!enable && m.isSharingEnabled()) {
            counts.deleteByMemberId(m.getId());
        }
        m.setSharingEnabled(enable);
        members.save(m);
        notifier.groupsChanged(List.of(g.getId()));
    }

    @Transactional
    public void leave(String sessionId, String groupId) {
        Tassbi7GroupMemberEntity m = members.findByGroupIdAndSessionId(groupId, sessionId)
                .orElseThrow(Tassbi7Exception::notFound);
        counts.deleteByMemberId(m.getId());
        members.delete(m);
        members.flush();
        if (members.countByGroupId(groupId) == 0) {
            groups.deleteByIds(List.of(groupId));
        } else {
            notifier.groupsChanged(List.of(groupId));
        }
    }

    /** Droit à l'effacement : supprime tous les compteurs partagés de l'appelant et coupe le partage partout. */
    @Transactional
    public int deleteMyCounts(String sessionId) {
        List<String> touched = new ArrayList<>();
        int n = 0;
        for (Tassbi7GroupMemberEntity m : members.findBySessionId(sessionId)) {
            n += counts.deleteByMemberId(m.getId());
            if (m.isSharingEnabled()) {
                m.setSharingEnabled(false);
                members.save(m);
            }
            touched.add(m.getGroupId());
        }
        notifier.groupsChanged(touched);
        return n;
    }

    // ------------------------------------------------------------------ nettoyage (appelé par le scheduler)

    public record PurgeResult(int expiredCounts, int expiredGroups) {
    }

    /**
     * Supprime les compteurs de jours révolus (par fuseau de groupe) puis les groupes inactifs.
     * Idempotent, limité aux tables TASSBI7, sans TRUNCATE.
     */
    @Transactional
    public PurgeResult purgeExpired() {
        Instant now = clock.now();
        int expiredCounts = 0;
        for (String tz : groups.findDistinctTimezones()) {
            ZoneId zone;
            try {
                zone = ZoneId.of(tz);
            } catch (DateTimeException ex) {
                continue;
            }
            expiredCounts += counts.deleteExpiredForTimezone(tz, clock.today(zone).toString());
        }
        List<String> expired = groups.findExpiredIds(now);
        if (!expired.isEmpty()) {
            counts.deleteByGroupIds(expired);
            members.deleteByGroupIds(expired);
            groups.deleteByIds(expired);
        }
        return new PurgeResult(expiredCounts, expired.size());
    }

    // ------------------------------------------------------------------ utilitaires

    private Tassbi7GroupEntity requireActiveGroup(String groupId) {
        Instant now = clock.now();
        return groups.findById(groupId)
                .filter(g -> g.getExpiresAt().isAfter(now))
                .orElseThrow(Tassbi7Exception::notFound);
    }

    private Tassbi7GroupMemberEntity requireMember(String groupId, String sessionId) {
        return members.findByGroupIdAndSessionId(groupId, sessionId).orElseThrow(Tassbi7Exception::notFound);
    }

    private void touch(Tassbi7GroupEntity g, Instant now) {
        Duration inactivity = Duration.ofDays(props.getGroupInactivityDays());
        if (g.getExpiresAt().isBefore(now.plus(inactivity).minus(Duration.ofHours(1)))) {
            g.setExpiresAt(now.plus(inactivity));
            groups.save(g);
        }
    }

    private Tassbi7GroupMemberEntity newMember(String groupId, String sessionId, String displayName, boolean sharing, Instant now) {
        Tassbi7GroupMemberEntity m = new Tassbi7GroupMemberEntity();
        m.setGroupId(groupId);
        m.setSessionId(sessionId);
        m.setDisplayName(Tassbi7Text.sanitize(displayName, 24, DEFAULT_MEMBER_NAME));
        m.setSharingEnabled(sharing);
        m.setJoinedAt(now);
        return m;
    }

    private ZoneId resolveZone(String requested) {
        String tz = requested == null || requested.isBlank() ? props.getDefaultTimezone() : requested.trim();
        if (!ZoneId.getAvailableZoneIds().contains(tz)) {
            throw Tassbi7Exception.badRequest("INVALID_TIMEZONE");
        }
        return ZoneId.of(tz);
    }

    private static GroupResponse toResponse(Tassbi7GroupEntity g, Tassbi7GroupMemberEntity m, String inviteToken) {
        return new GroupResponse(g.getId(), g.getName(), g.getTimezone(), m.isSharingEnabled(), m.getDisplayName(), inviteToken);
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RNG.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
