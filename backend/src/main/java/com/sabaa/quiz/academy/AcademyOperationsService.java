package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.AttendanceRecordEntity;
import com.sabaa.quiz.academy.entity.HomeworkAssignmentEntity;
import com.sabaa.quiz.academy.entity.SchoolClassEntity;
import com.sabaa.quiz.academy.entity.SchoolSubjectEntity;
import com.sabaa.quiz.academy.entity.StudentEntity;
import com.sabaa.quiz.academy.entity.TeacherEntity;
import com.sabaa.quiz.academy.entity.TimetableSlotEntity;
import com.sabaa.quiz.academy.repository.AttendanceRecordRepository;
import com.sabaa.quiz.academy.repository.HomeworkAssignmentRepository;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.SchoolSubjectRepository;
import com.sabaa.quiz.academy.repository.StudentRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import com.sabaa.quiz.academy.repository.TimetableSlotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class AcademyOperationsService {

    private final AttendanceRecordRepository attendanceRecordRepository;
    private final TimetableSlotRepository timetableSlotRepository;
    private final HomeworkAssignmentRepository homeworkAssignmentRepository;
    private final StudentRepository studentRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final SchoolSubjectRepository schoolSubjectRepository;
    private final TeacherRepository teacherRepository;
    private final AcademyScopeService scopeService;

    public AcademyOperationsService(
            AttendanceRecordRepository attendanceRecordRepository,
            TimetableSlotRepository timetableSlotRepository,
            HomeworkAssignmentRepository homeworkAssignmentRepository,
            StudentRepository studentRepository,
            SchoolClassRepository schoolClassRepository,
            SchoolSubjectRepository schoolSubjectRepository,
            TeacherRepository teacherRepository,
            AcademyScopeService scopeService
    ) {
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.timetableSlotRepository = timetableSlotRepository;
        this.homeworkAssignmentRepository = homeworkAssignmentRepository;
        this.studentRepository = studentRepository;
        this.schoolClassRepository = schoolClassRepository;
        this.schoolSubjectRepository = schoolSubjectRepository;
        this.teacherRepository = teacherRepository;
        this.scopeService = scopeService;
    }

    @Transactional(readOnly = true)
    public AcademyDtos.AcademyOperationsView loadOperations(
            AcademyTenantContext tenant,
            String date,
            Long schoolClassId
    ) {
        String attendanceDate = normalizeDate(date);
        return new AcademyDtos.AcademyOperationsView(
                loadAttendanceSheet(tenant, attendanceDate, schoolClassId),
                loadTimetable(tenant, schoolClassId),
                loadHomework(tenant, schoolClassId)
        );
    }

    @Transactional(readOnly = true)
    public AcademyDtos.AttendanceSheetView loadAttendanceSheet(
            AcademyTenantContext tenant,
            String date,
            Long schoolClassId
    ) {
        String attendanceDate = normalizeDate(date);
        long schoolId = tenant.school().getId();
        if (schoolClassId != null) {
            scopeService.requireClassAccess(tenant, schoolClassId);
        }
        List<AttendanceRecordEntity> records;
        if (schoolClassId != null) {
            records = attendanceRecordRepository.findBySchoolIdAndSchoolClassIdAndAttendanceDate(
                    schoolId, schoolClassId, attendanceDate);
        } else if (tenant.canManageSettings()) {
            records = attendanceRecordRepository.findBySchoolIdAndAttendanceDateOrderByStudentLastNameAscStudentFirstNameAsc(
                    schoolId, attendanceDate);
        } else {
            List<Long> classIds = tenant.assignedClassIds();
            records = classIds.isEmpty() ? List.of() : classIds.stream()
                    .flatMap(cid -> attendanceRecordRepository
                            .findBySchoolIdAndSchoolClassIdAndAttendanceDate(schoolId, cid, attendanceDate).stream())
                    .toList();
        }

        String className = null;
        if (schoolClassId != null) {
            className = schoolClassRepository.findById(schoolClassId)
                    .filter(c -> c.getSchool().getId().equals(schoolId))
                    .map(SchoolClassEntity::getName)
                    .orElse(null);
        }

        return new AcademyDtos.AttendanceSheetView(
                attendanceDate,
                schoolClassId,
                className,
                records.stream().map(this::toAttendanceView).toList()
        );
    }

    @Transactional
    public AcademyDtos.AttendanceSheetView saveAttendance(
            AcademyTenantContext tenant,
            AcademyDtos.SaveAttendanceRequest request
    ) {
        String attendanceDate = normalizeDate(request.attendanceDate());
        long schoolId = tenant.school().getId();
        SchoolClassEntity schoolClass = null;
        if (request.schoolClassId() != null) {
            schoolClass = requireClass(tenant, request.schoolClassId());
        }

        List<AcademyDtos.AttendanceRecordView> saved = new ArrayList<>();
        for (AcademyDtos.AttendanceEntryRequest entry : request.entries()) {
            StudentEntity student = requireStudent(tenant, entry.studentId());
            scopeService.requireStudentAccess(tenant, student);
            AttendanceRecordEntity record = attendanceRecordRepository
                    .findByStudentIdAndAttendanceDate(student.getId(), attendanceDate)
                    .orElse(AttendanceRecordEntity.builder()
                            .school(tenant.school())
                            .student(student)
                            .schoolClass(student.getSchoolClass())
                            .attendanceDate(attendanceDate)
                            .createdAt(Instant.now())
                            .build());
            record.setStatus(entry.status());
            record.setNote(trimOrNull(entry.note()));
            if (record.getSchoolClass() == null && student.getSchoolClass() != null) {
                record.setSchoolClass(student.getSchoolClass());
            }
            saved.add(toAttendanceView(attendanceRecordRepository.save(record)));
        }
        saved.sort(Comparator.comparing(AcademyDtos.AttendanceRecordView::studentName));

        return new AcademyDtos.AttendanceSheetView(
                attendanceDate,
                request.schoolClassId(),
                schoolClass != null ? schoolClass.getName() : null,
                saved
        );
    }

    @Transactional
    public AcademyDtos.TimetableSlotView createTimetableSlot(
            AcademyTenantContext tenant,
            AcademyDtos.CreateTimetableSlotRequest request
    ) {
        SchoolClassEntity schoolClass = requireClass(tenant, request.schoolClassId());
        SchoolSubjectEntity subject = requireSubject(tenant, request.subjectId());
        TeacherEntity teacher = null;
        if (request.teacherId() != null) {
            teacher = requireTeacher(tenant, request.teacherId());
        }
        TimetableSlotEntity entity = TimetableSlotEntity.builder()
                .school(tenant.school())
                .schoolClass(schoolClass)
                .subject(subject)
                .teacher(teacher)
                .dayOfWeek(request.dayOfWeek())
                .startTime(request.startTime().trim())
                .endTime(request.endTime().trim())
                .room(trimOrNull(request.room()))
                .active(true)
                .createdAt(Instant.now())
                .build();
        return toTimetableView(timetableSlotRepository.save(entity));
    }

    @Transactional
    public void deleteTimetableSlot(AcademyTenantContext tenant, long slotId) {
        TimetableSlotEntity entity = timetableSlotRepository.findById(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Créneau introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        timetableSlotRepository.delete(entity);
    }

    @Transactional
    public AcademyDtos.HomeworkView createHomework(
            AcademyTenantContext tenant,
            AcademyDtos.CreateHomeworkRequest request
    ) {
        SchoolClassEntity schoolClass = requireClass(tenant, request.schoolClassId());
        SchoolSubjectEntity subject = requireSubject(tenant, request.subjectId());
        HomeworkAssignmentEntity entity = HomeworkAssignmentEntity.builder()
                .school(tenant.school())
                .schoolClass(schoolClass)
                .subject(subject)
                .title(request.title().trim())
                .description(trimOrNull(request.description()))
                .dueDate(trimOrNull(request.dueDate()))
                .active(true)
                .createdAt(Instant.now())
                .build();
        return toHomeworkView(homeworkAssignmentRepository.save(entity));
    }

    @Transactional
    public void deleteHomework(AcademyTenantContext tenant, long homeworkId) {
        HomeworkAssignmentEntity entity = homeworkAssignmentRepository.findById(homeworkId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Devoir introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        scopeService.requireClassAccess(tenant, entity.getSchoolClass().getId());
        homeworkAssignmentRepository.delete(entity);
    }

    private List<AcademyDtos.TimetableSlotView> loadTimetable(AcademyTenantContext tenant, Long schoolClassId) {
        long schoolId = tenant.school().getId();
        List<TimetableSlotEntity> slots;
        if (tenant.canManageSettings()) {
            slots = schoolClassId != null
                    ? timetableSlotRepository.findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
                    schoolId, schoolClassId)
                    : timetableSlotRepository.findBySchoolIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(schoolId);
        } else {
            List<Long> classIds = tenant.effectiveClassFilter(schoolClassId);
            slots = classIds.isEmpty() ? List.of() : classIds.stream()
                    .flatMap(cid -> timetableSlotRepository
                            .findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(schoolId, cid).stream())
                    .toList();
        }
        return slots.stream().map(this::toTimetableView).toList();
    }

    private List<AcademyDtos.HomeworkView> loadHomework(AcademyTenantContext tenant, Long schoolClassId) {
        long schoolId = tenant.school().getId();
        List<HomeworkAssignmentEntity> items;
        if (tenant.canManageSettings()) {
            items = schoolClassId != null
                    ? homeworkAssignmentRepository.findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDueDateAsc(
                    schoolId, schoolClassId)
                    : homeworkAssignmentRepository.findBySchoolIdAndActiveTrueOrderByDueDateAscCreatedAtDesc(schoolId);
        } else {
            List<Long> classIds = tenant.effectiveClassFilter(schoolClassId);
            items = classIds.isEmpty() ? List.of() : classIds.stream()
                    .flatMap(cid -> homeworkAssignmentRepository
                            .findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDueDateAsc(schoolId, cid).stream())
                    .toList();
        }
        return items.stream().map(this::toHomeworkView).toList();
    }

    private SchoolClassEntity requireClass(AcademyTenantContext tenant, long classId) {
        scopeService.requireClassAccess(tenant, classId);
        SchoolClassEntity entity = schoolClassRepository.findById(classId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private StudentEntity requireStudent(AcademyTenantContext tenant, long studentId) {
        StudentEntity entity = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Élève introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private SchoolSubjectEntity requireSubject(AcademyTenantContext tenant, long subjectId) {
        SchoolSubjectEntity entity = schoolSubjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matière introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private TeacherEntity requireTeacher(AcademyTenantContext tenant, long teacherId) {
        TeacherEntity entity = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enseignant introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private void assertSchool(long entitySchoolId, AcademyTenantContext tenant) {
        if (entitySchoolId != tenant.school().getId()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
    }

    private AcademyDtos.AttendanceRecordView toAttendanceView(AttendanceRecordEntity r) {
        StudentEntity s = r.getStudent();
        String className = null;
        long classId = 0;
        if (r.getSchoolClass() != null) {
            classId = r.getSchoolClass().getId();
            className = r.getSchoolClass().getName();
        } else if (s.getSchoolClass() != null) {
            classId = s.getSchoolClass().getId();
            className = s.getSchoolClass().getName();
        }
        return new AcademyDtos.AttendanceRecordView(
                r.getId(),
                s.getId(),
                s.getFirstName() + " " + s.getLastName(),
                classId,
                className,
                r.getAttendanceDate(),
                r.getStatus(),
                r.getNote()
        );
    }

    private AcademyDtos.TimetableSlotView toTimetableView(TimetableSlotEntity slot) {
        String teacherName = null;
        Long teacherId = null;
        if (slot.getTeacher() != null) {
            teacherId = slot.getTeacher().getId();
            teacherName = slot.getTeacher().getFirstName() + " " + slot.getTeacher().getLastName();
        }
        return new AcademyDtos.TimetableSlotView(
                slot.getId(),
                slot.getSchoolClass().getId(),
                slot.getSchoolClass().getName(),
                slot.getSubject().getId(),
                slot.getSubject().getName(),
                teacherId,
                teacherName,
                slot.getDayOfWeek(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getRoom(),
                slot.isActive()
        );
    }

    private AcademyDtos.HomeworkView toHomeworkView(HomeworkAssignmentEntity h) {
        return new AcademyDtos.HomeworkView(
                h.getId(),
                h.getSchoolClass().getId(),
                h.getSchoolClass().getName(),
                h.getSubject().getId(),
                h.getSubject().getName(),
                h.getTitle(),
                h.getDescription(),
                h.getDueDate(),
                h.isActive()
        );
    }

    static String normalizeDate(String date) {
        if (date == null || date.isBlank()) {
            return LocalDate.now().toString();
        }
        return date.trim();
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
