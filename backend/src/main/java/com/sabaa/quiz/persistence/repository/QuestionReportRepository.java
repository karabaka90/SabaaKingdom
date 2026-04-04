package com.sabaa.quiz.persistence.repository;

import com.sabaa.quiz.persistence.entity.QuestionReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionReportRepository extends JpaRepository<QuestionReportEntity, Long> {

    List<QuestionReportEntity> findByQuestion_IdOrderByCreatedAtDesc(Long questionId);

    void deleteByQuestion_Id(Long questionId);

    long countByReadByAdminFalse();
}
