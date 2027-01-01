package com.devsaif.task.management.dto.response;

import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.entity.UserEntity;

import java.time.LocalDateTime;

public record MemberResponse(
        Long userId,
        String name,
        String email,
        ProjectRole role,
        LocalDateTime joinedAt
) {
    public static MemberResponse of(ProjectMemberEntity member, UserEntity user) {
        return new MemberResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                member.getRole(),
                member.getJoinedAt()
        );
    }
}
