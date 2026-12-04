package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.TimetableSlotEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlotEntity, Long> {

    List<TimetableSlotEntity> findBySchoolIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(Long schoolId);

    List<TimetableSlotEntity> findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
            Long schoolId,
            Long schoolClassId
    );

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
