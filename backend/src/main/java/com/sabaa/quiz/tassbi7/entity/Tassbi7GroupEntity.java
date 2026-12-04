package com.sabaa.quiz.tassbi7.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Groupe privé d'amis. Le token d'invitation n'est jamais stocké en clair (SHA-256). */
@Entity
@Table(
        name = "tassbi7_group",
        uniqueConstraints = @UniqueConstraint(name = "uq_tassbi7_group_invite", columnNames = "invite_token_hash"),
        indexes = @Index(name = "idx_tassbi7_group_expires", columnList = "expires_at")
)
@Getter
@Setter
@NoArgsConstructor
public class Tassbi7GroupEntity {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "name", length = 60, nullable = false)
    private String name;

    @Column(name = "invite_token_hash", length = 64, nullable = false)
    private String inviteTokenHash;

    @Column(name = "timezone", length = 64, nullable = false)
    private String timezone;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
}
