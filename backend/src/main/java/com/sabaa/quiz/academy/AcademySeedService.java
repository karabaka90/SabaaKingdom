package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.AttendanceRecordEntity;
import com.sabaa.quiz.academy.entity.FamilyEntity;
import com.sabaa.quiz.academy.entity.HomeworkAssignmentEntity;
import com.sabaa.quiz.academy.entity.SchoolClassEntity;
import com.sabaa.quiz.academy.entity.SchoolEntity;
import com.sabaa.quiz.academy.entity.SchoolLevelEntity;
import com.sabaa.quiz.academy.entity.SchoolMemberEntity;
import com.sabaa.quiz.academy.entity.SchoolSubjectEntity;
import com.sabaa.quiz.academy.entity.SchoolYearEntity;
import com.sabaa.quiz.academy.entity.StudentEntity;
import com.sabaa.quiz.academy.entity.StudentGradeEntity;
import com.sabaa.quiz.academy.entity.TeacherEntity;
import com.sabaa.quiz.academy.entity.TimetableSlotEntity;
import com.sabaa.quiz.academy.repository.AttendanceRecordRepository;
import com.sabaa.quiz.academy.repository.FamilyRepository;
import com.sabaa.quiz.academy.repository.HomeworkAssignmentRepository;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.SchoolLevelRepository;
import com.sabaa.quiz.academy.repository.SchoolMemberRepository;
import com.sabaa.quiz.academy.repository.SchoolRepository;
import com.sabaa.quiz.academy.repository.SchoolSubjectRepository;
import com.sabaa.quiz.academy.repository.SchoolYearRepository;
import com.sabaa.quiz.academy.repository.StudentGradeRepository;
import com.sabaa.quiz.academy.repository.StudentRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import com.sabaa.quiz.academy.repository.TimetableSlotRepository;
import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.auth.AppUserRepository;
import com.sabaa.quiz.auth.AuthUserType;
import com.sabaa.quiz.service.BillingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;

@Component
public class AcademySeedService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AcademySeedService.class);

    private final AcademyProperties properties;
    private final AppUserRepository appUserRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolMemberRepository schoolMemberRepository;
    private final SchoolYearRepository schoolYearRepository;
    private final SchoolLevelRepository schoolLevelRepository;
    private final SchoolSubjectRepository schoolSubjectRepository;
    private final FamilyRepository familyRepository;
    private final TeacherRepository teacherRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final StudentRepository studentRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final TimetableSlotRepository timetableSlotRepository;
    private final HomeworkAssignmentRepository homeworkAssignmentRepository;
    private final StudentGradeRepository studentGradeRepository;
    private final PasswordEncoder passwordEncoder;
    private final BillingStore billingStore;

    public AcademySeedService(
            AcademyProperties properties,
            AppUserRepository appUserRepository,
            SchoolRepository schoolRepository,
            SchoolMemberRepository schoolMemberRepository,
            SchoolYearRepository schoolYearRepository,
            SchoolLevelRepository schoolLevelRepository,
            SchoolSubjectRepository schoolSubjectRepository,
            FamilyRepository familyRepository,
            TeacherRepository teacherRepository,
            SchoolClassRepository schoolClassRepository,
            StudentRepository studentRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            TimetableSlotRepository timetableSlotRepository,
            HomeworkAssignmentRepository homeworkAssignmentRepository,
            StudentGradeRepository studentGradeRepository,
            PasswordEncoder passwordEncoder,
            BillingStore billingStore
    ) {
        this.properties = properties;
        this.appUserRepository = appUserRepository;
        this.schoolRepository = schoolRepository;
        this.schoolMemberRepository = schoolMemberRepository;
        this.schoolYearRepository = schoolYearRepository;
        this.schoolLevelRepository = schoolLevelRepository;
        this.schoolSubjectRepository = schoolSubjectRepository;
        this.familyRepository = familyRepository;
        this.teacherRepository = teacherRepository;
        this.schoolClassRepository = schoolClassRepository;
        this.studentRepository = studentRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.timetableSlotRepository = timetableSlotRepository;
        this.homeworkAssignmentRepository = homeworkAssignmentRepository;
        this.studentGradeRepository = studentGradeRepository;
        this.passwordEncoder = passwordEncoder;
        this.billingStore = billingStore;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled() || !properties.isSeedOnStartup()) {
            return;
        }
        String demoEmail = properties.getDemoSchoolEmail().trim().toLowerCase();
        SchoolEntity school = schoolRepository.findByNameIgnoreCase(properties.getDemoSchoolName()).orElse(null);
        if (school != null && studentRepository.countBySchoolId(school.getId()) > 0) {
            seedPhase3IfNeeded(school);
            seedTeacherAccountsIfNeeded(school);
            seedSampleGradesIfNeeded(school);
            log.info("Academy demo already seeded for school '{}'", school.getName());
            return;
        }
        seedDemoSchool(demoEmail);
    }

    private void seedPhase3IfNeeded(SchoolEntity school) {
        if (timetableSlotRepository.countBySchoolIdAndActiveTrue(school.getId()) > 0) {
            return;
        }
        Instant now = Instant.now();
        TeacherEntity ahmad = teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(t -> t.getFirstName().equalsIgnoreCase("Ahmad"))
                .findFirst().orElse(null);
        TeacherEntity fatima = teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(t -> t.getFirstName().equalsIgnoreCase("Fatima"))
                .findFirst().orElse(null);
        SchoolClassEntity classA = schoolClassRepository.findBySchoolIdOrderByNameAsc(school.getId()).stream()
                .filter(c -> c.getName().equalsIgnoreCase("Hifz A")).findFirst().orElse(null);
        SchoolClassEntity classB = schoolClassRepository.findBySchoolIdOrderByNameAsc(school.getId()).stream()
                .filter(c -> c.getName().equalsIgnoreCase("Hifz B")).findFirst().orElse(null);
        SchoolSubjectEntity coran = ensureSubject(school, "Coran", 1, now);
        SchoolSubjectEntity arabe = ensureSubject(school, "Arabe", 2, now);
        SchoolSubjectEntity tajwid = ensureSubject(school, "Tajwid", 3, now);
        if (classA != null && ahmad != null) {
            ensureTimetable(school, classA, coran, ahmad, AcademyDayOfWeek.MONDAY, "09:00", "10:30", "Salle 1", now);
            ensureTimetable(school, classA, tajwid, ahmad, AcademyDayOfWeek.WEDNESDAY, "09:00", "10:00", "Salle 1", now);
        }
        if (classB != null && fatima != null) {
            ensureTimetable(school, classB, coran, fatima, AcademyDayOfWeek.TUESDAY, "10:00", "11:30", "Salle 2", now);
            ensureTimetable(school, classB, arabe, fatima, AcademyDayOfWeek.THURSDAY, "14:00", "15:00", "Salle 2", now);
        }
        String today = LocalDate.now().toString();
        for (StudentEntity student : studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId())) {
            AttendanceStatus status = student.getFirstName().equalsIgnoreCase("Omar")
                    ? AttendanceStatus.ABSENT : AttendanceStatus.PRESENT;
            ensureAttendance(school, student, today, status, now);
        }
        if (classA != null) {
            ensureHomework(school, classA, coran, "Réviser sourate Al-Mulk", "Mémorisation versets 1 à 5", plusDays(3), now);
        }
        if (classB != null) {
            ensureHomework(school, classB, arabe, "Exercices de grammaire", "Page 12 du manuel", plusDays(5), now);
        }
        log.info("Academy demo phase 3 seeded for school '{}'", school.getName());
    }

    private void seedDemoSchool(String demoEmail) {
        Instant now = Instant.now();
        AppUserEntity owner = appUserRepository.findByEmailIgnoreCase(demoEmail).orElseGet(() -> {
            AppUserEntity user = AppUserEntity.builder()
                    .email(demoEmail)
                    .passwordHash(passwordEncoder.encode(properties.getDemoSchoolPassword()))
                    .userType(AuthUserType.SCHOOL)
                    .displayName("Directeur Balkiss")
                    .schoolName(properties.getDemoSchoolName())
                    .city("Paris")
                    .country("France")
                    .emailVerified(true)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            user = appUserRepository.save(user);
            String bid = "app-" + user.getId();
            user.setBillingAccountId(bid);
            billingStore.getOrCreateAccount(bid);
            user.setUpdatedAt(Instant.now());
            return appUserRepository.save(user);
        });

        SchoolEntity school = schoolRepository.findByOwnerUserId(owner.getId()).orElseGet(() -> {
            SchoolEntity s = SchoolEntity.builder()
                    .ownerUser(owner)
                    .name(properties.getDemoSchoolName())
                    .email(demoEmail)
                    .city("Paris")
                    .country("France")
                    .active(true)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
            return schoolRepository.save(s);
        });

        if (schoolMemberRepository.findBySchoolIdAndUserIdAndActiveTrue(school.getId(), owner.getId()).isEmpty()) {
            schoolMemberRepository.save(SchoolMemberEntity.builder()
                    .school(school)
                    .user(owner)
                    .role(AcademyRole.SCHOOL_ADMIN)
                    .active(true)
                    .createdAt(now)
                    .build());
        }

        SchoolYearEntity year = schoolYearRepository.findBySchoolIdAndActiveTrue(school.getId()).orElseGet(() -> {
            int y = Year.now().getValue();
            return schoolYearRepository.save(SchoolYearEntity.builder()
                    .school(school)
                    .label(y + "-" + (y + 1))
                    .active(true)
                    .createdAt(now)
                    .build());
        });

        SchoolLevelEntity hifz1 = ensureLevel(school, "Hifz 1", 1, now);
        SchoolLevelEntity hifz2 = ensureLevel(school, "Hifz 2", 2, now);
        SchoolLevelEntity prep = ensureLevel(school, "Préparatoire", 3, now);

        SchoolSubjectEntity coran = ensureSubject(school, "Coran", 1, now);
        SchoolSubjectEntity arabe = ensureSubject(school, "Arabe", 2, now);
        SchoolSubjectEntity tajwid = ensureSubject(school, "Tajwid", 3, now);
        ensureSubject(school, "Fiqh", 4, now);

        TeacherEntity ahmad = ensureTeacher(school, "Ahmad", "Al-Mansouri", "ahmad@balkiss.demo", now);
        TeacherEntity fatima = ensureTeacher(school, "Fatima", "Ben Salem", "fatima@balkiss.demo", now);

        FamilyEntity hassan = ensureFamily(school, "Famille Al-Hassan", "+33 6 11 22 33 44", "hassan@demo.sabaa", now);
        FamilyEntity benali = ensureFamily(school, "Famille Benali", "+33 6 55 66 77 88", "benali@demo.sabaa", now);
        FamilyEntity rahman = ensureFamily(school, "Famille Rahman", "+33 6 99 88 77 66", "rahman@demo.sabaa", now);

        SchoolClassEntity classA = ensureClass(school, year, hifz1, ahmad, "Hifz A", 20, now);
        SchoolClassEntity classB = ensureClass(school, year, hifz2, fatima, "Hifz B", 18, now);
        SchoolClassEntity classPrep = ensureClass(school, year, prep, fatima, "Préparatoire A", 15, now);

        ensureStudent(school, hassan, classA, hifz1, "Youssef", "Al-Hassan", "2014-03-12", now);
        ensureStudent(school, hassan, classA, hifz1, "Mariam", "Al-Hassan", "2016-07-21", now);
        ensureStudent(school, benali, classB, hifz2, "Omar", "Benali", "2013-11-05", now);
        ensureStudent(school, benali, classB, hifz2, "Sara", "Benali", "2015-01-18", now);
        ensureStudent(school, rahman, classPrep, prep, "Ibrahim", "Rahman", "2017-09-30", now);
        ensureStudent(school, rahman, classPrep, prep, "Amina", "Rahman", "2018-04-08", now);

        ensureTimetable(school, classA, coran, ahmad, AcademyDayOfWeek.MONDAY, "09:00", "10:30", "Salle 1", now);
        ensureTimetable(school, classA, tajwid, ahmad, AcademyDayOfWeek.WEDNESDAY, "09:00", "10:00", "Salle 1", now);
        ensureTimetable(school, classB, coran, fatima, AcademyDayOfWeek.TUESDAY, "10:00", "11:30", "Salle 2", now);
        ensureTimetable(school, classB, arabe, fatima, AcademyDayOfWeek.THURSDAY, "14:00", "15:00", "Salle 2", now);

        String today = LocalDate.now().toString();
        for (StudentEntity student : studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId())) {
            AttendanceStatus status = student.getFirstName().equalsIgnoreCase("Omar")
                    ? AttendanceStatus.ABSENT : AttendanceStatus.PRESENT;
            ensureAttendance(school, student, today, status, now);
        }
        ensureHomework(school, classA, coran, "Réviser sourate Al-Mulk", "Mémorisation versets 1 à 5", plusDays(3), now);
        ensureHomework(school, classB, arabe, "Exercices de grammaire", "Page 12 du manuel", plusDays(5), now);

        seedTeacherAccountsIfNeeded(school);
        seedSampleGradesIfNeeded(school);

        log.info(
                "Academy demo seeded: school='{}', login={}, password={}",
                school.getName(),
                demoEmail,
                properties.getDemoSchoolPassword()
        );
    }

    private void seedTeacherAccountsIfNeeded(SchoolEntity school) {
        Instant now = Instant.now();
        teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(t -> t.getFirstName().equalsIgnoreCase("Ahmad"))
                .findFirst()
                .ifPresent(t -> ensureTeacherAccount(school, t, "ahmad.teacher@balkiss.demo", "Teacher2026!", now));
        teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(t -> t.getFirstName().equalsIgnoreCase("Fatima"))
                .findFirst()
                .ifPresent(t -> ensureTeacherAccount(school, t, "fatima.teacher@balkiss.demo", "Teacher2026!", now));
    }

    private void ensureTeacherAccount(
            SchoolEntity school,
            TeacherEntity teacher,
            String email,
            String password,
            Instant now
    ) {
        if (teacher.getAppUser() != null) {
            return;
        }
        String normalized = email.trim().toLowerCase();
        if (appUserRepository.findByEmailIgnoreCase(normalized).isPresent()) {
            AppUserEntity existing = appUserRepository.findByEmailIgnoreCase(normalized).orElseThrow();
            teacher.setAppUser(existing);
            teacher.setEmail(normalized);
            teacherRepository.save(teacher);
            if (schoolMemberRepository.findBySchoolIdAndUserIdAndActiveTrue(school.getId(), existing.getId()).isEmpty()) {
                schoolMemberRepository.save(SchoolMemberEntity.builder()
                        .school(school)
                        .user(existing)
                        .role(AcademyRole.TEACHER)
                        .active(true)
                        .createdAt(now)
                        .build());
            }
            log.info("Academy demo teacher linked: {}", normalized);
            return;
        }
        AppUserEntity user = AppUserEntity.builder()
                .email(normalized)
                .passwordHash(passwordEncoder.encode(password))
                .userType(AuthUserType.SIMPLE_USER)
                .displayName(teacher.getFirstName() + " " + teacher.getLastName())
                .emailVerified(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
        user = appUserRepository.save(user);
        String bid = "app-" + user.getId();
        user.setBillingAccountId(bid);
        billingStore.getOrCreateAccount(bid);
        user.setUpdatedAt(Instant.now());
        user = appUserRepository.save(user);
        schoolMemberRepository.save(SchoolMemberEntity.builder()
                .school(school)
                .user(user)
                .role(AcademyRole.TEACHER)
                .active(true)
                .createdAt(now)
                .build());
        teacher.setAppUser(user);
        teacher.setEmail(normalized);
        teacherRepository.save(teacher);
        log.info("Academy demo teacher account: {} / {}", normalized, password);
    }

    private void seedSampleGradesIfNeeded(SchoolEntity school) {
        if (!studentGradeRepository.findBySchoolIdOrderByGradeDateDescCreatedAtDesc(school.getId()).isEmpty()) {
            return;
        }
        Instant now = Instant.now();
        String today = LocalDate.now().toString();
        TeacherEntity ahmad = teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(t -> t.getFirstName().equalsIgnoreCase("Ahmad"))
                .findFirst().orElse(null);
        SchoolClassEntity classA = schoolClassRepository.findBySchoolIdOrderByNameAsc(school.getId()).stream()
                .filter(c -> c.getName().equalsIgnoreCase("Hifz A")).findFirst().orElse(null);
        SchoolSubjectEntity coran = schoolSubjectRepository.findBySchoolIdOrderBySortOrderAscNameAsc(school.getId()).stream()
                .filter(s -> s.getName().equalsIgnoreCase("Coran")).findFirst().orElse(null);
        if (classA == null || coran == null) {
            return;
        }
        studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(s -> s.getSchoolClass() != null && s.getSchoolClass().getId().equals(classA.getId()))
                .limit(2)
                .forEach(student -> studentGradeRepository.save(StudentGradeEntity.builder()
                        .school(school)
                        .student(student)
                        .schoolClass(classA)
                        .subject(coran)
                        .teacher(ahmad)
                        .title("Évaluation mémorisation")
                        .score(student.getFirstName().equalsIgnoreCase("Youssef") ? 16.5 : 14.0)
                        .maxScore(20)
                        .comment("Bon travail")
                        .gradeDate(today)
                        .createdAt(now)
                        .build()));
        log.info("Academy demo sample grades seeded for school '{}'", school.getName());
    }

    private SchoolLevelEntity ensureLevel(SchoolEntity school, String name, int order, Instant now) {
        return schoolLevelRepository.findBySchoolIdOrderBySortOrderAscNameAsc(school.getId()).stream()
                .filter(l -> l.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> schoolLevelRepository.save(SchoolLevelEntity.builder()
                        .school(school)
                        .name(name)
                        .sortOrder(order)
                        .active(true)
                        .createdAt(now)
                        .build()));
    }

    private SchoolSubjectEntity ensureSubject(SchoolEntity school, String name, int order, Instant now) {
        return schoolSubjectRepository.findBySchoolIdOrderBySortOrderAscNameAsc(school.getId()).stream()
                .filter(s -> s.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> schoolSubjectRepository.save(SchoolSubjectEntity.builder()
                        .school(school)
                        .name(name)
                        .sortOrder(order)
                        .active(true)
                        .createdAt(now)
                        .build()));
    }

    private TeacherEntity ensureTeacher(
            SchoolEntity school,
            String firstName,
            String lastName,
            String email,
            Instant now
    ) {
        return teacherRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .filter(t -> t.getFirstName().equalsIgnoreCase(firstName) && t.getLastName().equalsIgnoreCase(lastName))
                .findFirst()
                .orElseGet(() -> teacherRepository.save(TeacherEntity.builder()
                        .school(school)
                        .firstName(firstName)
                        .lastName(lastName)
                        .email(email)
                        .active(true)
                        .createdAt(now)
                        .build()));
    }

    private FamilyEntity ensureFamily(
            SchoolEntity school,
            String name,
            String phone,
            String email,
            Instant now
    ) {
        return familyRepository.findBySchoolIdOrderByNameAsc(school.getId()).stream()
                .filter(f -> f.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> familyRepository.save(FamilyEntity.builder()
                        .school(school)
                        .name(name)
                        .contactPhone(phone)
                        .contactEmail(email)
                        .active(true)
                        .createdAt(now)
                        .build()));
    }

    private SchoolClassEntity ensureClass(
            SchoolEntity school,
            SchoolYearEntity year,
            SchoolLevelEntity level,
            TeacherEntity teacher,
            String name,
            int capacity,
            Instant now
    ) {
        return schoolClassRepository.findBySchoolIdOrderByNameAsc(school.getId()).stream()
                .filter(c -> c.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElseGet(() -> schoolClassRepository.save(SchoolClassEntity.builder()
                        .school(school)
                        .schoolYear(year)
                        .level(level)
                        .teacher(teacher)
                        .name(name)
                        .capacity(capacity)
                        .active(true)
                        .createdAt(now)
                        .build()));
    }

    private void ensureStudent(
            SchoolEntity school,
            FamilyEntity family,
            SchoolClassEntity schoolClass,
            SchoolLevelEntity level,
            String firstName,
            String lastName,
            String birthDate,
            Instant now
    ) {
        boolean exists = studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(school.getId()).stream()
                .anyMatch(s -> s.getFirstName().equalsIgnoreCase(firstName)
                        && s.getLastName().equalsIgnoreCase(lastName)
                        && s.getFamily().getId().equals(family.getId()));
        if (!exists) {
            studentRepository.save(StudentEntity.builder()
                    .school(school)
                    .family(family)
                    .schoolClass(schoolClass)
                    .level(level)
                    .firstName(firstName)
                    .lastName(lastName)
                    .birthDate(birthDate)
                    .active(true)
                    .createdAt(now)
                    .build());
        }
    }

    private void ensureTimetable(
            SchoolEntity school,
            SchoolClassEntity schoolClass,
            SchoolSubjectEntity subject,
            TeacherEntity teacher,
            AcademyDayOfWeek day,
            String start,
            String end,
            String room,
            Instant now
    ) {
        boolean exists = timetableSlotRepository.findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDayOfWeekAscStartTimeAsc(
                school.getId(), schoolClass.getId()).stream()
                .anyMatch(s -> s.getDayOfWeek() == day && s.getSubject().getId().equals(subject.getId()));
        if (!exists) {
            timetableSlotRepository.save(TimetableSlotEntity.builder()
                    .school(school)
                    .schoolClass(schoolClass)
                    .subject(subject)
                    .teacher(teacher)
                    .dayOfWeek(day)
                    .startTime(start)
                    .endTime(end)
                    .room(room)
                    .active(true)
                    .createdAt(now)
                    .build());
        }
    }

    private void ensureAttendance(
            SchoolEntity school,
            StudentEntity student,
            String date,
            AttendanceStatus status,
            Instant now
    ) {
        if (attendanceRecordRepository.findByStudentIdAndAttendanceDate(student.getId(), date).isEmpty()) {
            attendanceRecordRepository.save(AttendanceRecordEntity.builder()
                    .school(school)
                    .student(student)
                    .schoolClass(student.getSchoolClass())
                    .attendanceDate(date)
                    .status(status)
                    .createdAt(now)
                    .build());
        }
    }

    private void ensureHomework(
            SchoolEntity school,
            SchoolClassEntity schoolClass,
            SchoolSubjectEntity subject,
            String title,
            String description,
            String dueDate,
            Instant now
    ) {
        boolean exists = homeworkAssignmentRepository.findBySchoolIdAndSchoolClassIdAndActiveTrueOrderByDueDateAsc(
                school.getId(), schoolClass.getId()).stream()
                .anyMatch(h -> h.getTitle().equalsIgnoreCase(title));
        if (!exists) {
            homeworkAssignmentRepository.save(HomeworkAssignmentEntity.builder()
                    .school(school)
                    .schoolClass(schoolClass)
                    .subject(subject)
                    .title(title)
                    .description(description)
                    .dueDate(dueDate)
                    .active(true)
                    .createdAt(now)
                    .build());
        }
    }

    private static String plusDays(int days) {
        return LocalDate.now().plusDays(days).toString();
    }
}
