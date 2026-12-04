package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.HomeworkAssignmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HomeworkAssignmentRepository extends JpaRepository<HomeworkAssignmentEntity, Long> {

    List<HomeworkAssignmentEntity> findBySchoolIdAndActiveTrueOrderByDueDateAscCreatedAtDesc(Long schoolId);

    List<HomeworkAssignmentEntity> findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDueDateAsc(
            Long schoolId,
            Long schoolClassId
    );

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
