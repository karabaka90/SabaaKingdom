package com.sabaa.quiz.academy.dto;

import com.sabaa.quiz.academy.AcademyDayOfWeek;
import com.sabaa.quiz.academy.AcademyRole;
import com.sabaa.quiz.academy.AttendanceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AcademyDtos {

    private AcademyDtos() {
    }

    public record AcademyTenantView(
            long schoolId,
            String schoolName,
            AcademyRole role,
            boolean canManageSettings,
            Long teacherId,
            List<Long> assignedClassIds
    ) {
    }

    public record AcademyDashboardView(
            long schoolId,
            String schoolName,
            String activeSchoolYear,
            int studentCount,
            int teacherCount,
            int classCount,
            int familyCount,
            int schoolYearCount,
            int levelCount,
            int subjectCount,
            int memberCount,
            int homeworkCount,
            int timetableSlotCount,
            int attendancePresentToday,
            int attendanceTotalToday
    ) {
    }

    public record SchoolYearView(
            long id,
            String label,
            String startDate,
            String endDate,
            boolean active
    ) {
    }

    public record SchoolLevelView(
            long id,
            String name,
            int sortOrder,
            boolean active
    ) {
    }

    public record SchoolSubjectView(
            long id,
            String name,
            int sortOrder,
            boolean active
    ) {
    }

    public record AcademySettingsView(
            List<SchoolYearView> schoolYears,
            List<SchoolLevelView> levels,
            List<SchoolSubjectView> subjects
    ) {
    }

    public record CreateSchoolYearRequest(
            @NotBlank @Size(max = 32) String label,
            @Size(max = 16) String startDate,
            @Size(max = 16) String endDate,
            boolean active
    ) {
    }

    public record UpdateSchoolYearRequest(
            @NotBlank @Size(max = 32) String label,
            @Size(max = 16) String startDate,
            @Size(max = 16) String endDate,
            boolean active
    ) {
    }

    public record CreateSchoolLevelRequest(
            @NotBlank @Size(max = 120) String name,
            int sortOrder,
            boolean active
    ) {
    }

    public record UpdateSchoolLevelRequest(
            @NotBlank @Size(max = 120) String name,
            int sortOrder,
            boolean active
    ) {
    }

    public record CreateSchoolSubjectRequest(
            @NotBlank @Size(max = 120) String name,
            int sortOrder,
            boolean active
    ) {
    }

    public record UpdateSchoolSubjectRequest(
            @NotBlank @Size(max = 120) String name,
            int sortOrder,
            boolean active
    ) {
    }

    public record FamilyView(
            long id,
            String name,
            String contactPhone,
            String contactEmail,
            boolean active,
            int studentCount
    ) {
    }

    public record TeacherView(
            long id,
            String firstName,
            String lastName,
            String email,
            String phone,
            boolean active,
            boolean hasLogin,
            String loginEmail
    ) {
    }

    public record SchoolClassView(
            long id,
            String name,
            long schoolYearId,
            String schoolYearLabel,
            long levelId,
            String levelName,
            Long teacherId,
            String teacherName,
            int capacity,
            int studentCount,
            boolean active
    ) {
    }

    public record StudentView(
            long id,
            String firstName,
            String lastName,
            long familyId,
            String familyName,
            Long schoolClassId,
            String schoolClassName,
            Long levelId,
            String levelName,
            String birthDate,
            boolean active
    ) {
    }

    public record AcademyPeopleView(
            List<FamilyView> families,
            List<TeacherView> teachers,
            List<SchoolClassView> classes,
            List<StudentView> students,
            List<SchoolSubjectView> subjects
    ) {
    }

    public record CreateFamilyRequest(
            @NotBlank @Size(max = 160) String name,
            @Size(max = 32) String contactPhone,
            @Size(max = 320) String contactEmail
    ) {
    }

    public record CreateTeacherRequest(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @Size(max = 320) String email,
            @Size(max = 32) String phone
    ) {
    }

    public record CreateSchoolClassRequest(
            @NotBlank @Size(max = 120) String name,
            long levelId,
            Long teacherId,
            int capacity
    ) {
    }

    public record CreateStudentRequest(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            long familyId,
            Long schoolClassId,
            Long levelId,
            @Size(max = 16) String birthDate
    ) {
    }

    public record AcademyDemoInfoView(
            String schoolName,
            String email,
            String passwordHint
    ) {
    }

    public record AttendanceRecordView(
            long id,
            long studentId,
            String studentName,
            long schoolClassId,
            String schoolClassName,
            String attendanceDate,
            AttendanceStatus status,
            String note
    ) {
    }

    public record AttendanceSheetView(
            String attendanceDate,
            Long schoolClassId,
            String schoolClassName,
            List<AttendanceRecordView> records
    ) {
    }

    public record AttendanceEntryRequest(
            long studentId,
            AttendanceStatus status,
            @Size(max = 255) String note
    ) {
    }

    public record SaveAttendanceRequest(
            @NotBlank @Size(max = 16) String attendanceDate,
            Long schoolClassId,
            @jakarta.validation.Valid List<AttendanceEntryRequest> entries
    ) {
    }

    public record TimetableSlotView(
            long id,
            long schoolClassId,
            String schoolClassName,
            long subjectId,
            String subjectName,
            Long teacherId,
            String teacherName,
            AcademyDayOfWeek dayOfWeek,
            String startTime,
            String endTime,
            String room,
            boolean active
    ) {
    }

    public record CreateTimetableSlotRequest(
            long schoolClassId,
            long subjectId,
            Long teacherId,
            AcademyDayOfWeek dayOfWeek,
            @NotBlank @Size(max = 8) String startTime,
            @NotBlank @Size(max = 8) String endTime,
            @Size(max = 80) String room
    ) {
    }

    public record HomeworkView(
            long id,
            long schoolClassId,
            String schoolClassName,
            long subjectId,
            String subjectName,
            String title,
            String description,
            String dueDate,
            boolean active
    ) {
    }

    public record CreateHomeworkRequest(
            long schoolClassId,
            long subjectId,
            @NotBlank @Size(max = 160) String title,
            @Size(max = 2000) String description,
            @Size(max = 16) String dueDate
    ) {
    }

    public record ProvisionTeacherAccountRequest(
            @NotBlank @Size(max = 320) String email,
            @NotBlank @Size(min = 8, max = 120) String password
    ) {
    }

    public record StudentGradeView(
            long id,
            long studentId,
            String studentName,
            long schoolClassId,
            String schoolClassName,
            long subjectId,
            String subjectName,
            String title,
            double score,
            double maxScore,
            String comment,
            String gradeDate
    ) {
    }

    public record CreateStudentGradeRequest(
            long studentId,
            long schoolClassId,
            long subjectId,
            @NotBlank @Size(max = 120) String title,
            double score,
            double maxScore,
            @Size(max = 255) String comment,
            @Size(max = 16) String gradeDate
    ) {
    }

    public record AcademyOperationsView(
            AttendanceSheetView attendance,
            List<TimetableSlotView> timetable,
            List<HomeworkView> homework
    ) {
    }
}
