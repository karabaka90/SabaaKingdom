package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/academy")
public class AcademyController {

    private final AcademyAuthService authService;
    private final AcademyDashboardService dashboardService;
    private final AcademySettingsService settingsService;
    private final AcademyPeopleService peopleService;
    private final AcademyOperationsService operationsService;
    private final AcademyTeacherAccountService teacherAccountService;
    private final AcademyGradesService gradesService;
    private final AcademyProperties academyProperties;

    public AcademyController(
            AcademyAuthService authService,
            AcademyDashboardService dashboardService,
            AcademySettingsService settingsService,
            AcademyPeopleService peopleService,
            AcademyOperationsService operationsService,
            AcademyTeacherAccountService teacherAccountService,
            AcademyGradesService gradesService,
            AcademyProperties academyProperties
    ) {
        this.authService = authService;
        this.dashboardService = dashboardService;
        this.settingsService = settingsService;
        this.peopleService = peopleService;
        this.operationsService = operationsService;
        this.teacherAccountService = teacherAccountService;
        this.gradesService = gradesService;
        this.academyProperties = academyProperties;
    }

    @GetMapping("/me")
    public AcademyDtos.AcademyTenantView me(Authentication authentication) {
        AcademyTenantContext tenant = authService.resolveTenant(authentication);
        return new AcademyDtos.AcademyTenantView(
                tenant.school().getId(),
                tenant.school().getName(),
                tenant.role(),
                tenant.canManageSettings(),
                tenant.teacherId(),
                tenant.assignedClassIds()
        );
    }

    @GetMapping("/dashboard")
    public AcademyDtos.AcademyDashboardView dashboard(Authentication authentication) {
        return dashboardService.buildDashboard(authService.requireTeacherOrManage(authentication));
    }

    @GetMapping("/settings")
    public AcademyDtos.AcademySettingsView settings(Authentication authentication) {
        return settingsService.loadSettings(authService.requireManageAccess(authentication));
    }

    @PostMapping("/years")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.SchoolYearView createYear(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateSchoolYearRequest request
    ) {
        return settingsService.createYear(authService.requireManageAccess(authentication), request);
    }

    @PutMapping("/years/{id}")
    public AcademyDtos.SchoolYearView updateYear(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody AcademyDtos.UpdateSchoolYearRequest request
    ) {
        return settingsService.updateYear(authService.requireManageAccess(authentication), id, request);
    }

    @PostMapping("/years/{id}/activate")
    public AcademyDtos.SchoolYearView activateYear(Authentication authentication, @PathVariable long id) {
        return settingsService.activateYear(authService.requireManageAccess(authentication), id);
    }

    @DeleteMapping("/years/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteYear(Authentication authentication, @PathVariable long id) {
        settingsService.deleteYear(authService.requireManageAccess(authentication), id);
    }

    @PostMapping("/levels")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.SchoolLevelView createLevel(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateSchoolLevelRequest request
    ) {
        return settingsService.createLevel(authService.requireManageAccess(authentication), request);
    }

    @PutMapping("/levels/{id}")
    public AcademyDtos.SchoolLevelView updateLevel(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody AcademyDtos.UpdateSchoolLevelRequest request
    ) {
        return settingsService.updateLevel(authService.requireManageAccess(authentication), id, request);
    }

    @DeleteMapping("/levels/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLevel(Authentication authentication, @PathVariable long id) {
        settingsService.deleteLevel(authService.requireManageAccess(authentication), id);
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.SchoolSubjectView createSubject(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateSchoolSubjectRequest request
    ) {
        return settingsService.createSubject(authService.requireManageAccess(authentication), request);
    }

    @PutMapping("/subjects/{id}")
    public AcademyDtos.SchoolSubjectView updateSubject(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody AcademyDtos.UpdateSchoolSubjectRequest request
    ) {
        return settingsService.updateSubject(authService.requireManageAccess(authentication), id, request);
    }

    @DeleteMapping("/subjects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSubject(Authentication authentication, @PathVariable long id) {
        settingsService.deleteSubject(authService.requireManageAccess(authentication), id);
    }

    @GetMapping("/people")
    public AcademyDtos.AcademyPeopleView people(Authentication authentication) {
        return peopleService.loadPeople(authService.requireTeacherOrManage(authentication));
    }

    @GetMapping("/demo-info")
    public AcademyDtos.AcademyDemoInfoView demoInfo() {
        return new AcademyDtos.AcademyDemoInfoView(
                academyProperties.getDemoSchoolName(),
                academyProperties.getDemoSchoolEmail(),
                academyProperties.getDemoSchoolPassword()
        );
    }

    @PostMapping("/families")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.FamilyView createFamily(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateFamilyRequest request
    ) {
        return peopleService.createFamily(authService.requireManageAccess(authentication), request);
    }

    @DeleteMapping("/families/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFamily(Authentication authentication, @PathVariable long id) {
        peopleService.deleteFamily(authService.requireManageAccess(authentication), id);
    }

    @PostMapping("/teachers")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.TeacherView createTeacher(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateTeacherRequest request
    ) {
        return peopleService.createTeacher(authService.requireManageAccess(authentication), request);
    }

    @PostMapping("/teachers/{id}/account")
    public AcademyDtos.TeacherView provisionTeacherAccount(
            Authentication authentication,
            @PathVariable long id,
            @Valid @RequestBody AcademyDtos.ProvisionTeacherAccountRequest request
    ) {
        return teacherAccountService.provisionAccount(authService.requireManageAccess(authentication), id, request);
    }

    @DeleteMapping("/teachers/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTeacher(Authentication authentication, @PathVariable long id) {
        peopleService.deleteTeacher(authService.requireManageAccess(authentication), id);
    }

    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.SchoolClassView createClass(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateSchoolClassRequest request
    ) {
        return peopleService.createClass(authService.requireManageAccess(authentication), request);
    }

    @DeleteMapping("/classes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteClass(Authentication authentication, @PathVariable long id) {
        peopleService.deleteClass(authService.requireManageAccess(authentication), id);
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.StudentView createStudent(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateStudentRequest request
    ) {
        return peopleService.createStudent(authService.requireManageAccess(authentication), request);
    }

    @DeleteMapping("/students/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStudent(Authentication authentication, @PathVariable long id) {
        peopleService.deleteStudent(authService.requireManageAccess(authentication), id);
    }

    @GetMapping("/operations")
    public AcademyDtos.AcademyOperationsView operations(
            Authentication authentication,
            @RequestParam(required = false) String date,
            @RequestParam(required = false) Long classId
    ) {
        return operationsService.loadOperations(authService.requireTeacherOrManage(authentication), date, classId);
    }

    @PostMapping("/attendance")
    public AcademyDtos.AttendanceSheetView saveAttendance(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.SaveAttendanceRequest request
    ) {
        return operationsService.saveAttendance(authService.requireTeacherOrManage(authentication), request);
    }

    @PostMapping("/timetable")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.TimetableSlotView createTimetableSlot(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateTimetableSlotRequest request
    ) {
        return operationsService.createTimetableSlot(authService.requireManageAccess(authentication), request);
    }

    @DeleteMapping("/timetable/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTimetableSlot(Authentication authentication, @PathVariable long id) {
        operationsService.deleteTimetableSlot(authService.requireManageAccess(authentication), id);
    }

    @PostMapping("/homework")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.HomeworkView createHomework(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateHomeworkRequest request
    ) {
        return operationsService.createHomework(authService.requireTeacherOrManage(authentication), request);
    }

    @DeleteMapping("/homework/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteHomework(Authentication authentication, @PathVariable long id) {
        AcademyTenantContext tenant = authService.requireTeacherOrManage(authentication);
        operationsService.deleteHomework(tenant, id);
    }

    @GetMapping("/grades")
    public List<AcademyDtos.StudentGradeView> grades(
            Authentication authentication,
            @RequestParam(required = false) Long classId
    ) {
        return gradesService.loadGrades(authService.requireTeacherOrManage(authentication), classId);
    }

    @PostMapping("/grades")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademyDtos.StudentGradeView createGrade(
            Authentication authentication,
            @Valid @RequestBody AcademyDtos.CreateStudentGradeRequest request
    ) {
        return gradesService.createGrade(authService.requireTeacherOrManage(authentication), request);
    }

    @DeleteMapping("/grades/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteGrade(Authentication authentication, @PathVariable long id) {
        gradesService.deleteGrade(authService.requireTeacherOrManage(authentication), id);
    }
}
