package com.devsaif.task.management.dto.response;

import com.devsaif.task.management.entity.InvitationsStatus;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectInvitationEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.entity.UserEntity;

import java.time.LocalDateTime;

public record InvitationResponse(
        Long id,
        Long projectId,
        String projectName,
        Long invitedUserId,
        String invitedEmail,
        Long invitedById,
        String invitedByName,
        ProjectRole role,
        InvitationsStatus status,
        LocalDateTime expiresAt,
        LocalDateTime createdAt
) {
    public static InvitationResponse of(ProjectInvitationEntity invitation, ProjectEntity project,
                                        UserEntity invitedUser, UserEntity invitedBy, LocalDateTime now) {
        return new InvitationResponse(
                invitation.getId(),
                project.getId(),
                project.getName(),
                invitedUser.getId(),
                invitedUser.getEmail(),
                invitedBy.getId(),
                invitedBy.getName(),
                invitation.getRole(),
                invitation.effectiveStatus(now),
                invitation.getExpiresAt(),
                invitation.getCreatedAt()
        );
    }
}
