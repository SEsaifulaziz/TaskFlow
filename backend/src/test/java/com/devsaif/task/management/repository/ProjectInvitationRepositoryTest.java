package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.InvitationsStatus;
import com.devsaif.task.management.entity.ProjectInvitationEntity;
import com.devsaif.task.management.entity.ProjectRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// H2 has no foreign keys for these columns (they are plain ids in the entity), so no user or project rows are needed.
// The "one pending invitation" unique index exists only in the MySQL migration, so it is not tested here.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProjectInvitationRepositoryTest {

    private static final Long PROJECT = 10L;
    private static final Long OTHER_PROJECT = 11L;
    private static final Long USER = 1L;
    private static final Long OTHER_USER = 2L;
    private static final Long ADMIN = 5L;

    @Autowired
    private ProjectInvitationRepository repository;

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private ProjectInvitationEntity save(Long projectId, Long invitedUserId, InvitationsStatus status, LocalDateTime expiresAt) {
        return repository.saveAndFlush(ProjectInvitationEntity.builder()
                .projectId(projectId)
                .invitedUserId(invitedUserId)
                .invitedBy(ADMIN)
                .role(ProjectRole.MEMBER)
                .status(status)
                .expiresAt(expiresAt)
                .build());
    }

    @Test
    void shouldFillTheCreationTime() {
        ProjectInvitationEntity saved = save(PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));

        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
        assertNull(saved.getRespondedAt());
    }

    @Test
    void shouldFindThePendingInvitationOfAUserInAProject() {
        ProjectInvitationEntity pending = save(PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));
        save(PROJECT, OTHER_USER, InvitationsStatus.PENDING, now().plusDays(7));
        save(OTHER_PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));

        var found = repository.findByProjectIdAndInvitedUserIdAndStatus(PROJECT, USER, InvitationsStatus.PENDING);

        assertTrue(found.isPresent());
        assertEquals(pending.getId(), found.get().getId());
        assertTrue(repository.findByProjectIdAndInvitedUserIdAndStatus(PROJECT, USER, InvitationsStatus.REVOKED).isEmpty());
    }

    @Test
    void shouldNotFindAnInvitationUnderTheWrongProject() {
        ProjectInvitationEntity invitation = save(PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));

        assertTrue(repository.findByIdAndProjectId(invitation.getId(), PROJECT).isPresent());
        assertTrue(repository.findByIdAndProjectId(invitation.getId(), OTHER_PROJECT).isEmpty());
    }

    @Test
    void shouldListOnlyPendingInvitationsThatDidNotRunOut() {
        save(PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));
        save(PROJECT, OTHER_USER, InvitationsStatus.PENDING, now().minusMinutes(1));
        save(PROJECT, 3L, InvitationsStatus.REJECTED, now().plusDays(7));
        save(OTHER_PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));

        List<ProjectInvitationEntity> result = repository
                .findByProjectIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(PROJECT, InvitationsStatus.PENDING, now());

        assertEquals(1, result.size());
        assertEquals(USER, result.get(0).getInvitedUserId());
    }

    @Test
    void shouldListMyPendingInvitationsFromAllProjects() {
        save(PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));
        save(OTHER_PROJECT, USER, InvitationsStatus.PENDING, now().plusDays(7));
        save(PROJECT, OTHER_USER, InvitationsStatus.PENDING, now().plusDays(7));
        save(OTHER_PROJECT, 4L, InvitationsStatus.ACCEPTED, now().plusDays(7));

        List<ProjectInvitationEntity> result = repository
                .findByInvitedUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(USER, InvitationsStatus.PENDING, now());

        assertEquals(2, result.size());
        assertTrue(result.stream().allMatch(invitation -> invitation.getInvitedUserId().equals(USER)));
    }

    @Test
    void shouldShowARunOutInvitationAsExpired() {
        ProjectInvitationEntity old = save(PROJECT, USER, InvitationsStatus.PENDING, now().minusSeconds(1));
        ProjectInvitationEntity fresh = save(PROJECT, OTHER_USER, InvitationsStatus.PENDING, now().plusDays(1));

        assertTrue(old.isExpired(now()));
        assertEquals(InvitationsStatus.EXPIRED, old.effectiveStatus(now()));
        assertFalse(fresh.isExpired(now()));
        assertEquals(InvitationsStatus.PENDING, fresh.effectiveStatus(now()));
    }
}
