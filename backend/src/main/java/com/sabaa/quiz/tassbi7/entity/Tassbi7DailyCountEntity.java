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

/**
 * Compteur partagé du jour (un seul état par membre, dhikr et jour : pas d'historique).
 * {@code version} est l'horodatage client (ms) de la dernière modification : une synchronisation n'écrase
 * jamais une valeur plus récente (idempotence, réordonnancement, reconnexions).
 */
@Entity
@Table(
        name = "tassbi7_daily_count",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_tassbi7_count_member_dhikr_day",
                columnNames = {"member_id", "dhikr_id", "day_key"}
        ),
        indexes = @Index(name = "idx_tassbi7_count_group_day", columnList = "group_id, day_key")
)
@Getter
@Setter
@NoArgsConstructor
public class Tassbi7DailyCountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", length = 36, nullable = false)
    private String groupId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "dhikr_id", length = 40, nullable = false)
    private String dhikrId;

    /** Jour au format yyyy-MM-dd dans le fuseau du groupe. */
    @Column(name = "day_key", length = 10, nullable = false)
    private String dayKey;

    /** « COUNT » est un mot réservé SQL : la colonne s'appelle count_value. */
    @Column(name = "count_value", nullable = false)
    private int countValue;

    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
