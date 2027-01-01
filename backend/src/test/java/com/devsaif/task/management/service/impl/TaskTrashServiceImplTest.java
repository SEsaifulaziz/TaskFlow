package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.response.TaskResponse;
import com.devsaif.task.management.dto.response.TrashedTaskResponse;
import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.mapper.TaskMapper;
import com.devsaif.task.management.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The trash of personal tasks: list and restore. (Deleting is tested in TaskServiceImplTest.)
@ExtendWith(MockitoExtension.class)
class TaskTrashServiceImplTest {

    private static final Long USER_ID = 7L;
    private static final Long TASK_ID = 3L;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskMapper taskMapper;

    @InjectMocks
    private TaskServiceImpl service;

    private TaskEntity trashedTask() {
        TaskEntity task = TaskEntity.builder()
                .id(TASK_ID)
                .title("Old task")
                .status(TaskStatus.TODO)
                .priority(TaskPriority.LOW)
                .createdBy(USER_ID)
                .build();
        task.moveToTrash(USER_ID);
        return task;
    }

    @Test
    void shouldListTheTrashOfTheUser() {
        when(taskRepository.findPersonalTrash(USER_ID)).thenReturn(List.of(trashedTask()));

        List<TrashedTaskResponse> result = service.getTrash(USER_ID);

        assertEquals(1, result.size());
        assertEquals(TASK_ID, result.get(0).id());
        assertEquals("Old task", result.get(0).title());
        assertNull(result.get(0).projectId());
        assertNotNull(result.get(0).deletedAt());
        assertEquals(USER_ID, result.get(0).deletedBy());
    }

    @Test
    void shouldReturnAnEmptyTrash() {
        when(taskRepository.findPersonalTrash(USER_ID)).thenReturn(List.of());

        assertTrue(service.getTrash(USER_ID).isEmpty());
    }

    @Test
    void shouldRestoreATaskFromTheTrash() {
        TaskEntity task = trashedTask();
        TaskResponse response = new TaskResponse(TASK_ID, "Old task", null, TaskStatus.TODO,
                TaskPriority.LOW, null, LocalDateTime.now());
        when(taskRepository.findPersonalTrashed(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);
        when(taskMapper.toDto(task)).thenReturn(response);

        TaskResponse result = service.restoreTask(USER_ID, TASK_ID);

        assertSame(response, result);
        assertFalse(task.isDeleted());
        assertNull(task.getDeletedBy());
        verify(taskRepository).save(task);
    }

    @Test
    void shouldNotRestoreATaskThatIsNotInTheTrash() {
        when(taskRepository.findPersonalTrashed(TASK_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.restoreTask(USER_ID, TASK_ID));

        verify(taskRepository, never()).save(any(TaskEntity.class));
    }
}