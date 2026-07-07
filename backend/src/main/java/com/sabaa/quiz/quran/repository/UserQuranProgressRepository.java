package com.sabaa.quiz.quran.repository;

import com.sabaa.quiz.quran.entity.UserQuranProgressEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserQuranProgressRepository extends JpaRepository<UserQuranProgressEntity, Long> {

    Optional<UserQuranProgressEntity> findByUser_Id(Long userId);
}
