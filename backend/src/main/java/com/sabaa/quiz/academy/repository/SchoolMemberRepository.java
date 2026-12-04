package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.SchoolMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SchoolMemberRepository extends JpaRepository<SchoolMemberEntity, Long> {

    Optional<SchoolMemberEntity> findBySchoolIdAndUserIdAndActiveTrue(Long schoolId, Long userId);

    Optional<SchoolMemberEntity> findByUserIdAndActiveTrue(Long userId);

    List<SchoolMemberEntity> findBySchoolIdAndActiveTrue(Long schoolId);

    long countBySchoolIdAndActiveTrue(Long schoolId);
}
