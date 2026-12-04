package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.TeacherEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TeacherRepository extends JpaRepository<TeacherEntity, Long> {

    List<TeacherEntity> findBySchoolIdOrderByLastNameAscFirstNameAsc(Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);

    Optional<TeacherEntity> findByAppUserId(Long appUserId);

    Optional<TeacherEntity> findBySchoolIdAndId(Long schoolId, Long id);
}
