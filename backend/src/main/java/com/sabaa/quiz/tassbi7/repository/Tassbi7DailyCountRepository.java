package com.sabaa.quiz.tassbi7.repository;

import com.sabaa.quiz.tassbi7.entity.Tassbi7DailyCountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface Tassbi7DailyCountRepository extends JpaRepository<Tassbi7DailyCountEntity, Long> {

    List<Tassbi7DailyCountEntity> findByMemberIdAndDayKey(Long memberId, String dayKey);

    List<Tassbi7DailyCountEntity> findByGroupIdAndDayKey(String groupId, String dayKey);

    @Modifying
    @Query("delete from Tassbi7DailyCountEntity c where c.memberId = :memberId")
    int deleteByMemberId(@Param("memberId") Long memberId);

    @Modifying
    @Query("delete from Tassbi7DailyCountEntity c where c.groupId in :groupIds")
    int deleteByGroupIds(@Param("groupIds") List<String> groupIds);

    /**
     * Supprime uniquement les compteurs des groupes d'un fuseau dont le jour n'est plus {@code today}.
     * Idempotent ; ne touche aucune autre table.
     */
    @Modifying
    @Query("""
            delete from Tassbi7DailyCountEntity c
            where c.dayKey <> :today
              and c.groupId in (select g.id from Tassbi7GroupEntity g where g.timezone = :timezone)
            """)
    int deleteExpiredForTimezone(@Param("timezone") String timezone, @Param("today") String today);
}
