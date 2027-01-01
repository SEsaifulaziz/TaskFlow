package com.devsaif.task.management.service;

import com.devsaif.task.management.dto.response.ActivityResponse;
import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityLogEntity;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.entity.UserEntity;
import com.devsaif.task.management.repository.ActivityLogRepository;
import com.devsaif.task.management.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The history of a project. Other services call {@link #record} inside their own transaction, so the history
 * is saved together with the change it describes (both or none).
 */
@Service
@RequiredArgsConstructor
public class ActivityLogService {

    // In a summary this text stands for the name of the related user.
    public static final String USER_PLACEHOLDER = "{user}";

    private final ActivityLogRepository activityRepository;
    private final UserRepository userRepository;
    private final ProjectAccessService accessService;

    @Transactional
    public void record(Long projectId, Long actorId, ActivityAction action, ActivityTargetType targetType,
                       Long targetId, Long relatedUserId, String summary) {
        activityRepository.save(ActivityLogEntity.builder()
                .projectId(projectId)
                .actorId(actorId)
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .relatedUserId(relatedUserId)
                .summary(shorten(summary))
                .build());
    }

    // Any member can read the feed. taskId is optional: with it, only the history of that task.
    @Transactional(readOnly = true)
    public Page<ActivityResponse> getActivity(Long userId, Long projectId, Long taskId, Pageable pageable) {
        accessService.requireMember(projectId, userId);

        Page<ActivityLogEntity> page = activityRepository.findFeed(
                projectId, taskId == null ? null : ActivityTargetType.TASK, taskId, pageable);

        Set<Long> userIds = page.getContent().stream()
                .flatMap(entry -> Stream.of(entry.getActorId(), entry.getRelatedUserId()))
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, String> names = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getName, (a, b) -> a));

        return page.map(entry -> toResponse(entry, names));
    }

    private ActivityResponse toResponse(ActivityLogEntity entry, Map<Long, String> names) {
        String actor = names.getOrDefault(entry.getActorId(), "Someone");
        String related = entry.getRelatedUserId() == null
                ? null
                : names.getOrDefault(entry.getRelatedUserId(), "someone");
        String summary = entry.getSummary().replace(USER_PLACEHOLDER, related == null ? "someone" : related);

        return new ActivityResponse(
                entry.getId(),
                entry.getProjectId(),
                entry.getAction(),
                entry.getTargetType(),
                entry.getTargetId(),
                entry.getActorId(),
                actor,
                entry.getRelatedUserId(),
                related,
                actor + " " + summary,
                entry.getCreatedAt()
        );
    }

    private String shorten(String summary) {
        if (summary.length() <= ActivityLogEntity.MAX_SUMMARY_LENGTH) {
            return summary;
        }
        return summary.substring(0, ActivityLogEntity.MAX_SUMMARY_LENGTH - 3) + "...";
    }
}
