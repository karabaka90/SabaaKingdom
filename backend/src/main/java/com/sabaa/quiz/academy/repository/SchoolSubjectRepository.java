package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.SchoolSubjectEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SchoolSubjectRepository extends JpaRepository<SchoolSubjectEntity, Long> {

    List<SchoolSubjectEntity> findBySchoolIdOrderBySortOrderAscNameAsc(Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
