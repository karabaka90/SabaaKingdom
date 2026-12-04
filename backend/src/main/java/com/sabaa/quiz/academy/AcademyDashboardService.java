package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.SchoolEntity;
import com.sabaa.quiz.academy.entity.StudentEntity;
import com.sabaa.quiz.academy.repository.AttendanceRecordRepository;
import com.sabaa.quiz.academy.repository.FamilyRepository;
import com.sabaa.quiz.academy.repository.HomeworkAssignmentRepository;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.SchoolLevelRepository;
import com.sabaa.quiz.academy.repository.SchoolMemberRepository;
import com.sabaa.quiz.academy.repository.SchoolSubjectRepository;
import com.sabaa.quiz.academy.repository.SchoolYearRepository;
import com.sabaa.quiz.academy.repository.StudentRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import com.sabaa.quiz.academy.repository.TimetableSlotRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class AcademyDashboardService {

    private final AcademyScopeService scopeService;
    private final SchoolYearRepository schoolYearRepository;
    private final SchoolLevelRepository schoolLevelRepository;
    private final SchoolSubjectRepository schoolSubjectRepository;
    private final SchoolMemberRepository schoolMemberRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final FamilyRepository familyRepository;
    private final HomeworkAssignmentRepository homeworkAssignmentRepository;
    private final TimetableSlotRepository timetableSlotRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;

    public AcademyDashboardService(
            AcademyScopeService scopeService,
            SchoolYearRepository schoolYearRepository,
            SchoolLevelRepository schoolLevelRepository,
            SchoolSubjectRepository schoolSubjectRepository,
            SchoolMemberRepository schoolMemberRepository,
            StudentRepository studentRepository,
            TeacherRepository teacherRepository,
            SchoolClassRepository schoolClassRepository,
            FamilyRepository familyRepository,
            HomeworkAssignmentRepository homeworkAssignmentRepository,
            TimetableSlotRepository timetableSlotRepository,
            AttendanceRecordRepository attendanceRecordRepository
    ) {
        this.scopeService = scopeService;
        this.schoolYearRepository = schoolYearRepository;
        this.schoolLevelRepository = schoolLevelRepository;
        this.schoolSubjectRepository = schoolSubjectRepository;
        this.schoolMemberRepository = schoolMemberRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.schoolClassRepository = schoolClassRepository;
        this.familyRepository = familyRepository;
        this.homeworkAssignmentRepository = homeworkAssignmentRepository;
        this.timetableSlotRepository = timetableSlotRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
    }

    public AcademyDtos.AcademyDashboardView buildDashboard(AcademyTenantContext tenant) {
        SchoolEntity school = tenant.school();
        long schoolId = school.getId();
        String activeYear = schoolYearRepository.findBySchoolIdAndActiveTrue(schoolId)
                .map(y -> y.getLabel())
                .orElse(null);

        String today = LocalDate.now().toString();
        if (tenant.isTeacher() && !tenant.canManageSettings()) {
            List<Long> classIds = tenant.assignedClassIds() != null ? tenant.assignedClassIds() : List.of();
            int studentCount = scopeService.visibleStudents(tenant, null).size();
            int classCount = scopeService.visibleClasses(tenant).size();
            int homeworkCount = classIds.isEmpty() ? 0 : (int) classIds.stream()
                    .mapToLong(cid -> homeworkAssignmentRepository
                            .findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDueDateAsc(schoolId, cid).size())
                    .sum();
            int timetableSlotCount = classIds.isEmpty() ? 0 : (int) classIds.stream()
                    .mapToLong(cid -> timetableSlotRepository
                            .findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(schoolId, cid).size())
                    .sum();
            long attendanceTotal = classIds.isEmpty() ? 0 : classIds.stream()
                    .mapToLong(cid -> attendanceRecordRepository
                            .findBySchoolIdAndSchoolClassIdAndAttendanceDate(schoolId, cid, today).size())
                    .sum();
            long attendancePresent = classIds.isEmpty() ? 0 : classIds.stream()
                    .flatMap(cid -> attendanceRecordRepository
                            .findBySchoolIdAndSchoolClassIdAndAttendanceDate(schoolId, cid, today).stream())
                    .filter(r -> r.getStatus() == AttendanceStatus.PRESENT || r.getStatus() == AttendanceStatus.LATE)
                    .count();

            return new AcademyDtos.AcademyDashboardView(
                    schoolId,
                    school.getName(),
                    activeYear,
                    studentCount,
                    0,
                    classCount,
                    0,
                    0,
                    0,
                    0,
                    0,
                    homeworkCount,
                    timetableSlotCount,
                    (int) attendancePresent,
                    (int) attendanceTotal
            );
        }

        long attendanceTotal = attendanceRecordRepository.countBySchoolIdAndAttendanceDate(schoolId, today);
        long attendancePresent = attendanceRecordRepository.countBySchoolIdAndAttendanceDateAndStatus(
                schoolId, today, AttendanceStatus.PRESENT)
                + attendanceRecordRepository.countBySchoolIdAndAttendanceDateAndStatus(
                schoolId, today, AttendanceStatus.LATE);

        return new AcademyDtos.AcademyDashboardView(
                schoolId,
                school.getName(),
                activeYear,
                (int) studentRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) teacherRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) schoolClassRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) familyRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) schoolYearRepository.countBySchoolId(schoolId),
                (int) schoolLevelRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) schoolSubjectRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) schoolMemberRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) homeworkAssignmentRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) timetableSlotRepository.countBySchoolIdAndActiveTrue(schoolId),
                (int) attendancePresent,
                (int) attendanceTotal
        );
    }
}
