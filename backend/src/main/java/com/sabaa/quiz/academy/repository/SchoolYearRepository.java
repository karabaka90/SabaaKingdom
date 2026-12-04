package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.SchoolYearEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchoolYearRepository extends JpaRepository<SchoolYearEntity, Long> {

    List<SchoolYearEntity> findBySchoolIdOrderByLabelDesc(Long schoolId);

    Optional<SchoolYearEntity> findBySchoolIdAndActiveTrue(Long schoolId);

    long countBySchoolId(Long schoolId);
}
