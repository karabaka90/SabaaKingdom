package com.sabaa.quiz.tassbi7.repository;

import com.sabaa.quiz.tassbi7.entity.Tassbi7GroupMemberEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface Tassbi7GroupMemberRepository extends JpaRepository<Tassbi7GroupMemberEntity, Long> {

    Optional<Tassbi7GroupMemberEntity> findByGroupIdAndSessionId(String groupId, String sessionId);

    boolean existsByGroupIdAndSessionId(String groupId, String sessionId);

    List<Tassbi7GroupMemberEntity> findByGroupIdOrderByJoinedAtAscIdAsc(String groupId);

    List<Tassbi7GroupMemberEntity> findBySessionId(String sessionId);

    List<Tassbi7GroupMemberEntity> findBySessionIdAndSharingEnabledTrue(String sessionId);

    long countByGroupId(String groupId);

    long countBySessionId(String sessionId);

    /** Verrou pessimiste : sérialise les synchronisations concurrentes d'un même membre (pas de course à l'insertion). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Tassbi7GroupMemberEntity m where m.id = :id")
    Optional<Tassbi7GroupMemberEntity> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query("delete from Tassbi7GroupMemberEntity m where m.groupId in :groupIds")
    int deleteByGroupIds(@Param("groupIds") List<String> groupIds);
}
