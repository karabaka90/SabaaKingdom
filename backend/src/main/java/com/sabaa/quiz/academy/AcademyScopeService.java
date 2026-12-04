package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.entity.SchoolClassEntity;
import com.sabaa.quiz.academy.entity.StudentEntity;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.StudentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AcademyScopeService {

    private final SchoolClassRepository schoolClassRepository;
    private final StudentRepository studentRepository;

    public AcademyScopeService(SchoolClassRepository schoolClassRepository, StudentRepository studentRepository) {
        this.schoolClassRepository = schoolClassRepository;
        this.studentRepository = studentRepository;
    }

    public void requireClassAccess(AcademyTenantContext tenant, long classId) {
        if (!tenant.canAccessClass(classId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à cette classe.");
        }
        SchoolClassEntity schoolClass = schoolClassRepository.findById(classId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Classe introuvable."));
        if (!schoolClass.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
    }

    public void requireStudentAccess(AcademyTenantContext tenant, StudentEntity student) {
        if (!student.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        if (tenant.canManageSettings()) {
            return;
        }
        Long classId = student.getSchoolClass() != null ? student.getSchoolClass().getId() : null;
        if (classId == null || !tenant.canAccessClass(classId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à cet élève.");
        }
    }

    public List<SchoolClassEntity> visibleClasses(AcademyTenantContext tenant) {
        long schoolId = tenant.school().getId();
        if (tenant.canManageSettings()) {
            return schoolClassRepository.findBySchoolIdOrderByNameAsc(schoolId);
        }
        if (tenant.teacherId() == null) {
            return List.of();
        }
        return schoolClassRepository.findBySchoolIdAndTeacherIdAndActiveTrue(schoolId, tenant.teacherId());
    }

    public List<StudentEntity> visibleStudents(AcademyTenantContext tenant, Long classIdFilter) {
        long schoolId = tenant.school().getId();
        List<StudentEntity> all = studentRepository.findBySchoolIdOrderByLastNameAscFirstNameAsc(schoolId);
        if (tenant.canManageSettings()) {
            if (classIdFilter == null) {
                return all;
            }
            return all.stream()
                    .filter(s -> s.getSchoolClass() != null && s.getSchoolClass().getId().equals(classIdFilter))
                    .toList();
        }
        List<Long> allowed = tenant.effectiveClassFilter(classIdFilter);
        return all.stream()
                .filter(s -> s.getSchoolClass() != null && allowed.contains(s.getSchoolClass().getId()))
                .toList();
    }
}
