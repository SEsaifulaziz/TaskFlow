package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.request.TaskRequest;
import com.devsaif.task.management.dto.response.ProjectTaskResponse;
import com.devsaif.task.management.dto.response.TrashedTaskResponse;
import com.devsaif.task.management.entity.*;
import com.devsaif.task.management.exception.BadRequestException;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.exception.ForbiddenOperationException;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.mapper.TaskMapper;
import com.devsaif.task.management.repository.TaskRepository;
import com.devsaif.task.management.service.ProjectAccessService;
import com.devsaif.task.management.service.ProjectTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;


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
        task.setTitle(request.title().trim());
        task.setProjectId(projectId);
        task.setCreatedBy(userId);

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
    @Transactional(readOnly = true)
    public ProjectTaskResponse getTask(Long userId, Long projectId, Long taskId) {
        accessService.requireMember(projectId, userId);
        return ProjectTaskResponse.of(findTask(projectId, taskId));
    }

    @Override
    public ProjectTaskResponse updateTask(Long userId, Long ProjectId, Long taskId, TaskRequest request) {
        ProjectMemberEntity member = accessService.requireMember(ProjectId, userId);
        requireNotArchived(accessService.requireProject(ProjectId));
        TaskEntity task = findTask(ProjectId, taskId);

        boolean allowed = member.getRole().canManageProject()
                || userId.equals(task.getCreatedBy())
                ||userId.equals(task.getAssignedTo());

        if(!allowed) {
            throw new ForbiddenOperationException(
                    "Only the creator, the assignee, an admin or the owner can edit this task");
        }

        task.setTitle(request.title().trim());
        task.setDescription(request.description());
        task.setDueDate(request.dueDate());
        if(request.status() != null) {
            task.setStatus(request.status());
        }
        if(request.priority() != null) {
            task.setPriority(request.priority());
        }

        return ProjectTaskResponse.of(taskRepository.save(task));
    }

    @Override
    public ProjectTaskResponse changeStatus(Long userId, Long projectId, Long taskId, TaskStatus status) {
        accessService.requireMember(projectId, userId);
        requireNotArchived(accessService.requireProject(projectId));
        TaskEntity task = findTask(projectId, taskId);

        task.setStatus(status);

        return ProjectTaskResponse.of(taskRepository.save(task));
    }

    @Override
    public ProjectTaskResponse assignTask(Long userId, Long projectId, Long taskId, Long assigneeId) {
        accessService.requireMember(projectId, userId);
        requireNotArchived(accessService.requireProject(projectId));
        TaskEntity task = findTask(projectId, taskId);

        if(assigneeId != null && !accessService.isMember(projectId, assigneeId)) {
            throw new BadRequestException("The assignee must be a member of this project");
        }
        task.setAssignedTo(assigneeId);

        return ProjectTaskResponse.of(taskRepository.save(task));
    }

    @Override
    public void deleteTask(Long userId, Long projectId, Long taskId) {
        ProjectMemberEntity member = accessService.requireMember(projectId, userId);
        requireNotArchived(accessService.requireProject(projectId));
        TaskEntity task = findTask(projectId, taskId);

        boolean allowed = member.getRole().canManageProject() || userId.equals(task.getCreatedBy());
        if (!allowed) {
            throw new ForbiddenOperationException("Only the creator, an admin or the owner can delete this task");
        }
        task.moveToTrash(userId);
        taskRepository.delete(task);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TrashedTaskResponse> getTrash(Long userId, Long projectId) {
        accessService.requireMember(projectId, userId);
        return taskRepository.findProjectTrash(projectId).stream()
                .map(TrashedTaskResponse::of)
                .toList();
    }

    @Override
    public ProjectTaskResponse restoreTask(Long userId, Long projectId, Long taskId) {
        ProjectMemberEntity member = accessService.requireMember(projectId, userId);
        requireNotArchived(accessService.requireProject(projectId));
        TaskEntity task = taskRepository.findProjectTrashed(taskId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id " +taskId+ " is not in the trash"));
        boolean allowed = member.getRole().canManageProject() || userId.equals(task.getCreatedBy());
        if(!allowed) {
            throw new ForbiddenOperationException("Only the creator, an admin or the owner can restore this task");
        }
        task.restoreFromTrash();
        return ProjectTaskResponse.of(taskRepository.save(task));
    }

    // A task id the belongs to another project is treated like a task that doesn't exist.
    private TaskEntity findTask(Long projectId, Long taskId) {
        return taskRepository.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Task with id" +taskId+ " not found!"));
    }

    // An archived project is read-only until its owner restores it.
    private void requireNotArchived(ProjectEntity project) {
        if(project.isArchived()) {
            throw new ConflictException("This project is archived. Restore it first");
        }
    }
}
