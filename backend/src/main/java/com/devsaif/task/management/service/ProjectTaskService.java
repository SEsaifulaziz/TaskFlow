package com.devsaif.task.management.service;


import com.devsaif.task.management.dto.request.TaskRequest;
import com.devsaif.task.management.dto.response.ProjectTaskResponse;
import com.devsaif.task.management.dto.response.TrashedTaskResponse;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Tasks inside a project. Every method takes the id of the signed-in user.
 * A user outside the project gets "not found"; a member without the right gets "forbidden".
 * A task id from another project is "not found". An archived project is read-only.
 */
public interface ProjectTaskService {

    ProjectTaskResponse createTask(Long userId, Long projectId, TaskRequest request);

    Page<ProjectTaskResponse> getTasks(Long userId, Long ProjectId, TaskStatus status,
                                       TaskPriority priority, Long assignedTo, Pageable pageable);

    ProjectTaskResponse getTask(Long userId, Long projectId, Long taskId);

    //** Edits title, description, due date and (when sent) priority and status. */
    ProjectTaskResponse updateTask(Long userId, Long ProjectId, Long taskId, TaskRequest request);

    ProjectTaskResponse changeStatus(Long userId, Long projectId, Long taskId, TaskStatus status);

    // assigneeId == null unassigns the task.
    ProjectTaskResponse assignTask(Long userId, Long projectId, Long taskId, Long assigneeId);

    void deleteTask(Long userId, Long projectId, Long taskId);

    // The deleted task of the project, newest deletion first (any number).
    List<TrashedTaskResponse> getTrash(Long userId, Long projectId);

    // Takes the task out of the trash (creator, admin, owner).
    ProjectTaskResponse restoreTask(Long userId, Long projectId, Long taskId);
}
