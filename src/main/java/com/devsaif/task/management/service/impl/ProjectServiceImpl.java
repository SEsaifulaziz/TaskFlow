package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.ProjectRequest;
import com.devsaif.task.management.dto.ProjectResponse;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.mapper.ProjectMapper;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import com.devsaif.task.management.service.ProjectAccessService;
import com.devsaif.task.management.service.ProjectService;
import lombok.RequiredArgsConstructor;

import java.util.List;


@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAccessService accessService;
    private final ProjectMapper projectMapper;

    @Override
    public ProjectResponse createProject(Long userId, ProjectRequest request) {
        ProjectEntity project = projectMapper.toEntity(request);
        project.setCreatedBy(userId);

        ProjectEntity saved = projectRepository.save(project);

        //The creator becomes the one and only owner. Both rows are saved in the same transaction.
        memberRepository.save(ProjectMemberEntity.builder()
                .projectId(saved.getId())
                .userId(userId)
                .role(ProjectRole.OWNER)
                .build());

        return ProjectResponse.of(saved, ProjectRole.OWNER);
    }

    @Override
    public List<ProjectResponse> getMyProjects(Long userId, Boolean archived) {
        return List.of();
    }

    @Override
    public ProjectResponse getProject(Long userId, Long projectId) {
        return null;
    }

    @Override
    public ProjectResponse updateProject(Long userId, Long ProjectId, ProjectRequest request) {
        return null;
    }

    @Override
    public ProjectResponse archivedProject(Long userId, Long projectId) {
        return null;
    }

    @Override
    public ProjectResponse unarchiveProject(Long userId, Long projectId) {
        return null;
    }
}
