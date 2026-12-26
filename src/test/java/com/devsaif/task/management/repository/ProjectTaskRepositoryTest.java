package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

// H2 has no foreign keys for these columns (they are plain ids in the entity), so no user or project rows are needed.
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProjectTaskRepositoryTest {

    private static final Long USER = 1L;
    private static final Long OTHER_USER = 2L;
    private static final Long PROJECT = 10L;
    private static final Long OTHER_PROJECT = 11L;

    @Autowired
    private TaskRepository taskRepository;

    private TaskEntity save(String title, Long projectId, Long assignedTo, TaskStatus status, TaskPriority priority) {
        return taskRepository.saveAndFlush(TaskEntity.builder()
                .title(title)
                .status(status)
                .priority(priority)
                .createdBy(USER)
                .projectId(projectId)
                .assignedTo(assignedTo)
                .build());
    }

    @Test
    void shouldKeepProjectTasksOutOfThePersonalQueries() {
        save("personal", null, null, TaskStatus.TODO, TaskPriority.HIGH);
        TaskEntity projectTask = save("in project", PROJECT, null, TaskStatus.TODO, TaskPriority.HIGH);

        Page<TaskEntity> personal = taskRepository.findPersonalByFilters(USER, null, null, PageRequest.of(0, 10));

        assertEquals(1, personal.getTotalElements());
        assertEquals("personal", personal.getContent().get(0).getTitle());
        assertTrue(taskRepository.findByIdAndCreatedByAndProjectIdIsNull(projectTask.getId(), USER).isEmpty());
        assertEquals(1, taskRepository.countByCreatedByAndProjectIdIsNull(USER));
        assertEquals(1, taskRepository.countByCreatedByAndProjectIdIsNullAndPriority(USER, TaskPriority.HIGH));
    }

    @Test
    void shouldListOnlyTheTasksOfOneProject() {
        save("a", PROJECT, null, TaskStatus.TODO, TaskPriority.LOW);
        save("b", PROJECT, null, TaskStatus.TODO, TaskPriority.LOW);
        save("c", OTHER_PROJECT, null, TaskStatus.TODO, TaskPriority.LOW);

        Page<TaskEntity> page = taskRepository.findProjectTasks(PROJECT, null, null, null, PageRequest.of(0, 10));

        assertEquals(2, page.getTotalElements());
    }

    @Test
    void shouldFilterProjectTasksByStatusPriorityAndAssignee() {
        save("todo low", PROJECT, null, TaskStatus.TODO, TaskPriority.LOW);
        save("done high mine", PROJECT, OTHER_USER, TaskStatus.COMPLETED, TaskPriority.HIGH);
        save("todo high mine", PROJECT, OTHER_USER, TaskStatus.TODO, TaskPriority.HIGH);

        assertEquals(1, taskRepository.findProjectTasks(PROJECT, TaskStatus.COMPLETED, null, null,
                PageRequest.of(0, 10)).getTotalElements());
        assertEquals(2, taskRepository.findProjectTasks(PROJECT, null, TaskPriority.HIGH, null,
                PageRequest.of(0, 10)).getTotalElements());
        assertEquals(2, taskRepository.findProjectTasks(PROJECT, null, null, OTHER_USER,
                PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, taskRepository.findProjectTasks(PROJECT, TaskStatus.TODO, TaskPriority.HIGH, OTHER_USER,
                PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    void shouldFindATaskOnlyInItsOwnProject() {
        TaskEntity task = save("a", PROJECT, null, TaskStatus.TODO, TaskPriority.LOW);

        assertTrue(taskRepository.findByIdAndProjectId(task.getId(), PROJECT).isPresent());
        assertTrue(taskRepository.findByIdAndProjectId(task.getId(), OTHER_PROJECT).isEmpty());
    }

    @Test
    void shouldUnassignTheTasksOfAUserInOneProjectOnly() {
        TaskEntity mine = save("mine", PROJECT, OTHER_USER, TaskStatus.TODO, TaskPriority.LOW);
        TaskEntity inOtherProject = save("other project", OTHER_PROJECT, OTHER_USER, TaskStatus.TODO, TaskPriority.LOW);
        TaskEntity notMine = save("not mine", PROJECT, USER, TaskStatus.TODO, TaskPriority.LOW);

        int changed = taskRepository.unassignTasksOf(PROJECT, OTHER_USER);

        assertEquals(1, changed);
        assertNull(taskRepository.findById(mine.getId()).orElseThrow().getAssignedTo());
        assertEquals(OTHER_USER, taskRepository.findById(inOtherProject.getId()).orElseThrow().getAssignedTo());
        assertEquals(USER, taskRepository.findById(notMine.getId()).orElseThrow().getAssignedTo());
    }
}
