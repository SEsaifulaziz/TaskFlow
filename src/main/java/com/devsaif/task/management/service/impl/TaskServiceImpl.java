package com.devsaif.task.management.service.impl;


import com.devsaif.task.management.dto.response.TaskDashboardResponse;
import com.devsaif.task.management.dto.request.TaskRequest;
import com.devsaif.task.management.dto.response.TaskResponse;
import com.devsaif.task.management.dto.response.TrashedTaskResponse;
import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.mapper.TaskMapper;
import com.devsaif.task.management.repository.TaskRepository;
import com.devsaif.task.management.service.TaskService;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@AllArgsConstructor
public class TaskServiceImpl implements TaskService {

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;


    @Override
    public TaskResponse createTask(Long userId, TaskRequest taskRequest) {
        TaskEntity task = taskMapper.toEntity(taskRequest);
        task.setCreatedBy(userId);
        TaskEntity savedTask = taskRepository.save(task);

        return taskMapper.toDto(savedTask);

    }

    @Override
    public Page<TaskResponse> getTasks(
            Long userId,
            TaskStatus status,
            TaskPriority priority,
            Pageable pageable
    ) {
        return taskRepository.findPersonalByFilters(userId, status, priority, pageable)
                .map(taskMapper::toDto);
    }

    @Override
    public TaskResponse getTaskById(Long userId, Long id) {
        return findOwnedTask(userId, id)
                .map(taskMapper::toDto).orElseThrow(() ->
                        new ResourceNotFoundException("Task with id " +id+ " not found"));
    }

    @Override
    public void deleteTask(Long userId, Long id) {
         TaskEntity task =  findOwnedTask(userId, id)
                .orElseThrow(() -> new ResourceNotFoundException("task with id " +id+ " not found"));
         task.moveToTrash(userId);
         taskRepository.save(task);
    }

    @Override
    public List<TrashedTaskResponse> getTrash(Long userId) {
        return taskRepository.findPersonalTrash(userId).stream()
                .map(TrashedTaskResponse::of)
                .toList();
    }

    @Override
    public TaskResponse restoreTask(Long userId, Long id) {
        TaskEntity task = taskRepository.findPersonalTrashed(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " +id+ " not found!"));
        task.restoreFromTrash();
        return taskMapper.toDto(taskRepository.save(task));
    }


    @Override
    public TaskResponse updateTask(Long userId, Long id, TaskRequest taskRequest) {

        TaskEntity taskEntity = findOwnedTask(userId, id)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " +id+ " not found"));

        taskEntity.setDescription(taskRequest.description());
        taskEntity.setDueDate(taskRequest.dueDate());
        taskEntity.setTitle(taskRequest.title());

        if(taskRequest.status() !=null){
            taskEntity.setStatus(taskRequest.status());
        }
        if(taskRequest.priority() !=null){
            taskEntity.setPriority(taskRequest.priority());
        }

        TaskEntity newTask = taskRepository.save(taskEntity);
        return taskMapper.toDto(newTask);
    }

    @Override
    public TaskDashboardResponse getDashBoardStatistics(Long userId) {

        long totalTasks = taskRepository.countByCreatedByAndProjectIdIsNull(userId);

        long completedTasks =
                taskRepository.countByCreatedByAndProjectIdIsNullAndStatus(userId, TaskStatus.COMPLETED);

        long inProgressTasks =
                taskRepository.countByCreatedByAndProjectIdIsNullAndStatus(userId, TaskStatus.IN_PROGRESS);

        long pendingTasks =
                taskRepository.countByCreatedByAndProjectIdIsNullAndStatus(userId, TaskStatus.TODO);

        long highPriorityTasks =
                taskRepository.countByCreatedByAndProjectIdIsNullAndPriority(userId, TaskPriority.HIGH);

        long overdueTasks =
                taskRepository.countByCreatedByAndProjectIdIsNullAndDueDateBeforeAndStatusNot(
                        userId,
                        LocalDate.now(),
                        TaskStatus.COMPLETED
                );
        return new TaskDashboardResponse(
                totalTasks,
                completedTasks,
                inProgressTasks,
                pendingTasks,
                highPriorityTasks,
                overdueTasks
        );
    }


    // A task of another user is treated exactly like a task that does not exist.
    private Optional<TaskEntity> findOwnedTask(Long userId, Long id) {
        return taskRepository.findByIdAndCreatedByAndProjectIdIsNull(id, userId);
    }

}
