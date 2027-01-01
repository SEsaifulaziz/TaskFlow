package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.mapper.TaskMapper;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.service.ActivityLogService;
import com.devsaif.task.management.dto.request.TaskRequest;
import com.devsaif.task.management.dto.response.ProjectTaskResponse;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import com.devsaif.task.management.exception.BadRequestException;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.exception.ForbiddenOperationException;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.repository.TaskRepository;
import com.devsaif.task.management.service.ProjectAccessService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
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

@ExtendWith(MockitoExtension.class)
public class ProjectTaskServiceImplTest {

    private static final Long ACTOR_ID = 7L;
    private static final Long CREATOR_ID = 8L;
    private static final Long ASSIGNEE_ID = 9L;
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

    // Makes the signed-in user (ACTOR_ID) a member with the given role of an active or archived project.
    private void actorIs(ProjectRole role, boolean archived) {
        ProjectMemberEntity member = ProjectMemberEntity.builder()
                .projectId(PROJECT_ID).userId(ACTOR_ID).role(role).build();
        ProjectEntity project = ProjectEntity.builder()
                .id(PROJECT_ID).name("Website").archived(archived).createdBy(CREATOR_ID).build();
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(member);
        when(access.requireProject(PROJECT_ID)).thenReturn(project);
    }

    private void actorIs(ProjectRole role) {
        actorIs(role, false);
    }

    private TaskEntity task(Long createdBy, Long assignedTo) {
        TaskEntity task = TaskEntity.builder()
                .id(TASK_ID)
                .title("Design the home page")
                .description("first draft")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.MEDIUM)
                .projectId(PROJECT_ID)
                .createdBy(createdBy)
                .assignedTo(assignedTo)
                .build();
        when(taskRepository.findByIdAndProjectId(TASK_ID, PROJECT_ID)).thenReturn(Optional.of(task));
        return task;
    }

    private TaskRequest request(String title) {
        return new TaskRequest(title, "new text", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, LocalDate.of(2027, 1, 15));
    }

    // ---------- create ----------

    @Test
    void shouldLetAnyMemberCreateATaskInTheProject() {
        actorIs(ProjectRole.MEMBER);
        when(mapper.toEntity(any(TaskRequest.class)))
                .thenAnswer(invocation -> {
                    TaskRequest request = invocation.getArgument(0);

                    return TaskEntity.builder()
                            .title(request.title())
                            .description(request.description())
                            .status(request.status())
                            .priority(request.priority())
                            .dueDate(request.dueDate())
                            .build();
                });

        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectTaskResponse response = service.createTask(ACTOR_ID, PROJECT_ID, request("  Write tests "));

        ArgumentCaptor<TaskEntity> captor = ArgumentCaptor.forClass(TaskEntity.class);
        verify(taskRepository).save(captor.capture());
        assertEquals("Write tests", captor.getValue().getTitle());
        assertEquals(PROJECT_ID, captor.getValue().getProjectId());
        assertEquals(ACTOR_ID, captor.getValue().getCreatedBy());
        assertNull(captor.getValue().getAssignedTo());
        assertEquals(PROJECT_ID, response.projectId());
        verify(activityLog).record(eq(PROJECT_ID), eq(ACTOR_ID), eq(ActivityAction.TASK_CREATED),
                eq(ActivityTargetType.TASK), any(), isNull(), contains("Write tests"));
    }

    @Test
    void shouldNotCreateTasksForSomeoneOutsideTheProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenThrow(new ResourceNotFoundException("Project with id 1 not found"));

        assertThrows(ResourceNotFoundException.class,
                () -> service.createTask(ACTOR_ID, PROJECT_ID, request("Write tests")));

        verify(taskRepository, never()).save(any(TaskEntity.class));
    }

    @Test
    void shouldNotCreateTasksInAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class, () -> service.createTask(ACTOR_ID, PROJECT_ID, request("Write tests")));

        verify(taskRepository, never()).save(any(TaskEntity.class));
    }

    // ---------- list and view ----------

    @Test
    void shouldListTheTasksOfTheProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(
                ProjectMemberEntity.builder().projectId(PROJECT_ID).userId(ACTOR_ID).role(ProjectRole.MEMBER).build());
        Pageable pageable = PageRequest.of(0, 10);
        TaskEntity entity = TaskEntity.builder().id(TASK_ID).title("a").projectId(PROJECT_ID).createdBy(CREATOR_ID).build();
        when(taskRepository.findProjectTasks(PROJECT_ID, TaskStatus.TODO, null, ASSIGNEE_ID, pageable))
                .thenReturn(new PageImpl<>(List.of(entity), pageable, 1));

        Page<ProjectTaskResponse> page =
                service.getTasks(ACTOR_ID, PROJECT_ID, TaskStatus.TODO, null, ASSIGNEE_ID, pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals(TASK_ID, page.getContent().get(0).id());
    }

    @Test
    void shouldNotListTasksForSomeoneOutsideTheProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenThrow(new ResourceNotFoundException("Project with id 1 not found"));

        assertThrows(ResourceNotFoundException.class,
                () -> service.getTasks(ACTOR_ID, PROJECT_ID, null, null, null, PageRequest.of(0, 10)));
    }

    @Test
    void shouldReturnATaskOfTheProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(
                ProjectMemberEntity.builder().projectId(PROJECT_ID).userId(ACTOR_ID).role(ProjectRole.MEMBER).build());
        task(CREATOR_ID, null);

        assertEquals(TASK_ID, service.getTask(ACTOR_ID, PROJECT_ID, TASK_ID).id());
    }

    @Test
    void shouldReportNotFoundForATaskOfAnotherProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(
                ProjectMemberEntity.builder().projectId(PROJECT_ID).userId(ACTOR_ID).role(ProjectRole.OWNER).build());
        when(taskRepository.findByIdAndProjectId(TASK_ID, PROJECT_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getTask(ACTOR_ID, PROJECT_ID, TASK_ID));
    }

    // ---------- update ----------

    @Test
    void shouldLetTheCreatorEditTheTask() {
        actorIs(ProjectRole.MEMBER);
        TaskEntity task = task(ACTOR_ID, null);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectTaskResponse response = service.updateTask(ACTOR_ID, PROJECT_ID, TASK_ID, request(" New title "));

        assertEquals("New title", response.title());
        assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
        assertEquals(TaskPriority.HIGH, task.getPriority());
    }

    @Test
    void shouldLetTheAssigneeEditTheTask() {
        actorIs(ProjectRole.MEMBER);
        task(CREATOR_ID, ACTOR_ID);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("New title", service.updateTask(ACTOR_ID, PROJECT_ID, TASK_ID, request("New title")).title());
    }

    @Test
    void shouldLetAnAdminEditTheTaskOfSomeoneElse() {
        actorIs(ProjectRole.ADMIN);
        task(CREATOR_ID, null);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals("New title", service.updateTask(ACTOR_ID, PROJECT_ID, TASK_ID, request("New title")).title());
    }

    @Test
    void shouldKeepStatusAndPriorityWhenTheyAreOmittedInAnUpdate() {
        actorIs(ProjectRole.OWNER);
        TaskEntity task = task(CREATOR_ID, null);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.updateTask(ACTOR_ID, PROJECT_ID, TASK_ID, new TaskRequest("New title", null, null, null, null));

        assertEquals(TaskStatus.TODO, task.getStatus());
        assertEquals(TaskPriority.MEDIUM, task.getPriority());
    }

    @Test
    void shouldNotLetAnUnrelatedMemberEditTheTask() {
        actorIs(ProjectRole.MEMBER);
        task(CREATOR_ID, ASSIGNEE_ID);

        assertThrows(ForbiddenOperationException.class,
                () -> service.updateTask(ACTOR_ID, PROJECT_ID, TASK_ID, request("New title")));

        verify(taskRepository, never()).save(any(TaskEntity.class));
    }

    @Test
    void shouldNotEditATaskInAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class,
                () -> service.updateTask(ACTOR_ID, PROJECT_ID, TASK_ID, request("New title")));
    }

    // ---------- status ----------

    @Test
    void shouldLetAnyMemberChangeTheStatus() {
        actorIs(ProjectRole.MEMBER);
        TaskEntity task = task(CREATOR_ID, ASSIGNEE_ID);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectTaskResponse response = service.changeStatus(ACTOR_ID, PROJECT_ID, TASK_ID, TaskStatus.COMPLETED);

        assertEquals(TaskStatus.COMPLETED, response.status());
        assertEquals(TaskStatus.COMPLETED, task.getStatus());
    }

    @Test
    void shouldNotChangeTheStatusInAnArchivedProject() {
        actorIs(ProjectRole.MEMBER, true);

        assertThrows(ConflictException.class,
                () -> service.changeStatus(ACTOR_ID, PROJECT_ID, TASK_ID, TaskStatus.COMPLETED));
    }

    // ---------- assign ----------

    @Test
    void shouldAssignTheTaskToAProjectMember() {
        actorIs(ProjectRole.MEMBER);
        TaskEntity task = task(CREATOR_ID, null);
        when(access.isMember(PROJECT_ID, ASSIGNEE_ID)).thenReturn(true);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectTaskResponse response = service.assignTask(ACTOR_ID, PROJECT_ID, TASK_ID, ASSIGNEE_ID);

        assertEquals(ASSIGNEE_ID, response.assignedTo());
        assertEquals(ASSIGNEE_ID, task.getAssignedTo());
        verify(activityLog).record(eq(PROJECT_ID), eq(ACTOR_ID), eq(ActivityAction.TASK_ASSIGNED),
                eq(ActivityTargetType.TASK), eq(TASK_ID), eq(ASSIGNEE_ID), contains("{user}"));
    }

    @Test
    void shouldNotAssignTheTaskToSomeoneOutsideTheProject() {
        actorIs(ProjectRole.MEMBER);
        task(CREATOR_ID, null);
        when(access.isMember(PROJECT_ID, ASSIGNEE_ID)).thenReturn(false);

        assertThrows(BadRequestException.class,
                () -> service.assignTask(ACTOR_ID, PROJECT_ID, TASK_ID, ASSIGNEE_ID));

        verify(taskRepository, never()).save(any(TaskEntity.class));
    }

    @Test
    void shouldUnassignTheTaskWhenTheAssigneeIsNull() {
        actorIs(ProjectRole.MEMBER);
        TaskEntity task = task(CREATOR_ID, ASSIGNEE_ID);
        when(taskRepository.save(any(TaskEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectTaskResponse response = service.assignTask(ACTOR_ID, PROJECT_ID, TASK_ID, null);

        assertNull(response.assignedTo());
        assertNull(task.getAssignedTo());
    }

    @Test
    void shouldNotAssignTasksInAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class,
                () -> service.assignTask(ACTOR_ID, PROJECT_ID, TASK_ID, ASSIGNEE_ID));
    }

    // ---------- delete ----------

    @Test
    void shouldLetTheCreatorDeleteTheTask() {
        actorIs(ProjectRole.MEMBER);
        TaskEntity task = task(ACTOR_ID, null);

        service.deleteTask(ACTOR_ID, PROJECT_ID, TASK_ID);

        // the task goes to the trash, the row stays
        assertTrue(task.isDeleted());
        assertEquals(ACTOR_ID, task.getDeletedBy());
        verify(taskRepository).save(task);
        verify(activityLog).record(eq(PROJECT_ID), eq(ACTOR_ID), eq(ActivityAction.TASK_DELETED),
                eq(ActivityTargetType.TASK), eq(TASK_ID), isNull(), contains("Design the home page"));
        verify(taskRepository, never()).delete(any(TaskEntity.class));
    }

    @Test
    void shouldLetAnAdminDeleteTheTaskOfSomeoneElse() {
        actorIs(ProjectRole.ADMIN);
        TaskEntity task = task(CREATOR_ID, null);

        service.deleteTask(ACTOR_ID, PROJECT_ID, TASK_ID);

        assertTrue(task.isDeleted());
        verify(taskRepository).save(task);
    }

    @Test
    void shouldNotLetTheAssigneeDeleteTheTask() {
        actorIs(ProjectRole.MEMBER);
        TaskEntity task = task(CREATOR_ID, ACTOR_ID);

        assertThrows(ForbiddenOperationException.class, () -> service.deleteTask(ACTOR_ID, PROJECT_ID, TASK_ID));

        assertFalse(task.isDeleted());
        verify(taskRepository, never()).save(any(TaskEntity.class));
        verify(activityLog, never()).record(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldNotDeleteATaskInAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class, () -> service.deleteTask(ACTOR_ID, PROJECT_ID, TASK_ID));
    }
}

