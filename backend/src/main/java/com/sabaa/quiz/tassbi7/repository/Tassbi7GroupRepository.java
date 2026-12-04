package com.sabaa.quiz.tassbi7.repository;

import com.sabaa.quiz.tassbi7.entity.Tassbi7GroupEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface Tassbi7GroupRepository extends JpaRepository<Tassbi7GroupEntity, String> {

    Optional<Tassbi7GroupEntity> findByInviteTokenHash(String inviteTokenHash);

    @Query("select g.id from Tassbi7GroupEntity g where g.expiresAt < :now")
    List<String> findExpiredIds(@Param("now") Instant now);

    @Query("select distinct g.timezone from Tassbi7GroupEntity g")
    List<String> findDistinctTimezones();

    @Modifying
    @Query("delete from Tassbi7GroupEntity g where g.id in :ids")
    int deleteByIds(@Param("ids") List<String> ids);
}
