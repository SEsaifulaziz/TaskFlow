package com.devsaif.task.management.dto.response;

import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityTargetType;

import java.time.LocalDateTime;

public record ActivityResponse(
        Long id,
        Long projectId,
        ActivityAction action,
        ActivityTargetType targetType,
        Long targetId,
        Long actorId,
        String actorName,
        Long relatedUserId,
        String relatedUserName,
        // A ready sentence, for example: Sara assigned task "Design the home page" to Ali
        String message,
        LocalDateTime createdAt
) {
}
