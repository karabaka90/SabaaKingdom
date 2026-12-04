package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.SchoolEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SchoolRepository extends JpaRepository<SchoolEntity, Long> {

    Optional<SchoolEntity> findByOwnerUserId(Long ownerUserId);

    Optional<SchoolEntity> findByNameIgnoreCase(String name);
}
