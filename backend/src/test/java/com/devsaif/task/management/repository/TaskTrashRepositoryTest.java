package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Deleted tasks must vanish from every normal query and show up only in the trash queries.
// H2 has no foreign keys for these columns, so no user or project rows are needed.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TaskTrashRepositoryTest {

    private static final Long USER = 1L;
    private static final Long OTHER_USER = 2L;
    private static final Long PROJECT = 10L;
    private static final Long OTHER_PROJECT = 11L;

    @Autowired
    private TaskRepository taskRepository;

    private TaskEntity save(Long createdBy, Long projectId, TaskStatus status, boolean deleted) {
        TaskEntity task = TaskEntity.builder()
                .title("Task")
                .status(status)
                .priority(TaskPriority.HIGH)
                .dueDate(LocalDate.of(2020, 1, 1))
                .createdBy(createdBy)
                .projectId(projectId)
                .build();
        if (deleted) {
            task.moveToTrash(createdBy);
        }
        return taskRepository.saveAndFlush(task);
    }

    // ---------- personal ----------

    @Test
    void shouldHideDeletedPersonalTasksFromTheNormalQueries() {
        TaskEntity visible = save(USER, null, TaskStatus.TODO, false);
        TaskEntity deleted = save(USER, null, TaskStatus.TODO, true);

        assertEquals(1, taskRepository.findPersonalByFilters(USER, null, null, PageRequest.of(0, 10)).getTotalElements());
        assertTrue(taskRepository.findByIdAndCreatedByAndProjectIdIsNull(visible.getId(), USER).isPresent());
        assertTrue(taskRepository.findByIdAndCreatedByAndProjectIdIsNull(deleted.getId(), USER).isEmpty());
    }

    @Test
    void shouldNotCountDeletedPersonalTasks() {
        save(USER, null, TaskStatus.TODO, false);
        save(USER, null, TaskStatus.TODO, true);
        save(USER, null, TaskStatus.COMPLETED, true);

        assertEquals(1, taskRepository.countByCreatedByAndProjectIdIsNull(USER));
        assertEquals(1, taskRepository.countByCreatedByAndProjectIdIsNullAndStatus(USER, TaskStatus.TODO));
        assertEquals(0, taskRepository.countByCreatedByAndProjectIdIsNullAndStatus(USER, TaskStatus.COMPLETED));
        assertEquals(1, taskRepository.countByCreatedByAndProjectIdIsNullAndPriority(USER, TaskPriority.HIGH));
        assertEquals(1, taskRepository.countByCreatedByAndProjectIdIsNullAndDueDateBeforeAndStatusNot(
                USER, LocalDate.of(2026, 1, 1), TaskStatus.COMPLETED));
    }

    @Test
    void shouldListOnlyMyDeletedPersonalTasksInTheTrash() {
        TaskEntity mine = save(USER, null, TaskStatus.TODO, true);
        save(USER, null, TaskStatus.TODO, false);
        save(OTHER_USER, null, TaskStatus.TODO, true);
        save(USER, PROJECT, TaskStatus.TODO, true);

        List<TaskEntity> trash = taskRepository.findPersonalTrash(USER);

        assertEquals(1, trash.size());
        assertEquals(mine.getId(), trash.get(0).getId());
    }

    @Test
    void shouldFindATrashedPersonalTaskOnlyForItsOwner() {
        TaskEntity deleted = save(USER, null, TaskStatus.TODO, true);
        TaskEntity visible = save(USER, null, TaskStatus.TODO, false);

        assertTrue(taskRepository.findPersonalTrashed(deleted.getId(), USER).isPresent());
        assertTrue(taskRepository.findPersonalTrashed(deleted.getId(), OTHER_USER).isEmpty());
        assertTrue(taskRepository.findPersonalTrashed(visible.getId(), USER).isEmpty());
    }

    @Test
    void shouldBringARestoredTaskBack() {
        TaskEntity task = save(USER, null, TaskStatus.TODO, true);
        assertTrue(taskRepository.findByIdAndCreatedByAndProjectIdIsNull(task.getId(), USER).isEmpty());

        task.restoreFromTrash();
        taskRepository.saveAndFlush(task);

        assertTrue(taskRepository.findByIdAndCreatedByAndProjectIdIsNull(task.getId(), USER).isPresent());
        assertTrue(taskRepository.findPersonalTrash(USER).isEmpty());
    }

    // ---------- project ----------

    @Test
    void shouldHideDeletedProjectTasksFromTheNormalQueries() {
        TaskEntity visible = save(USER, PROJECT, TaskStatus.TODO, false);
        TaskEntity deleted = save(USER, PROJECT, TaskStatus.TODO, true);

        assertEquals(1, taskRepository.findProjectTasks(PROJECT, null, null, null, PageRequest.of(0, 10)).getTotalElements());
        assertTrue(taskRepository.findByIdAndProjectId(visible.getId(), PROJECT).isPresent());
        assertTrue(taskRepository.findByIdAndProjectId(deleted.getId(), PROJECT).isEmpty());
    }

    @Test
    void shouldListOnlyTheDeletedTasksOfTheProjectInTheTrash() {
        TaskEntity deleted = save(USER, PROJECT, TaskStatus.TODO, true);
        save(USER, PROJECT, TaskStatus.TODO, false);
        save(USER, OTHER_PROJECT, TaskStatus.TODO, true);
        save(USER, null, TaskStatus.TODO, true);

        List<TaskEntity> trash = taskRepository.findProjectTrash(PROJECT);

        assertEquals(1, trash.size());
        assertEquals(deleted.getId(), trash.get(0).getId());
    }

    @Test
    void shouldNotFindATrashedTaskUnderTheWrongProject() {
        TaskEntity deleted = save(USER, PROJECT, TaskStatus.TODO, true);

        assertTrue(taskRepository.findProjectTrashed(deleted.getId(), PROJECT).isPresent());
        assertTrue(taskRepository.findProjectTrashed(deleted.getId(), OTHER_PROJECT).isEmpty());
    }

    @Test
    void shouldStillUnassignTheTasksOfALeavingMemberInTheTrash() {
        TaskEntity deleted = save(USER, PROJECT, TaskStatus.TODO, true);
        deleted.setAssignedTo(5L);
        taskRepository.saveAndFlush(deleted);

        taskRepository.unassignTasksOf(PROJECT, 5L);

        assertNull(taskRepository.findProjectTrashed(deleted.getId(), PROJECT).orElseThrow().getAssignedTo());
    }
}