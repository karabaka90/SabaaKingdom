package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.SchoolLevelEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolLevelRepository extends JpaRepository<SchoolLevelEntity, Long> {

    List<SchoolLevelEntity> findBySchoolIdOrderBySortOrderAscNameAsc(Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
