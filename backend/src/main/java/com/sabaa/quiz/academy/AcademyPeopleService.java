package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.FamilyEntity;
import com.sabaa.quiz.academy.entity.SchoolClassEntity;
import com.sabaa.quiz.academy.entity.SchoolLevelEntity;
import com.sabaa.quiz.academy.entity.SchoolYearEntity;
import com.sabaa.quiz.academy.entity.StudentEntity;
import com.sabaa.quiz.academy.entity.TeacherEntity;
import com.sabaa.quiz.academy.repository.FamilyRepository;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.SchoolLevelRepository;
import com.sabaa.quiz.academy.repository.SchoolSubjectRepository;
import com.sabaa.quiz.academy.repository.SchoolYearRepository;
import com.sabaa.quiz.academy.repository.StudentRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class AcademyPeopleService {

    private final FamilyRepository familyRepository;
    private final TeacherRepository teacherRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final StudentRepository studentRepository;
    private final SchoolYearRepository schoolYearRepository;
    private final SchoolLevelRepository schoolLevelRepository;
    private final SchoolSubjectRepository schoolSubjectRepository;
    private final AcademyScopeService scopeService;

    public AcademyPeopleService(
            FamilyRepository familyRepository,
            TeacherRepository teacherRepository,
            SchoolClassRepository schoolClassRepository,
            StudentRepository studentRepository,
            SchoolYearRepository schoolYearRepository,
            SchoolLevelRepository schoolLevelRepository,
            SchoolSubjectRepository schoolSubjectRepository,
            AcademyScopeService scopeService
    ) {
        this.familyRepository = familyRepository;
        this.teacherRepository = teacherRepository;
        this.schoolClassRepository = schoolClassRepository;
        this.studentRepository = studentRepository;
        this.schoolYearRepository = schoolYearRepository;
        this.schoolLevelRepository = schoolLevelRepository;
        this.schoolSubjectRepository = schoolSubjectRepository;
        this.scopeService = scopeService;
    }

    @Transactional(readOnly = true)
    public AcademyDtos.AcademyPeopleView loadPeople(AcademyTenantContext tenant) {
        long schoolId = tenant.school().getId();
        List<StudentEntity> students = scopeService.visibleStudents(tenant, null);
        List<SchoolClassEntity> classes = scopeService.visibleClasses(tenant);
        List<FamilyEntity> families = tenant.canManageSettings()
                ? familyRepository.findBySchoolIdOrderByNameAsc(schoolId)
                : List.of();
        List<TeacherEntity> teachers = tenant.canManageSettings()
                ? teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(schoolId)
                : List.of();
        List<AcademyDtos.SchoolSubjectView> subjects = schoolSubjectRepository
                .findBySchoolIdOrderBySortOrderAscNameAsc(schoolId).stream()
                .filter(s -> s.isActive())
                .map(s -> new AcademyDtos.SchoolSubjectView(s.getId(), s.getName(), s.getSortOrder(), s.isActive()))
                .toList();
        return new AcademyDtos.AcademyPeopleView(
                families.stream().map(f -> toFamilyView(f, students)).toList(),
                teachers.stream().map(this::toTeacherView).toList(),
                classes.stream().map(c -> toClassView(c, students)).toList(),
                students.stream().map(this::toStudentView).toList(),
                subjects
        );
    }

    @Transactional
    public AcademyDtos.FamilyView createFamily(AcademyTenantContext tenant, AcademyDtos.CreateFamilyRequest request) {
        FamilyEntity entity = FamilyEntity.builder()
                .school(tenant.school())
                .name(request.name().trim())
                .contactPhone(trimOrNull(request.contactPhone()))
                .contactEmail(trimOrNull(request.contactEmail()))
                .active(true)
                .createdAt(Instant.now())
                .build();
        return toFamilyView(familyRepository.save(entity), List.of());
    }

    @Transactional
    public void deleteFamily(AcademyTenantContext tenant, long familyId) {
        FamilyEntity family = requireFamily(tenant, familyId);
        long linked = studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(tenant.school().getId()).stream()
                .filter(s -> s.getFamily().getId().equals(familyId))
                .count();
        if (linked > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossible de supprimer une famille avec des élèves.");
        }
        familyRepository.delete(family);
    }

    @Transactional
    public AcademyDtos.TeacherView createTeacher(AcademyTenantContext tenant, AcademyDtos.CreateTeacherRequest request) {
        TeacherEntity entity = TeacherEntity.builder()
                .school(tenant.school())
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .email(trimOrNull(request.email()))
                .phone(trimOrNull(request.phone()))
                .active(true)
                .createdAt(Instant.now())
                .build();
        return toTeacherView(teacherRepository.save(entity));
    }

    @Transactional
    public void deleteTeacher(AcademyTenantContext tenant, long teacherId) {
        teacherRepository.delete(requireTeacher(tenant, teacherId));
    }

    @Transactional
    public AcademyDtos.SchoolClassView createClass(AcademyTenantContext tenant, AcademyDtos.CreateSchoolClassRequest request) {
        SchoolYearEntity year = schoolYearRepository.findBySchoolIdAndActiveTrue(tenant.school().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Aucune année scolaire active."));
        SchoolLevelEntity level = requireLevel(tenant, request.levelId());
        TeacherEntity teacher = null;
        if (request.teacherId() != null) {
            teacher = requireTeacher(tenant, request.teacherId());
        }
        int capacity = request.capacity() > 0 ? request.capacity() : 30;
        SchoolClassEntity entity = SchoolClassEntity.builder()
                .school(tenant.school())
                .schoolYear(year)
                .level(level)
                .teacher(teacher)
                .name(request.name().trim())
                .capacity(capacity)
                .active(true)
                .createdAt(Instant.now())
                .build();
        return toClassView(schoolClassRepository.save(entity), List.of());
    }

    @Transactional
    public void deleteClass(AcademyTenantContext tenant, long classId) {
        SchoolClassEntity schoolClass = requireClass(tenant, classId);
        long linked = studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(tenant.school().getId()).stream()
                .filter(s -> s.getSchoolClass() != null && s.getSchoolClass().getId().equals(classId))
                .count();
        if (linked > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossible de supprimer une classe avec des élèves.");
        }
        schoolClassRepository.delete(schoolClass);
    }

    @Transactional
    public AcademyDtos.StudentView createStudent(AcademyTenantContext tenant, AcademyDtos.CreateStudentRequest request) {
        FamilyEntity family = requireFamily(tenant, request.familyId());
        SchoolClassEntity schoolClass = null;
        SchoolLevelEntity level = null;
        if (request.schoolClassId() != null) {
            schoolClass = requireClass(tenant, request.schoolClassId());
            level = schoolClass.getLevel();
        }
        if (request.levelId() != null) {
            level = requireLevel(tenant, request.levelId());
        }
        StudentEntity entity = StudentEntity.builder()
                .school(tenant.school())
                .family(family)
                .schoolClass(schoolClass)
                .level(level)
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .birthDate(trimOrNull(request.birthDate()))
                .active(true)
                .createdAt(Instant.now())
                .build();
        return toStudentView(studentRepository.save(entity));
    }

    @Transactional
    public void deleteStudent(AcademyTenantContext tenant, long studentId) {
        studentRepository.delete(requireStudent(tenant, studentId));
    }

    private FamilyEntity requireFamily(AcademyTenantContext tenant, long familyId) {
        FamilyEntity entity = familyRepository.findById(familyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Famille introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private TeacherEntity requireTeacher(AcademyTenantContext tenant, long teacherId) {
        TeacherEntity entity = teacherRepository.findById(teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enseignant introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private SchoolClassEntity requireClass(AcademyTenantContext tenant, long classId) {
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

    private SchoolLevelEntity requireLevel(AcademyTenantContext tenant, long levelId) {
        SchoolLevelEntity entity = schoolLevelRepository.findById(levelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Niveau introuvable."));
        assertSchool(entity.getSchool().getId(), tenant);
        return entity;
    }

    private void assertSchool(long entitySchoolId, AcademyTenantContext tenant) {
        if (entitySchoolId != tenant.school().getId()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
    }

    private AcademyDtos.FamilyView toFamilyView(FamilyEntity f, List<StudentEntity> students) {
        int count = (int) students.stream().filter(s -> s.getFamily().getId().equals(f.getId())).count();
        return new AcademyDtos.FamilyView(f.getId(), f.getName(), f.getContactPhone(), f.getContactEmail(), f.isActive(), count);
    }

    private AcademyDtos.TeacherView toTeacherView(TeacherEntity t) {
        boolean hasLogin = t.getAppUser() != null;
        String loginEmail = hasLogin ? t.getAppUser().getEmail() : t.getEmail();
        return new AcademyDtos.TeacherView(
                t.getId(), t.getFirstName(), t.getLastName(), t.getEmail(), t.getPhone(), t.isActive(), hasLogin, loginEmail
        );
    }

    private AcademyDtos.SchoolClassView toClassView(SchoolClassEntity c, List<StudentEntity> students) {
        int count = (int) students.stream()
                .filter(s -> s.getSchoolClass() != null && s.getSchoolClass().getId().equals(c.getId()))
                .count();
        String teacherName = null;
        Long teacherId = null;
        if (c.getTeacher() != null) {
            teacherId = c.getTeacher().getId();
            teacherName = c.getTeacher().getFirstName() + " " + c.getTeacher().getLastName();
        }
        return new AcademyDtos.SchoolClassView(
                c.getId(),
                c.getName(),
                c.getSchoolYear().getId(),
                c.getSchoolYear().getLabel(),
                c.getLevel().getId(),
                c.getLevel().getName(),
                teacherId,
                teacherName,
                c.getCapacity(),
                count,
                c.isActive()
        );
    }

    private AcademyDtos.StudentView toStudentView(StudentEntity s) {
        Long classId = null;
        String className = null;
        if (s.getSchoolClass() != null) {
            classId = s.getSchoolClass().getId();
            className = s.getSchoolClass().getName();
        }
        Long levelId = null;
        String levelName = null;
        if (s.getLevel() != null) {
            levelId = s.getLevel().getId();
            levelName = s.getLevel().getName();
        }
        return new AcademyDtos.StudentView(
                s.getId(),
                s.getFirstName(),
                s.getLastName(),
                s.getFamily().getId(),
                s.getFamily().getName(),
                classId,
                className,
                levelId,
                levelName,
                s.getBirthDate(),
                s.isActive()
        );
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
