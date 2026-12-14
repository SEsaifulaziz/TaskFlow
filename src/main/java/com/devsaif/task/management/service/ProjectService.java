package com.devsaif.task.management.service;

import com.devsaif.task.management.dto.request.ProjectRequest;
import com.devsaif.task.management.dto.response.ProjectResponse;

import java.util.List;

public interface ProjectService {

    ProjectResponse createProject(Long userId, ProjectRequest request);

    // the project the user belongs to. archived = null returns both active and archived ones.
    List<ProjectResponse> getMyProjects(Long userId, Boolean archived);

    ProjectResponse getProject(Long userId, Long projectId);

    ProjectResponse updateProject(Long userId, Long projectId, ProjectRequest request);

    ProjectResponse archivedProject(Long userId, Long projectId);

    ProjectResponse unarchiveProject(Long userId, Long projectId);

}
