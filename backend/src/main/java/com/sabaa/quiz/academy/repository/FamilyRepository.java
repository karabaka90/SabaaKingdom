package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.FamilyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FamilyRepository extends JpaRepository<FamilyEntity, Long> {

    List<FamilyEntity> findBySchoolIdOrderByNameAsc(Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
