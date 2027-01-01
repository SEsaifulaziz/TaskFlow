package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityLogEntity;
import com.devsaif.task.management.entity.ActivityTargetType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

// H2 has no foreign keys for these columns, so no user or project rows are needed.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ActivityLogRepositoryTest {

    private static final Long PROJECT = 10L;
    private static final Long OTHER_PROJECT = 11L;
    private static final Long ACTOR = 1L;

    @Autowired
    private ActivityLogRepository repository;

    private ActivityLogEntity save(Long projectId, ActivityTargetType type, Long targetId, String summary) {
        return repository.saveAndFlush(ActivityLogEntity.builder()
                .projectId(projectId)
                .actorId(ACTOR)
                .action(ActivityAction.TASK_UPDATED)
                .targetType(type)
                .targetId(targetId)
                .summary(summary)
                .build());
    }

    @Test
    void shouldFillTheCreationTime() {
        assertNotNull(save(PROJECT, ActivityTargetType.TASK, 1L, "first").getCreatedAt());
    }

    @Test
    void shouldReturnTheNewestEntryFirst() {
        save(PROJECT, ActivityTargetType.TASK, 1L, "first");
        save(PROJECT, ActivityTargetType.TASK, 1L, "second");
        save(PROJECT, ActivityTargetType.TASK, 1L, "third");

        Page<ActivityLogEntity> page = repository.findFeed(PROJECT, null, null, PageRequest.of(0, 10));

        assertEquals(3, page.getTotalElements());
        assertEquals("third", page.getContent().get(0).getSummary());
        assertEquals("first", page.getContent().get(2).getSummary());
    }

    @Test
    void shouldNotMixTheHistoryOfTwoProjects() {
        save(PROJECT, ActivityTargetType.TASK, 1L, "mine");
        save(OTHER_PROJECT, ActivityTargetType.TASK, 1L, "theirs");

        Page<ActivityLogEntity> page = repository.findFeed(PROJECT, null, null, PageRequest.of(0, 10));

        assertEquals(1, page.getTotalElements());
        assertEquals("mine", page.getContent().get(0).getSummary());
    }

    @Test
    void shouldReturnOnlyTheHistoryOfOneTask() {
        save(PROJECT, ActivityTargetType.TASK, 1L, "task 1");
        save(PROJECT, ActivityTargetType.TASK, 2L, "task 2");
        // a member with the same number as the task id must not be mixed up with the task
        save(PROJECT, ActivityTargetType.MEMBER, 1L, "member 1");

        Page<ActivityLogEntity> page = repository.findFeed(PROJECT, ActivityTargetType.TASK, 1L, PageRequest.of(0, 10));

        assertEquals(1, page.getTotalElements());
        assertEquals("task 1", page.getContent().get(0).getSummary());
    }

    @Test
    void shouldPageTheFeed() {
        for (int i = 1; i <= 5; i++) {
            save(PROJECT, ActivityTargetType.PROJECT, PROJECT, "entry " + i);
        }

        Page<ActivityLogEntity> second = repository.findFeed(PROJECT, null, null, PageRequest.of(1, 2));

        assertEquals(5, second.getTotalElements());
        assertEquals(3, second.getTotalPages());
        assertEquals("entry 3", second.getContent().get(0).getSummary());
        assertEquals("entry 2", second.getContent().get(1).getSummary());
    }
}
