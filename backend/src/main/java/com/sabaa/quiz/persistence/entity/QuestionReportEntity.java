package com.sabaa.quiz.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

@Entity
@Table(
        name = "question_reports",
        indexes = @Index(name = "idx_qreport_question_created", columnList = "question_id,created_at")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(
            name = "question_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_question_report_generated_question")
    )
    @OnDelete(action = OnDeleteAction.CASCADE)
    private GeneratedQuestionEntity question;

    @Column(name = "report_text", nullable = false, length = 4000)
    private String reportText;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "reporter_email", nullable = false, length = 320)
    private String reporterEmail;

    @Column(name = "read_by_admin", nullable = false)
    @Builder.Default
    private boolean readByAdmin = false;
}
