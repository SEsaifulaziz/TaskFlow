package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.service.ActivityLogService;
import com.devsaif.task.management.dto.response.ProjectTaskResponse;
import com.devsaif.task.management.dto.response.TrashedTaskResponse;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.exception.ForbiddenOperationException;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.mapper.TaskMapper;
import com.devsaif.task.management.repository.TaskRepository;
import com.devsaif.task.management.service.ProjectAccessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The trash of project tasks: list and restore. (Deleting is tested in ProjectTaskServiceImplTest.)
@ExtendWith(MockitoExtension.class)
class ProjectTaskTrashServiceImplTest {

    private static final Long ACTOR_ID = 7L;
    private static final Long CREATOR_ID = 8L;
    private static final Long PROJECT_ID = 1L;
    private static final Long TASK_ID = 50L;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectAccessService access;

    @Mock
    private TaskMapper mapper;

    @Mock
    private ActivityLogService activityLog;

    @InjectMocks
    private ProjectTaskServiceImpl service;

    private void actorIs(ProjectRole role, boolean archived) {
        ProjectMemberEntity member = ProjectMemberEntity.builder()
                .projectId(PROJECT_ID).userId(ACTOR_ID).role(role).build();
        ProjectEntity project = ProjectEntity.builder()
                .id(PROJECT_ID).name("Website").archived(archived).createdBy(CREATOR_ID).build();
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(member);
        when(access.requireProject(PROJECT_ID)).thenReturn(project);
    }

    private TaskEntity trashedTask(Long createdBy) {
        TaskEntity task = TaskEntity.builder()
                .id(TASK_ID)
                .title("Design the home page")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.MEDIUM)
                .projectId(PROJECT_ID)
                .createdBy(createdBy)
                .build();
        task.moveToTrash(CREATOR_ID);
        when(taskRepository.findProjectTrashed(TASK_ID, PROJECT_ID)).thenReturn(Optional.of(task));
        return task;
    }

    // ---------- list ----------

    @Test
    void shouldLetAnyMemberSeeTheTrash() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenReturn(ProjectMemberEntity.builder().projectId(PROJECT_ID).userId(ACTOR_ID).role(ProjectRole.MEMBER).build());
        TaskEntity task = TaskEntity.builder().id(TASK_ID).title("Old").status(TaskStatus.TODO)
                .priority(TaskPriority.LOW).projectId(PROJECT_ID).createdBy(CREATOR_ID).build();
        task.moveToTrash(CREATOR_ID);
        when(taskRepository.findProjectTrash(PROJECT_ID)).thenReturn(List.of(task));

        List<TrashedTaskResponse> result = service.getTrash(ACTOR_ID, PROJECT_ID);

        assertEquals(1, result.size());
        assertEquals(PROJECT_ID, result.get(0).projectId());
        assertEquals(CREATOR_ID, result.get(0).deletedBy());
    }

    @Test
    void shouldHideTheTrashFromSomeoneOutsideTheProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenThrow(new ResourceNotFoundException("Project with id 1 not found"));

        assertThrows(ResourceNotFoundException.class, () -> service.getTrash(ACTOR_ID, PROJECT_ID));

        verify(taskRepository, never()).findProjectTrash(any());
    }

    // ---------- restore ----------

    @Test
    void shouldLetTheCreatorRestoreTheTask() {
        actorIs(ProjectRole.MEMBER, false);
        TaskEntity task = trashedTask(ACTOR_ID);
        when(taskRepository.save(task)).thenReturn(task);

        ProjectTaskResponse response = service.restoreTask(ACTOR_ID, PROJECT_ID, TASK_ID);

        assertEquals(TASK_ID, response.id());
        assertFalse(task.isDeleted());
        verify(taskRepository).save(task);
        verify(activityLog).record(eq(PROJECT_ID), eq(ACTOR_ID), eq(ActivityAction.TASK_RESTORED),
                eq(ActivityTargetType.TASK), eq(TASK_ID), isNull(), contains("restored task"));
    }

    @Test
    void shouldLetAnAdminRestoreTheTaskOfSomeoneElse() {
        actorIs(ProjectRole.ADMIN, false);
        TaskEntity task = trashedTask(CREATOR_ID);
        when(taskRepository.save(task)).thenReturn(task);

        service.restoreTask(ACTOR_ID, PROJECT_ID, TASK_ID);

        assertFalse(task.isDeleted());
    }

    @Test
    void shouldNotLetAMemberRestoreTheTaskOfSomeoneElse() {
        actorIs(ProjectRole.MEMBER, false);
        TaskEntity task = trashedTask(CREATOR_ID);

        assertThrows(ForbiddenOperationException.class, () -> service.restoreTask(ACTOR_ID, PROJECT_ID, TASK_ID));

        assertTrue(task.isDeleted());
        verify(taskRepository, never()).save(any(TaskEntity.class));
    }

    @Test
    void shouldNotRestoreATaskThatIsNotInTheTrash() {
        actorIs(ProjectRole.OWNER, false);
        when(taskRepository.findProjectTrashed(TASK_ID, PROJECT_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.restoreTask(ACTOR_ID, PROJECT_ID, TASK_ID));
    }

    @Test
    void shouldNotRestoreATaskInAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class, () -> service.restoreTask(ACTOR_ID, PROJECT_ID, TASK_ID));

        verify(taskRepository, never()).save(any(TaskEntity.class));
    }
}
