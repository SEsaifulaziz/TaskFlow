package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.response.MemberResponse;
import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.entity.UserEntity;
import com.devsaif.task.management.exception.BadRequestException;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.exception.ForbiddenOperationException;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.TaskRepository;
import com.devsaif.task.management.repository.UserRepository;
import com.devsaif.task.management.service.ActivityLogService;
import com.devsaif.task.management.service.ProjectAccessService;
import com.devsaif.task.management.service.ProjectMemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ProjectMemberServiceImpl implements ProjectMemberService {

    private final ProjectAccessService  accessService;
    private final ProjectMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final ActivityLogService activityLog;


    @Override
    @Transactional(readOnly = true)
    public List<MemberResponse> getMembers(Long actorId, Long projectId) {
        accessService.requireMember(projectId, actorId);

        List<ProjectMemberEntity> members = memberRepository.findByProjectId(projectId);
        List<Long> userIds = members.stream().map(ProjectMemberEntity::getUserId).toList();
        Map<Long, UserEntity> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));

        return members.stream()
                .sorted(Comparator.comparing(ProjectMemberEntity::getRole)
                        .thenComparing(ProjectMemberEntity::getJoinedAt))
                .map(member -> MemberResponse.of(member, users.get(member.getUserId())))
                .toList();
    }

    @Override
    public MemberResponse changeRole(Long actorId, Long projectId, Long targetUserId, ProjectRole newRole) {
        ProjectMemberEntity actor = accessService.requireMember(projectId, actorId);
        ProjectEntity project = accessService.requireProject(projectId);

        if (!actor.getRole().isOwner()) {
            throw new ForbiddenOperationException("Only the owner can change role");
        }
        requireNotArchived(project);

        if(newRole.isOwner()) {
            throw new BadRequestException("A project has exactly one owner. User transfer-ownership instead");
        }

        ProjectMemberEntity target = findMember(projectId, targetUserId);
        if(target.getRole().isOwner()) {
            throw new ConflictException("The owner's role cannot be changed. Transfer ownership instead");
        }

        target.setRole(newRole);
        ProjectMemberEntity saved = memberRepository.save(target);

        UserEntity user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " +targetUserId+ " not found"));

        activityLog.record(projectId, actorId, ActivityAction.MEMBER_ROLE_CHANGED, ActivityTargetType.MEMBER,
                targetUserId, targetUserId, "changed the role of " + ActivityLogService.USER_PLACEHOLDER + " to " + newRole);
        return MemberResponse.of(saved, user);
    }

    @Override
    public void removeMember(Long actorId, Long projectId, Long targetId) {
        ProjectMemberEntity actor = accessService.requireMember(projectId, actorId);
        ProjectEntity project = accessService.requireProject(projectId);

        boolean leaving = actorId.equals(targetId);
        if(!leaving) {
            requireNotArchived(project);
        }

        ProjectMemberEntity target = findMember(projectId, targetId);
        if(target.getRole().isOwner()) {
            throw new ConflictException("The owner cannot be removed or leave. Transfer ownership first");
        }


        if(!leaving) {
            boolean allowed = actor.getRole().isOwner()
                    || (actor.getRole() == ProjectRole.ADMIN && target.getRole() == ProjectRole.MEMBER);
            if(!allowed) {
                throw new ForbiddenOperationException("You are not allowed to remove this member");
            }
        }

        // The tasks of the member become unassigned first (the database does not allow
        // removing a member who still has tasks assigned).
        taskRepository.unassignTasksOf(projectId, targetId);
        memberRepository.delete(target);
        if (leaving) {
            activityLog.record(projectId, actorId, ActivityAction.MEMBER_LEFT, ActivityTargetType.MEMBER,
                    targetId, null, "left the project");
        } else {
            activityLog.record(projectId, actorId, ActivityAction.MEMBER_REMOVED, ActivityTargetType.MEMBER,
                    targetId, targetId, "removed " + ActivityLogService.USER_PLACEHOLDER + " from the project");
        }
    }

    @Override
    public void transferOwnerShip(Long actorId, Long projectId, Long ownerId) {
        ProjectMemberEntity actor = accessService.requireMember(projectId, actorId);
        ProjectEntity project = accessService.requireProject(projectId);

        if(!actor.getRole().isOwner()) {
            throw new ForbiddenOperationException("Only owner can transfer ownership");
        }
        requireNotArchived(project);

        if(actorId.equals(ownerId)){
            throw new BadRequestException("You are already the owner");
        }
        ProjectMemberEntity newOwner = findMember(projectId, ownerId);

        // Demote first and write it to the database before promoting. The database allows
        // only one owner row per project, so the two changes must happen in this order.
        actor.setRole(ProjectRole.ADMIN);
        memberRepository.saveAndFlush(actor);

        newOwner.setRole(ProjectRole.OWNER);
        memberRepository.save(newOwner);
        activityLog.record(projectId, actorId, ActivityAction.OWNERSHIP_TRANSFERRED, ActivityTargetType.MEMBER,
                ownerId, ownerId, "made " + ActivityLogService.USER_PLACEHOLDER + " the owner of the project");
    }

    private ProjectMemberEntity findMember(Long projectId, Long userId) {
        return memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("The user is not a member of this project"));
    }

    // An archived project is read-only until its owner restores it.
    private void requireNotArchived(ProjectEntity project){
        if(project.isArchived()){
            throw new ConflictException("This project is archived. Restore it first");
        }
    }
}
