package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.entity.SchoolEntity;
import com.sabaa.quiz.academy.entity.SchoolMemberEntity;
import com.sabaa.quiz.academy.entity.SchoolYearEntity;
import com.sabaa.quiz.academy.entity.TeacherEntity;
import com.sabaa.quiz.academy.repository.SchoolClassRepository;
import com.sabaa.quiz.academy.repository.SchoolMemberRepository;
import com.sabaa.quiz.academy.repository.SchoolRepository;
import com.sabaa.quiz.academy.repository.SchoolYearRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.auth.AppUserRepository;
import com.sabaa.quiz.auth.AuthUserType;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.Year;
import java.util.List;

@Service
public class AcademyAuthService {

    private static final String ROLE_APP_USER = "ROLE_APP_USER";

    private final AcademyProperties properties;
    private final AppUserRepository appUserRepository;
    private final SchoolRepository schoolRepository;
    private final SchoolMemberRepository schoolMemberRepository;
    private final SchoolYearRepository schoolYearRepository;
    private final TeacherRepository teacherRepository;
    private final SchoolClassRepository schoolClassRepository;

    public AcademyAuthService(
            AcademyProperties properties,
            AppUserRepository appUserRepository,
            SchoolRepository schoolRepository,
            SchoolMemberRepository schoolMemberRepository,
            SchoolYearRepository schoolYearRepository,
            TeacherRepository teacherRepository,
            SchoolClassRepository schoolClassRepository
    ) {
        this.properties = properties;
        this.appUserRepository = appUserRepository;
        this.schoolRepository = schoolRepository;
        this.schoolMemberRepository = schoolMemberRepository;
        this.schoolYearRepository = schoolYearRepository;
        this.teacherRepository = teacherRepository;
        this.schoolClassRepository = schoolClassRepository;
    }

    public void requireEnabled() {
        if (!properties.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Balkiss Academy est désactivé.");
        }
    }

    public AppUserEntity requireAppUser(Authentication authentication) {
        requireEnabled();
        if (!isAppJwtUser(authentication)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        }
        return appUserRepository.findByEmailIgnoreCase(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session invalide."));
    }

    @Transactional(readOnly = true)
    public AcademyTenantContext resolveTenant(Authentication authentication) {
        AppUserEntity user = requireAppUser(authentication);
        SchoolEntity school = resolveSchoolForUser(user);
        AcademyRole role = resolveRole(user, school);
        boolean canManage = role == AcademyRole.SCHOOL_ADMIN || role == AcademyRole.SUPER_ADMIN;
        Long teacherId = null;
        List<Long> classIds = List.of();
        if (role == AcademyRole.TEACHER) {
            TeacherEntity teacher = teacherRepository.findByAppUserId(user.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Profil enseignant introuvable pour ce compte."
                    ));
            if (!teacher.getSchool().getId().equals(school.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à cette école.");
            }
            teacherId = teacher.getId();
            classIds = schoolClassRepository.findBySchoolIdAndTeacherIdAndActiveTrue(school.getId(), teacherId).stream()
                    .map(c -> c.getId())
                    .toList();
        }
        return new AcademyTenantContext(school, role, canManage, teacherId, classIds);
    }

    @Transactional(readOnly = true)
    public AcademyTenantContext requireTeacherOrManage(Authentication authentication) {
        AcademyTenantContext tenant = resolveTenant(authentication);
        if (!tenant.canManageSettings() && !tenant.isTeacher()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Espace réservé aux enseignants ou administrateurs.");
        }
        return tenant;
    }

    @Transactional(readOnly = true)
    public AcademyTenantContext requireManageAccess(Authentication authentication) {
        AcademyTenantContext tenant = resolveTenant(authentication);
        if (!tenant.canManageSettings()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Droits administrateur école requis.");
        }
        return tenant;
    }

    public AcademyTenantContext requireSchoolEntityAccess(Authentication authentication, long schoolId) {
        AcademyTenantContext tenant = resolveTenant(authentication);
        if (tenant.school().getId() != schoolId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé à cette école.");
        }
        return tenant;
    }

    private SchoolEntity resolveSchoolForUser(AppUserEntity user) {
        return schoolRepository.findByOwnerUserId(user.getId())
                .or(() -> schoolMemberRepository.findByUserIdAndActiveTrue(user.getId())
                        .flatMap(member -> schoolRepository.findById(member.getSchool().getId())))
                .orElseGet(() -> {
                    if (user.getUserType() != AuthUserType.SCHOOL) {
                        throw new ResponseStatusException(
                                HttpStatus.FORBIDDEN,
                                "Balkiss Academy est réservé aux comptes école, enseignants ou membres invités."
                        );
                    }
                    return bootstrapSchoolForOwner(user);
                });
    }

    private SchoolEntity bootstrapSchoolForOwner(AppUserEntity user) {
        Instant now = Instant.now();
        String name = firstNonBlank(user.getSchoolName(), user.getDisplayName(), user.getEmail());
        SchoolEntity school = SchoolEntity.builder()
                .ownerUser(user)
                .name(name)
                .email(user.getEmail())
                .phone(user.getPhone())
                .addressLine(user.getAddressLine())
                .city(user.getCity())
                .postalCode(user.getPostalCode())
                .country(user.getCountry())
                .website(user.getWebsite())
                .active(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
        school = schoolRepository.save(school);

        schoolMemberRepository.save(SchoolMemberEntity.builder()
                .school(school)
                .user(user)
                .role(AcademyRole.SCHOOL_ADMIN)
                .active(true)
                .createdAt(now)
                .build());

        schoolYearRepository.save(SchoolYearEntity.builder()
                .school(school)
                .label(defaultSchoolYearLabel())
                .active(true)
                .createdAt(now)
                .build());

        return school;
    }

    private AcademyRole resolveRole(AppUserEntity user, SchoolEntity school) {
        if (school.getOwnerUser().getId().equals(user.getId())) {
            return AcademyRole.SCHOOL_ADMIN;
        }
        return schoolMemberRepository.findBySchoolIdAndUserIdAndActiveTrue(school.getId(), user.getId())
                .map(SchoolMemberEntity::getRole)
                .orElse(AcademyRole.SCHOOL_ADMIN);
    }

    private static boolean isAppJwtUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(ROLE_APP_USER::equals);
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return "École";
    }

    static String defaultSchoolYearLabel() {
        int y = Year.now().getValue();
        return y + "-" + (y + 1);
    }
}
