package com.sabaa.quiz.academy.repository;

import com.sabaa.quiz.academy.entity.AttendanceRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecordEntity, Long> {

    List<AttendanceRecordEntity> findBySchoolIdAndAttendanceDateOrderByStudentLastNameAscStudentFirstNameAsc(
            Long schoolId,
            String attendanceDate
    );

    List<AttendanceRecordEntity> findBySchoolIdAndSchoolClassIdAndAttendanceDate(
            Long schoolId,
            Long schoolClassId,
            String attendanceDate
    );

    Optional<AttendanceRecordEntity> findByStudentIdAndAttendanceDate(Long studentId, String attendanceDate);

    long countBySchoolIdAndAttendanceDate(Long schoolId, String attendanceDate);

    long countBySchoolIdAndAttendanceDateAndStatus(
            Long schoolId,
            String attendanceDate,
            com.sabaa.quiz.academy.AttendanceStatus status
    );
}
