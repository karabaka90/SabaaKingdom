package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.SchoolClassEntity;
import com.sabaa.quiz.academy.entity.SchoolSubjectEntity;
import com.sabaa.quiz.academy.entity.StudentEntity;
import com.sabaa.quiz.academy.entity.StudentGradeEntity;
import com.sabaa.quiz.academy.entity.TeacherEntity;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.SchoolSubjectRepository;
import com.sabaa.quiz.academy.repository.StudentGradeRepository;
import com.sabaa.quiz.academy.repository.StudentRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class AcademyGradesService {

    private final StudentGradeRepository studentGradeRepository;
    private final StudentRepository studentRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final SchoolSubjectRepository schoolSubjectRepository;
    private final TeacherRepository teacherRepository;
    private final AcademyScopeService scopeService;

    public AcademyGradesService(
            StudentGradeRepository studentGradeRepository,
            StudentRepository studentRepository,
            SchoolClassRepository schoolClassRepository,
            SchoolSubjectRepository schoolSubjectRepository,
            TeacherRepository teacherRepository,
            AcademyScopeService scopeService
    ) {
        this.studentGradeRepository = studentGradeRepository;
        this.studentRepository = studentRepository;
        this.schoolClassRepository = schoolClassRepository;
        this.schoolSubjectRepository = schoolSubjectRepository;
        this.teacherRepository = teacherRepository;
        this.scopeService = scopeService;
    }

    @Transactional(readOnly = true)
    public List<AcademyDtos.StudentGradeView> loadGrades(AcademyTenantContext tenant, Long classId) {
        long schoolId = tenant.school().getId();
        List<StudentGradeEntity> grades;
        if (tenant.canManageSettings()) {
            grades = classId != null
                    ? studentGradeRepository.findBySchoolIdAndSchoolClassIdOrderByGradeDateDesc(schoolId, classId)
                    : studentGradeRepository.findBySchoolIdOrderByGradeDateDescCreatedAtDesc(schoolId);
        } else {
            List<Long> classIds = tenant.effectiveClassFilter(classId);
            grades = studentGradeRepository.findBySchoolIdAndSchoolClassIdInOrderByGradeDateDesc(schoolId, classIds);
        }
        return grades.stream().map(this::toView).toList();
    }

    @Transactional
    public AcademyDtos.StudentGradeView createGrade(
            AcademyTenantContext tenant,
            AcademyDtos.CreateStudentGradeRequest request
    ) {
        scopeService.requireClassAccess(tenant, request.schoolClassId());
        StudentEntity student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Élève introuvable."));
        scopeService.requireStudentAccess(tenant, student);
        SchoolClassEntity schoolClass = schoolClassRepository.findById(request.schoolClassId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable."));
        SchoolSubjectEntity subject = schoolSubjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matière introuvable."));
        if (!schoolClass.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        TeacherEntity teacher = null;
        if (tenant.isTeacher() && tenant.teacherId() != null) {
            teacher = teacherRepository.findById(tenant.teacherId()).orElse(null);
        }
        String gradeDate = request.gradeDate() != null && !request.gradeDate().isBlank()
                ? request.gradeDate().trim()
                : LocalDate.now().toString();
        StudentGradeEntity entity = StudentGradeEntity.builder()
                .school(tenant.school())
                .student(student)
                .schoolClass(schoolClass)
                .subject(subject)
                .teacher(teacher)
                .title(request.title().trim())
                .score(request.score())
                .maxScore(request.maxScore() > 0 ? request.maxScore() : 20)
                .comment(trimOrNull(request.comment()))
                .gradeDate(gradeDate)
                .createdAt(Instant.now())
                .build();
        return toView(studentGradeRepository.save(entity));
    }

    @Transactional
    public void deleteGrade(AcademyTenantContext tenant, long gradeId) {
        StudentGradeEntity entity = studentGradeRepository.findById(gradeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note introuvable."));
        if (!entity.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        scopeService.requireClassAccess(tenant, entity.getSchoolClass().getId());
        studentGradeRepository.delete(entity);
    }

    private AcademyDtos.StudentGradeView toView(StudentGradeEntity g) {
        return new AcademyDtos.StudentGradeView(
                g.getId(),
                g.getStudent().getId(),
                g.getStudent().getFirstName() + " " + g.getStudent().getLastName(),
                g.getSchoolClass().getId(),
                g.getSchoolClass().getName(),
                g.getSubject().getId(),
                g.getSubject().getName(),
                g.getTitle(),
                g.getScore(),
                g.getMaxScore(),
                g.getComment(),
                g.getGradeDate()
        );
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
