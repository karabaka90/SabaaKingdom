package com.sabaa.quiz.tassbi7.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** Contrats d'API TASSBI7. Aucun identifiant de membre ou de session n'est accepté ni exposé. */
public final class Tassbi7Dtos {

    private Tassbi7Dtos() {
    }

    // ---- Requêtes ----

    public record CreateGroupRequest(
            @Size(max = 60) String name,
            @Size(max = 40) String displayName,
            @Size(max = 64) String timezone,
            Boolean sharingEnabled
    ) {
    }

    public record JoinGroupRequest(
            @NotBlank @Size(min = 20, max = 128) @Pattern(regexp = "^[A-Za-z0-9_-]+$") String inviteToken,
            @Size(max = 40) String displayName,
            Boolean sharingEnabled
    ) {
    }

    public record SharingRequest(
            @NotNull Boolean sharingEnabled,
            @Size(max = 40) String displayName
    ) {
    }

    public record CountEntry(
            @NotBlank @Size(max = 40) @Pattern(regexp = "^[a-z0-9-]+$") String dhikrId,
            @Min(0) @Max(1_000_000) int count,
            @Min(1) long version
    ) {
    }

    public record SyncRequest(
            @NotBlank @Size(max = 64) String timezone,
            @NotBlank @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$") String dayKey,
            @NotNull @Size(max = 40) List<@Valid CountEntry> entries
    ) {
    }

    // ---- Réponses ----

    public record SessionResponse(Instant expiresAt) {
    }

    public record GroupResponse(
            String groupId,
            String name,
            String timezone,
            boolean sharingEnabled,
            String displayName,
            /** Présent uniquement à la création (le token n'est stocké que haché côté serveur). */
            String inviteToken
    ) {
    }

    public record MemberView(String displayName, boolean me, boolean sharingEnabled, Instant joinedAt) {
    }

    public record MembersResponse(String groupId, String name, List<MemberView> members) {
    }

    public record DhikrCount(String dhikrId, int count) {
    }

    public record MemberCounts(String displayName, boolean me, boolean sharingEnabled, List<DhikrCount> counts, int total) {
    }

    public record CountsResponse(
            String groupId,
            String dayKey,
            String timezone,
            List<MemberCounts> members,
            List<DhikrCount> collective,
            int collectiveTotal
    ) {
    }

    public record SyncResponse(String dayKey, int groupsSynced, int entriesApplied) {
    }
}
