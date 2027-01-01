package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.request.InviteRequest;
import com.devsaif.task.management.dto.response.InvitationResponse;
import com.devsaif.task.management.dto.response.MemberResponse;
import com.devsaif.task.management.entity.*;
import com.devsaif.task.management.exception.BadRequestException;
import com.devsaif.task.management.exception.ConflictException;
import com.devsaif.task.management.exception.ForbiddenOperationException;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.repository.ProjectInvitationRepository;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import com.devsaif.task.management.repository.UserRepository;
import com.devsaif.task.management.service.ActivityLogService;
import com.devsaif.task.management.service.ProjectAccessService;
import com.devsaif.task.management.service.ProjectInvitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;


@RequiredArgsConstructor
@Service
@Transactional
public class ProjectInvitationServiceImpl implements ProjectInvitationService {

    static final long VALID_DAYS = 7;

    private final ProjectAccessService accessService;
    private final ProjectInvitationRepository invitationRepository;
    private final ProjectMemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLog;

    @Override
    public InvitationResponse invite(Long actorId, Long projectId, InviteRequest request) {
        ProjectMemberEntity actor = accessService.requireMember(projectId, actorId);
        ProjectEntity project = accessService.requireProject(projectId);

        if(!actor.getRole().canManageProject()){
            throw new ForbiddenOperationException("Only the owner or an admin can invite people");
        }
        requireNotArchived(project);

        ProjectRole role = request.role() == null ? ProjectRole.MEMBER : request.role();
        if(role.isOwner()){
            throw new BadRequestException("A project has exactly onw owner. Use transfer-ownership instead");
        }
        if (role == ProjectRole.ADMIN && !actor.getRole().isOwner()) {
            throw new ForbiddenOperationException("Only owner can invite an admin");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserEntity invited = userRepository.findByEmail(email)
                .filter(UserEntity::isEnabled)
                .orElseThrow(() -> new ResourceNotFoundException("No active user with email " +email));

        if(memberRepository.existsByProjectIdAndUserId(projectId, invited.getId())){
            throw new ConflictException("The user is already a member of this project");
        }

        LocalDateTime now = now();
        invitationRepository
                .findByProjectIdAndInvitedUserIdAndStatus(projectId, invited.getId(), InvitationsStatus.PENDING)
                .ifPresent(existing -> {
                    if(!existing.isExpired(now)) {
                        throw new ConflictException("the user is already has a pending invitation to this project");
                    }
                    // The old one ran out. Close it (and write it) so the new can take its place.
                    existing.setStatus(InvitationsStatus.EXPIRED);
                    existing.setRespondedAt(now);
                    invitationRepository.saveAndFlush(existing);
                });

        ProjectInvitationEntity saved = invitationRepository.save(ProjectInvitationEntity.builder()
                .projectId(projectId)
                .invitedUserId(invited.getId())
                .invitedBy(actorId)
                .role(role)
                .expiresAt(now.plusDays(VALID_DAYS))
                .build());

        UserEntity inviter = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " +actorId+ " not found!"));
        activityLog.record(projectId, actorId, ActivityAction.MEMBER_INVITED, ActivityTargetType.INVITATION,
                saved.getId(), invited.getId(), "invited " + ActivityLogService.USER_PLACEHOLDER + " as " + role);
        return InvitationResponse.of(saved, project, invited, inviter, now);
    }


    @Override
    @Transactional(readOnly = true)
    public List<InvitationResponse> getProjectInvitations(Long actorId, Long projectId) {
        ProjectMemberEntity actor = accessService.requireMember(projectId, actorId);
        ProjectEntity project = accessService.requireProject(projectId);
        if(!actor.getRole().canManageProject()){
            throw new ForbiddenOperationException("Only the owner or an admin can see the invitations");
        }

        LocalDateTime now  = now();
        List<ProjectInvitationEntity> invitations = invitationRepository
                .findByProjectIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(projectId, InvitationsStatus.PENDING, now);
        return toResponses(invitations, Map.of(projectId, project), now);
    }

    @Override
    public void revoke(Long actorId, Long projectId, Long invitationId) {
        ProjectMemberEntity actor = accessService.requireMember(projectId, actorId);
        if(!actor.getRole().canManageProject()) {
            throw new ForbiddenOperationException("Only the owner or an admin can revoke an invitation");
        }


        ProjectInvitationEntity invitation = invitationRepository.findByIdAndProjectId(invitationId, projectId)
                .orElseThrow(() -> invitationNotFound(invitationId));
        requireOpen(invitation, now());

        invitation.setStatus(InvitationsStatus.REVOKED);
        invitation.setRespondedAt(now());
        invitationRepository.save(invitation);
        activityLog.record(projectId, actorId, ActivityAction.INVITATION_REVOKED, ActivityTargetType.INVITATION,
                invitation.getId(), invitation.getInvitedUserId(), "revoked the invitation of " + ActivityLogService.USER_PLACEHOLDER);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitationResponse> getMyInvitations(Long userId) {
        LocalDateTime now = now();
        List<ProjectInvitationEntity> invitations =  invitationRepository
                .findByInvitedUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(userId, InvitationsStatus.PENDING, now);;

        List<Long> projectIds = invitations.stream().map(ProjectInvitationEntity::getProjectId).distinct().toList();
        Map<Long, ProjectEntity> projects = projectRepository.findAllById(projectIds).stream()
                .collect(Collectors.toMap(ProjectEntity::getId, Function.identity()));
        return toResponses(invitations, projects, now);
    }

    @Override
    public MemberResponse accept(Long userId, Long invitationId) {
        ProjectInvitationEntity invitation = findMine(userId, invitationId);
        LocalDateTime now  = now();
        requireOpen(invitation, now);

        ProjectEntity project = accessService.requireProject(invitation.getProjectId());
        requireNotArchived(project);

        UserEntity user = userRepository.findById(userId)
                .filter(UserEntity::isEnabled)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " +userId+ " not found!"));
        if(memberRepository.existsByProjectIdAndUserId(project.getId(), userId)) {
            throw new ConflictException("You are already a member of this project");
        }

        ProjectMemberEntity member = memberRepository.save(ProjectMemberEntity.builder()
                .projectId(project.getId())
                .userId(userId)
                .role(invitation.getRole())
                .build());

        invitation.setStatus(InvitationsStatus.ACCEPTED);
        invitation.setRespondedAt(now);
        invitationRepository.save(invitation);

        activityLog.record(project.getId(), userId, ActivityAction.MEMBER_JOINED, ActivityTargetType.MEMBER,
                userId, null, "joined the project as " + invitation.getRole());
        return MemberResponse.of(member, user);
    }

    @Override
    public void reject(Long userId, Long invitationId) {
        ProjectInvitationEntity invitation = findMine(userId, invitationId);
        LocalDateTime now = now();
        requireOpen(invitation, now);

        invitation.setStatus(InvitationsStatus.REJECTED);
        invitation.setRespondedAt(now);
        invitationRepository.save(invitation);
        activityLog.record(invitation.getProjectId(), userId, ActivityAction.INVITATION_REJECTED, ActivityTargetType.INVITATION,
                invitation.getId(), null, "rejected the invitation to join the project");
    }


    //Somebody else's invitation looks like it does not exist.
    private ProjectInvitationEntity findMine(Long userId, Long invitationId){
        return invitationRepository.findById(invitationId)
                .filter(invitation -> invitation.getInvitedUserId().equals(userId))
                .orElseThrow(() -> invitationNotFound(invitationId));
    }

    private List<InvitationResponse> toResponses(List<ProjectInvitationEntity> invitations,
                                                 Map<Long, ProjectEntity> projects, LocalDateTime now) {
        if(invitations.isEmpty()){
            return List.of();
        }
        List<Long> userIds = invitations.stream()
                .flatMap(invitation -> Stream.of(invitation.getInvitedUserId(), invitation.getInvitedBy()))
                .distinct()
                .toList();
        Map<Long, UserEntity> users = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, Function.identity()));

        return invitations.stream()
                .map(invitation -> InvitationResponse.of(
                        invitation,
                        projects.get(invitation.getProjectId()),
                        users.get(invitation.getInvitedUserId()),
                        users.get(invitation.getInvitedBy()),
                        now)).toList();
    }


    // Only a pending invitation that has not run out can still be answered or revoked.
    private void requireOpen(ProjectInvitationEntity invitation, LocalDateTime now) {
        if(invitation.isExpired(now)) {
            throw new ConflictException("This invitation has expired");
        }
        if(invitation.getStatus() != InvitationsStatus.PENDING) {
            throw new ConflictException("This invitation is already " +invitation.getStatus().name().toLowerCase(Locale.ROOT));
        }
    }

    private void requireNotArchived(ProjectEntity project) {
        if(project.isArchived()) {
            throw new ConflictException("This project is archived. Restore it first");
        }
    }

    private ResourceNotFoundException invitationNotFound(Long invitationId) {
        return new ResourceNotFoundException("Invitation with id " +invitationId+ " not found!");
    }

    private LocalDateTime now(){
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
