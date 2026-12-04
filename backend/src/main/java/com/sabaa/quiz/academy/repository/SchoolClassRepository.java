package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.SchoolClassEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolClassRepository extends JpaRepository<SchoolClassEntity, Long> {

    List<SchoolClassEntity> findBySchoolIdOrderByNameAsc(Long schoolId);

    List<SchoolClassEntity> findBySchoolIdAndTeacherIdAndActiveTrue(Long schoolId, Long teacherId);

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
