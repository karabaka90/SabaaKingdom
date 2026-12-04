package com.sabaa.quiz.academy;

import com.sabaa.quiz.academy.entity.SchoolEntity;

import java.util.List;

/**
 * Contexte locataire résolu pour la requête courante.
 */
public record AcademyTenantContext(
        SchoolEntity school,
        AcademyRole role,
        boolean canManageSettings,
        Long teacherId,
        List<Long> assignedClassIds
) {
    public boolean isTeacher() {
        return role == AcademyRole.TEACHER;
    }

    public boolean canAccessAllClasses() {
        return canManageSettings;
    }

    public boolean canAccessClass(long classId) {
        if (canManageSettings) {
            return true;
        }
        return assignedClassIds != null && assignedClassIds.contains(classId);
    }

    public List<Long> effectiveClassFilter(Long requestedClassId) {
        if (canManageSettings) {
            return requestedClassId != null ? List.of(requestedClassId) : List.of();
        }
        if (assignedClassIds == null || assignedClassIds.isEmpty()) {
            return List.of(-1L);
        }
        if (requestedClassId == null) {
            return assignedClassIds;
        }
        return assignedClassIds.contains(requestedClassId) ? List.of(requestedClassId) : List.of(-1L);
    }
}
