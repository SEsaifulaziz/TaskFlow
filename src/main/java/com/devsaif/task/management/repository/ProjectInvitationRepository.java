package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.InvitationsStatus;
import com.devsaif.task.management.entity.ProjectInvitationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectInvitationRepository extends JpaRepository<ProjectInvitationEntity, Long> {

    // The pending invitation of one user in one project (there is at most one).
    Optional<ProjectInvitationEntity> findByProjectIdAndInvitedUserIdAndStatus(
            Long projectId, Long invitedUserId, InvitationsStatus status);

    // The id is always combined with the project id, so an id of another project gives "not found".
    Optional<ProjectInvitationEntity> findByIdAndProjectId(Long id, Long projectId);

    // Pending invitations of a project that have not run out yet.
    List<ProjectInvitationEntity> findByProjectIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            Long projectId, InvitationsStatus status, LocalDateTime now);

    // Pending invitations waiting for this user that have not run out yet.
    List<ProjectInvitationEntity> findByInvitedUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            Long invitedUserId, InvitationsStatus status, LocalDateTime now);
}
