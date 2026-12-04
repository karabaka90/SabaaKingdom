package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.StudentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentRepository extends JpaRepository<StudentEntity, Long> {

    List<StudentEntity> findBySchoolIdOrderByLastNameAscFirstNameAsc(Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);

    long countBySchoolId(Long schoolId);
}
