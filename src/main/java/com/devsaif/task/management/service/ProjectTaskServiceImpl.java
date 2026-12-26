package com.devsaif.task.management.service;

import com.devsaif.task.management.dto.request.TaskRequest;
import com.devsaif.task.management.dto.response.ProjectTaskResponse;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.TaskEntity;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.mapper.TaskMapper;
import com.devsaif.task.management.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
@Transactional
public class ProjectTaskServiceImpl implements ProjectTaskService {

    private final TaskRepository taskRepository;
    private final ProjectAccessService accessService;
    private final TaskMapper mapper;


    @Override
    public ProjectTaskResponse createTask(Long userId, Long projectId, TaskRequest request) {
        accessService.requireMember(projectId ,userId);
        requireNotArchived(accessService.requireProject(projectId));
        TaskEntity task = mapper.toEntity(request);

        return ProjectTaskResponse.of(taskRepository.save(task));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProjectTaskResponse> getTasks(Long userId, Long ProjectId, TaskStatus status, TaskPriority priority, Long assignedTo, Pageable pageable) {
        accessService.requireMember(ProjectId, userId);
        return taskRepository.findProjectTasks(ProjectId, status, priority, assignedTo, pageable)
                .map(ProjectTaskResponse::of);
    }

    @Override
    public ProjectTaskResponse getTask(Long userId, Long projectId, Long taskId) {
        return null;
    }

    @Override
    public ProjectTaskResponse updateTask(Long userId, Long ProjectId, Long taskId, TaskRequest request) {
        return null;
    }

    @Override
    public ProjectTaskResponse changeStatus(Long userId, Long projectId, Long taskId, TaskStatus status) {
        return null;
    }

    @Override
    public ProjectTaskResponse assignTask(Long userId, Long projectId, Long taskId, Long assigneeId) {
        return null;
    }

    @Override
    public void deleteTask(Long userId, Long projectId, Long taskId) {

    }

    // An archived project is read-only until its owner restores it.
    private void requireNotArchived(ProjectEntity project) {
        if(project.isArchived()) {
            throw new ConflictException("This project is archived. Restore it first");
        }
    }
}
