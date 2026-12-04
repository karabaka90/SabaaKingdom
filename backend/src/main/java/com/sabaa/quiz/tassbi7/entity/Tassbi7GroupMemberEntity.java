package com.sabaa.quiz.tassbi7.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Membre d'un groupe, identifié uniquement par l'identifiant de session anonyme (jamais fourni par le client). */
@Entity
@Table(
        name = "tassbi7_group_member",
        uniqueConstraints = @UniqueConstraint(name = "uq_tassbi7_member_group_session", columnNames = {"group_id", "session_id"}),
        indexes = {
                @Index(name = "idx_tassbi7_member_session", columnList = "session_id"),
                @Index(name = "idx_tassbi7_member_group", columnList = "group_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class Tassbi7GroupMemberEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", length = 36, nullable = false)
    private String groupId;

    @Column(name = "session_id", length = 64, nullable = false)
    private String sessionId;

    @Column(name = "display_name", length = 40, nullable = false)
    private String displayName;

    @Column(name = "sharing_enabled", nullable = false)
    private boolean sharingEnabled;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;
}
