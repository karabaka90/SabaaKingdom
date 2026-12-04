package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.dto.AcademyDtos;
import com.sabaa.quiz.academy.entity.SchoolMemberEntity;
import com.sabaa.quiz.academy.entity.TeacherEntity;
import com.sabaa.quiz.academy.repository.SchoolMemberRepository;
import com.sabaa.quiz.academy.repository.TeacherRepository;
import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.auth.AppUserRepository;
import com.sabaa.quiz.auth.AuthUserType;
import com.sabaa.quiz.service.BillingStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class AcademyTeacherAccountService {

    private final TeacherRepository teacherRepository;
    private final AppUserRepository appUserRepository;
    private final SchoolMemberRepository schoolMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final BillingStore billingStore;

    public AcademyTeacherAccountService(
            TeacherRepository teacherRepository,
            AppUserRepository appUserRepository,
            SchoolMemberRepository schoolMemberRepository,
            PasswordEncoder passwordEncoder,
            BillingStore billingStore
    ) {
        this.teacherRepository = teacherRepository;
        this.appUserRepository = appUserRepository;
        this.schoolMemberRepository = schoolMemberRepository;
        this.passwordEncoder = passwordEncoder;
        this.billingStore = billingStore;
    }

    @Transactional
    public AcademyDtos.TeacherView provisionAccount(
            AcademyTenantContext tenant,
            long teacherId,
            AcademyDtos.ProvisionTeacherAccountRequest request
    ) {
        TeacherEntity teacher = teacherRepository.findBySchoolIdAndId(tenant.school().getId(), teacherId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Enseignant introuvable."));
        String email = request.email().trim().toLowerCase();
        Instant now = Instant.now();

        if (teacher.getAppUser() != null) {
            AppUserEntity existing = teacher.getAppUser();
            existing.setPasswordHash(passwordEncoder.encode(request.password()));
            existing.setUpdatedAt(now);
            appUserRepository.save(existing);
            teacher.setEmail(email);
            return toView(teacherRepository.save(teacher));
        }

        if (appUserRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette adresse e-mail est déjà utilisée.");
        }

        String displayName = teacher.getFirstName() + " " + teacher.getLastName();
        AppUserEntity user = AppUserEntity.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .userType(AuthUserType.SIMPLE_USER)
                .displayName(displayName)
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
                .school(tenant.school())
                .user(user)
                .role(AcademyRole.TEACHER)
                .active(true)
                .createdAt(now)
                .build());

        teacher.setAppUser(user);
        teacher.setEmail(email);
        return toView(teacherRepository.save(teacher));
    }

    private AcademyDtos.TeacherView toView(TeacherEntity t) {
        boolean hasLogin = t.getAppUser() != null;
        String loginEmail = hasLogin ? t.getAppUser().getEmail() : t.getEmail();
        return new AcademyDtos.TeacherView(
                t.getId(),
                t.getFirstName(),
                t.getLastName(),
                t.getEmail(),
                t.getPhone(),
                t.isActive(),
                hasLogin,
                loginEmail
        );
    }
}
