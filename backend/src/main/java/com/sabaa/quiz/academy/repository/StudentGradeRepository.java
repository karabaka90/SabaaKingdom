package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.StudentGradeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentGradeRepository extends JpaRepository<StudentGradeEntity, Long> {

    List<StudentGradeEntity> findBySchoolIdOrderByGradeDateDescCreatedAtDesc(Long schoolId);

    List<StudentGradeEntity> findBySchoolIdAndSchoolClassIdOrderByGradeDateDesc(Long schoolId, Long schoolClassId);

    List<StudentGradeEntity> findBySchoolIdAndSchoolClassIdInOrderByGradeDateDesc(
            Long schoolId,
            List<Long> schoolClassIds
    );
}
