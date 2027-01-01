package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.request.ProjectRequest;
import com.devsaif.task.management.dto.response.ProjectResponse;
import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.exception.ForbiddenOperationException;
import com.devsaif.task.management.mapper.ProjectMapper;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import com.devsaif.task.management.service.ActivityLogService;
import com.devsaif.task.management.service.ProjectAccessService;
import com.devsaif.task.management.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@RequiredArgsConstructor
@Service
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectAccessService accessService;
    private final ProjectMapper projectMapper;
    private final ActivityLogService activityLog;

    @Override
    @Transactional
    public ProjectResponse createProject(Long userId, ProjectRequest request) {
        ProjectEntity project = projectMapper.toEntity(request);
        project.setName(request.name().trim());
        project.setCreatedBy(userId);

        ProjectEntity saved = projectRepository.save(project);

        //The creator becomes the one and only owner. Both rows are saved in the same transaction.
        memberRepository.save(ProjectMemberEntity.builder()
                .projectId(saved.getId())
                .userId(userId)
                .role(ProjectRole.OWNER)
                .build());

        activityLog.record(saved.getId(), userId, ActivityAction.PROJECT_CREATED, ActivityTargetType.PROJECT,
                saved.getId(), null, "created the project \"" + saved.getName() + "\"");
        return ProjectResponse.of(saved, ProjectRole.OWNER);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectResponse> getMyProjects(Long userId, Boolean archived) {

        Map<Long, ProjectRole> roles = memberRepository.findByUserId(userId)
                .stream()
                .collect(Collectors
                        .toMap(
                                ProjectMemberEntity::getProjectId,
                                ProjectMemberEntity::getRole
                        )
                );

        return projectRepository.findAllById(roles.keySet())
                .stream()
                .filter(project -> archived == null || project.isArchived() == archived)
                .sorted(Comparator.comparing(ProjectEntity::getCreatedAt).reversed())
                .map(project -> ProjectResponse.of(project, roles.get(project.getId())))
                .toList();
    }

    @Override
    public ProjectResponse getProject(Long userId, Long projectId) {
        ProjectMemberEntity member = accessService.requireMember(projectId, userId);
        ProjectEntity project = accessService.requireProject(projectId);
        return ProjectResponse.of(project, member.getRole());
    }

    @Override
    @Transactional
    public ProjectResponse updateProject(Long userId, Long projectId, ProjectRequest request) {
        ProjectMemberEntity member = accessService.requireMember(projectId, userId);
        if(!member.getRole().canManageProject()) {
            throw new ForbiddenOperationException("Only the owner or an admin can edit the project");
        }
        ProjectEntity project = accessService.requireProject(projectId);
        requireNotArchived(project);

        project.setName(request.name().trim());
        project.setDescription(request.description());
        ProjectEntity saved = projectRepository.save(project);
        activityLog.record(projectId, userId, ActivityAction.PROJECT_UPDATED, ActivityTargetType.PROJECT,
                projectId, null, "updated the project \"" + saved.getName() + "\"");
        return ProjectResponse.of(saved, member.getRole());
    }

    @Override
    @Transactional
    public ProjectResponse archivedProject(Long userId, Long projectId) {
        ProjectMemberEntity member = requireOwner(projectId, userId, "Only the owner can archive the project");
        ProjectEntity project = accessService.requireProject(projectId);
        if (project.isArchived()){
            throw new ConflictException("The project is already archived");
        }
        project.setArchived(true);
        project.setArchivedAt(LocalDateTime.now(ZoneOffset.UTC));
        ProjectEntity saved = projectRepository.save(project);
        activityLog.record(projectId, userId, ActivityAction.PROJECT_ARCHIVED, ActivityTargetType.PROJECT,
                projectId, null, "archived the project");
        return ProjectResponse.of(saved, member.getRole());
    }

    @Override
    @Transactional
    public ProjectResponse unarchiveProject(Long userId, Long projectId) {
        ProjectMemberEntity member = requireOwner(projectId, userId, "Only the owner can restore the project");
        ProjectEntity project = accessService.requireProject(projectId);
        if(!project.isArchived()){
            throw new ConflictException("The project is not archived");
        }
        project.setArchived(false);
        project.setArchivedAt(null);
        ProjectEntity saved = projectRepository.save(project);
        activityLog.record(projectId, userId, ActivityAction.PROJECT_RESTORED, ActivityTargetType.PROJECT,
                projectId, null, "restored the project");
        return ProjectResponse.of(saved, member.getRole());
    }


    private ProjectMemberEntity requireOwner(Long projectId, Long userId, String message){
        ProjectMemberEntity member = accessService.requireMember(projectId, userId);
        if(!member.getRole().isOwner()){
            throw new ForbiddenOperationException(message);
        }
        return member;
    }

    // An archived project is read-only until its owner restores it.
    private void requireNotArchived(ProjectEntity project){
        if(project.isArchived()){
            throw new ConflictException("This project is archived. Restore it first");
        }
    }
}
