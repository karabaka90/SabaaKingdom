package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.SchoolEntity;
import com.sabaa.quiz.academy.entity.SchoolLevelEntity;
import com.sabaa.quiz.academy.entity.SchoolSubjectEntity;
import com.sabaa.quiz.academy.entity.SchoolYearEntity;
import com.sabaa.quiz.academy.repository.SchoolLevelRepository;
import com.sabaa.quiz.academy.repository.SchoolSubjectRepository;
import com.sabaa.quiz.academy.repository.SchoolYearRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class AcademySettingsService {

    private final SchoolYearRepository schoolYearRepository;
    private final SchoolLevelRepository schoolLevelRepository;
    private final SchoolSubjectRepository schoolSubjectRepository;

    public AcademySettingsService(
            SchoolYearRepository schoolYearRepository,
            SchoolLevelRepository schoolLevelRepository,
            SchoolSubjectRepository schoolSubjectRepository
    ) {
        this.schoolYearRepository = schoolYearRepository;
        this.schoolLevelRepository = schoolLevelRepository;
        this.schoolSubjectRepository = schoolSubjectRepository;
    }

    public AcademyDtos.AcademySettingsView loadSettings(AcademyTenantContext tenant) {
        long schoolId = tenant.school().getId();
        return new AcademyDtos.AcademySettingsView(
                schoolYearRepository.findBySchoolIdOrderByLabelDesc(schoolId).stream().map(this::toYearView).toList(),
                schoolLevelRepository.findBySchoolIdOrderBySortOrderAscNameAsc(schoolId).stream().map(this::toLevelView).toList(),
                schoolSubjectRepository.findBySchoolIdOrderBySortOrderAscNameAsc(schoolId).stream().map(this::toSubjectView).toList()
        );
    }

    @Transactional
    public AcademyDtos.SchoolYearView createYear(AcademyTenantContext tenant, AcademyDtos.CreateSchoolYearRequest request) {
        SchoolEntity school = tenant.school();
        Instant now = Instant.now();
        boolean active = request.active() || schoolYearRepository.countBySchoolId(school.getId()) == 0;
        if (active) {
            deactivateAllYears(school.getId());
        }
        SchoolYearEntity entity = SchoolYearEntity.builder()
                .school(school)
                .label(request.label().trim())
                .startDate(trimOrNull(request.startDate()))
                .endDate(trimOrNull(request.endDate()))
                .active(active)
                .createdAt(now)
                .build();
        return toYearView(schoolYearRepository.save(entity));
    }

    @Transactional
    public AcademyDtos.SchoolYearView updateYear(
            AcademyTenantContext tenant,
            long yearId,
            AcademyDtos.UpdateSchoolYearRequest request
    ) {
        SchoolYearEntity entity = requireYear(tenant, yearId);
        entity.setLabel(request.label().trim());
        entity.setStartDate(trimOrNull(request.startDate()));
        entity.setEndDate(trimOrNull(request.endDate()));
        if (request.active() && !entity.isActive()) {
            deactivateAllYears(tenant.school().getId());
            entity.setActive(true);
        } else if (!request.active() && entity.isActive()) {
            entity.setActive(false);
        }
        return toYearView(schoolYearRepository.save(entity));
    }

    @Transactional
    public AcademyDtos.SchoolYearView activateYear(AcademyTenantContext tenant, long yearId) {
        SchoolYearEntity entity = requireYear(tenant, yearId);
        deactivateAllYears(tenant.school().getId());
        entity.setActive(true);
        return toYearView(schoolYearRepository.save(entity));
    }

    @Transactional
    public void deleteYear(AcademyTenantContext tenant, long yearId) {
        SchoolYearEntity entity = requireYear(tenant, yearId);
        schoolYearRepository.delete(entity);
    }

    @Transactional
    public AcademyDtos.SchoolLevelView createLevel(
            AcademyTenantContext tenant,
            AcademyDtos.CreateSchoolLevelRequest request
    ) {
        SchoolLevelEntity entity = SchoolLevelEntity.builder()
                .school(tenant.school())
                .name(request.name().trim())
                .sortOrder(request.sortOrder())
                .active(request.active())
                .createdAt(Instant.now())
                .build();
        return toLevelView(schoolLevelRepository.save(entity));
    }

    @Transactional
    public AcademyDtos.SchoolLevelView updateLevel(
            AcademyTenantContext tenant,
            long levelId,
            AcademyDtos.UpdateSchoolLevelRequest request
    ) {
        SchoolLevelEntity entity = requireLevel(tenant, levelId);
        entity.setName(request.name().trim());
        entity.setSortOrder(request.sortOrder());
        entity.setActive(request.active());
        return toLevelView(schoolLevelRepository.save(entity));
    }

    @Transactional
    public void deleteLevel(AcademyTenantContext tenant, long levelId) {
        schoolLevelRepository.delete(requireLevel(tenant, levelId));
    }

    @Transactional
    public AcademyDtos.SchoolSubjectView createSubject(
            AcademyTenantContext tenant,
            AcademyDtos.CreateSchoolSubjectRequest request
    ) {
        SchoolSubjectEntity entity = SchoolSubjectEntity.builder()
                .school(tenant.school())
                .name(request.name().trim())
                .sortOrder(request.sortOrder())
                .active(request.active())
                .createdAt(Instant.now())
                .build();
        return toSubjectView(schoolSubjectRepository.save(entity));
    }

    @Transactional
    public AcademyDtos.SchoolSubjectView updateSubject(
            AcademyTenantContext tenant,
            long subjectId,
            AcademyDtos.UpdateSchoolSubjectRequest request
    ) {
        SchoolSubjectEntity entity = requireSubject(tenant, subjectId);
        entity.setName(request.name().trim());
        entity.setSortOrder(request.sortOrder());
        entity.setActive(request.active());
        return toSubjectView(schoolSubjectRepository.save(entity));
    }

    @Transactional
    public void deleteSubject(AcademyTenantContext tenant, long subjectId) {
        schoolSubjectRepository.delete(requireSubject(tenant, subjectId));
    }

    private void deactivateAllYears(long schoolId) {
        for (SchoolYearEntity y : schoolYearRepository.findBySchoolIdOrderByLabelDesc(schoolId)) {
            if (y.isActive()) {
                y.setActive(false);
                schoolYearRepository.save(y);
            }
        }
    }

    private SchoolYearEntity requireYear(AcademyTenantContext tenant, long yearId) {
        SchoolYearEntity entity = schoolYearRepository.findById(yearId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Année scolaire introuvable."));
        if (!entity.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        return entity;
    }

    private SchoolLevelEntity requireLevel(AcademyTenantContext tenant, long levelId) {
        SchoolLevelEntity entity = schoolLevelRepository.findById(levelId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Niveau introuvable."));
        if (!entity.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        return entity;
    }

    private SchoolSubjectEntity requireSubject(AcademyTenantContext tenant, long subjectId) {
        SchoolSubjectEntity entity = schoolSubjectRepository.findById(subjectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Matière introuvable."));
        if (!entity.getSchool().getId().equals(tenant.school().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé.");
        }
        return entity;
    }

    private AcademyDtos.SchoolYearView toYearView(SchoolYearEntity e) {
        return new AcademyDtos.SchoolYearView(e.getId(), e.getLabel(), e.getStartDate(), e.getEndDate(), e.isActive());
    }

    private AcademyDtos.SchoolLevelView toLevelView(SchoolLevelEntity e) {
        return new AcademyDtos.SchoolLevelView(e.getId(), e.getName(), e.getSortOrder(), e.isActive());
    }

    private AcademyDtos.SchoolSubjectView toSubjectView(SchoolSubjectEntity e) {
        return new AcademyDtos.SchoolSubjectView(e.getId(), e.getName(), e.getSortOrder(), e.isActive());
    }

    private static String trimOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
