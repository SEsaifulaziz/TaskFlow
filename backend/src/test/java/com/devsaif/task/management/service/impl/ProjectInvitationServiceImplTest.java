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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectInvitationServiceImplTest {

    private static final Long ACTOR_ID = 7L;
    private static final Long INVITED_ID = 8L;
    private static final Long PROJECT_ID = 1L;
    private static final Long INVITATION_ID = 50L;

    @Mock
    private ProjectAccessService access;

    @Mock
    private ProjectInvitationRepository invitationRepository;

    @Mock
    private ProjectMemberRepository memberRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ActivityLogService activityLog;

    @InjectMocks
    private ProjectInvitationServiceImpl service;

    // ---------- Helper methods ----------

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private UserEntity user(Long id, String email) {
        return UserEntity.builder()
                .id(id)
                .name("User " + id)
                .email(email)
                .passwordHash("hash")
                .enabled(true)
                .build();
    }

    private ProjectEntity project(boolean archived) {
        return ProjectEntity.builder()
                .id(PROJECT_ID)
                .name("Website")
                .archived(archived)
                .createdBy(ACTOR_ID)
                .build();
    }

    // Stub only the project member.
    private void actorIs(ProjectRole role) {
        ProjectMemberEntity actor = ProjectMemberEntity.builder()
                .projectId(PROJECT_ID)
                .userId(ACTOR_ID)
                .role(role)
                .joinedAt(now())
                .build();

        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenReturn(actor);
    }

    // Stub project retrieval separately.
    private void projectExists(boolean archived) {
        when(access.requireProject(PROJECT_ID))
                .thenReturn(project(archived));
    }

    private ProjectInvitationEntity invitation(
            InvitationsStatus status,
            LocalDateTime expiresAt
    ) {
        return ProjectInvitationEntity.builder()
                .id(INVITATION_ID)
                .projectId(PROJECT_ID)
                .invitedUserId(INVITED_ID)
                .invitedBy(ACTOR_ID)
                .role(ProjectRole.MEMBER)
                .status(status)
                .expiresAt(expiresAt)
                .createdAt(now().minusDays(1))
                .build();
    }

    private ProjectInvitationEntity pending() {
        return invitation(
                InvitationsStatus.PENDING,
                now().plusDays(3)
        );
    }

    private void saraExists() {
        when(userRepository.findByEmail("sara@example.com"))
                .thenReturn(Optional.of(
                        user(INVITED_ID, "sara@example.com")
                ));

        when(memberRepository.existsByProjectIdAndUserId(
                PROJECT_ID, INVITED_ID
        )).thenReturn(false);
    }

    @Test
    void shouldListThePendingInvitationsOfAProject() {
        actorIs(ProjectRole.ADMIN);
        projectExists(false);

        when(invitationRepository
                .findByProjectIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        any(), any(), any()
                ))
                .thenReturn(List.of(pending()));

        when(userRepository.findAllById(any()))
                .thenReturn(List.of(
                        user(ACTOR_ID, "ali@example.com"),
                        user(INVITED_ID, "sara@example.com")
                ));

        List<InvitationResponse> result =
                service.getProjectInvitations(ACTOR_ID, PROJECT_ID);

        assertEquals(1, result.size());
        assertEquals("sara@example.com", result.get(0).invitedEmail());
        assertEquals("User 7", result.get(0).invitedByName());
        assertEquals("Website", result.get(0).projectName());
    }

    private void invitationIsSaved() {
        when(invitationRepository.save(
                any(ProjectInvitationEntity.class)
        )).thenAnswer(invocation -> {
            ProjectInvitationEntity saved = invocation.getArgument(0);
            saved.setId(INVITATION_ID);
            return saved;
        });

        when(userRepository.findById(ACTOR_ID))
                .thenReturn(Optional.of(
                        user(ACTOR_ID, "ali@example.com")
                ));
    }

    // ---------- Invite ----------

    @Test
    void shouldLetAnAdminInviteAMemberByEmail() {
        actorIs(ProjectRole.ADMIN);
        projectExists(false);
        saraExists();
        invitationIsSaved();

        InvitationResponse response = service.invite(
                ACTOR_ID,
                PROJECT_ID,
                new InviteRequest("  Sara@Example.com ", null)
        );

        assertEquals(INVITATION_ID, response.id());
        assertEquals(INVITED_ID, response.invitedUserId());
        assertEquals("sara@example.com", response.invitedEmail());
        assertEquals(ProjectRole.MEMBER, response.role());
        assertEquals(InvitationsStatus.PENDING, response.status());
        assertTrue(response.expiresAt().isAfter(now().plusDays(6)));

        verify(memberRepository, never()).save(any());
        verify(activityLog).record(eq(PROJECT_ID), eq(ACTOR_ID), eq(ActivityAction.MEMBER_INVITED),
                eq(ActivityTargetType.INVITATION), eq(INVITATION_ID), eq(INVITED_ID), contains("{user}"));
    }

    @Test
    void shouldLetTheOwnerInviteAnAdmin() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);
        saraExists();
        invitationIsSaved();

        InvitationResponse response = service.invite(
                ACTOR_ID,
                PROJECT_ID,
                new InviteRequest("sara@example.com", ProjectRole.ADMIN)
        );

        assertEquals(ProjectRole.ADMIN, response.role());
    }

    @Test
    void shouldNotLetAnAdminInviteAnAdmin() {
        actorIs(ProjectRole.ADMIN);
        projectExists(false);

        assertThrows(ForbiddenOperationException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", ProjectRole.ADMIN)
                )
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotLetAMemberInvite() {
        actorIs(ProjectRole.MEMBER);
        projectExists(false);

        assertThrows(ForbiddenOperationException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", null)
                )
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotInviteSomeoneAsOwner() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);

        assertThrows(BadRequestException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", ProjectRole.OWNER)
                )
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotInviteSomeoneWhoDoesNotExist() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);

        when(userRepository.findByEmail("nobody@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("nobody@example.com", null)
                )
        );
    }

    @Test
    void shouldNotInviteADisabledUser() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);

        UserEntity disabled = user(INVITED_ID, "sara@example.com");
        disabled.setEnabled(false);

        when(userRepository.findByEmail("sara@example.com"))
                .thenReturn(Optional.of(disabled));

        assertThrows(ResourceNotFoundException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", null)
                )
        );
    }

    @Test
    void shouldNotInviteSomeoneWhoIsAlreadyAMember() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);

        when(userRepository.findByEmail("sara@example.com"))
                .thenReturn(Optional.of(
                        user(INVITED_ID, "sara@example.com")
                ));

        when(memberRepository.existsByProjectIdAndUserId(
                PROJECT_ID, INVITED_ID
        )).thenReturn(true);

        assertThrows(ConflictException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", null)
                )
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotInviteSomeoneWhoAlreadyHasAPendingInvitation() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);
        saraExists();

        when(invitationRepository
                .findByProjectIdAndInvitedUserIdAndStatus(
                        PROJECT_ID,
                        INVITED_ID,
                        InvitationsStatus.PENDING
                ))
                .thenReturn(Optional.of(pending()));

        assertThrows(ConflictException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", null)
                )
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldCloseAnExpiredInvitationAndCreateANewOne() {
        actorIs(ProjectRole.OWNER);
        projectExists(false);
        saraExists();

        ProjectInvitationEntity old = invitation(
                InvitationsStatus.PENDING,
                now().minusDays(1)
        );

        when(invitationRepository
                .findByProjectIdAndInvitedUserIdAndStatus(
                        PROJECT_ID,
                        INVITED_ID,
                        InvitationsStatus.PENDING
                ))
                .thenReturn(Optional.of(old));

        invitationIsSaved();

        InvitationResponse response = service.invite(
                ACTOR_ID,
                PROJECT_ID,
                new InviteRequest("sara@example.com", null)
        );

        assertEquals(InvitationsStatus.EXPIRED, old.getStatus());
        assertNotNull(old.getRespondedAt());

        verify(invitationRepository).saveAndFlush(old);

        assertEquals(InvitationsStatus.PENDING, response.status());
    }

    @Test
    void shouldNotInviteIntoAnArchivedProject() {
        actorIs(ProjectRole.OWNER);
        projectExists(true);

        assertThrows(ConflictException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", null)
                )
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldHideTheProjectFromSomeoneOutsideIt() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenThrow(new ResourceNotFoundException(
                        "Project with id 1 not found"
                ));

        assertThrows(ResourceNotFoundException.class, () ->
                service.invite(
                        ACTOR_ID,
                        PROJECT_ID,
                        new InviteRequest("sara@example.com", null)
                )
        );
    }

    // ---------- List project invitations ----------

    @Test
    void shouldNotShowTheInvitationsOfAProjectToAMember() {
        actorIs(ProjectRole.MEMBER);
        projectExists(false);

        assertThrows(ForbiddenOperationException.class, () ->
                service.getProjectInvitations(ACTOR_ID, PROJECT_ID)
        );

        verifyNoInteractions(invitationRepository);
    }

    // ---------- Revoke ----------

    @Test
    void shouldRevokeAPendingInvitation() {
        actorIs(ProjectRole.ADMIN);

        ProjectInvitationEntity invitation = pending();

        when(invitationRepository.findByIdAndProjectId(
                INVITATION_ID, PROJECT_ID
        )).thenReturn(Optional.of(invitation));

        service.revoke(ACTOR_ID, PROJECT_ID, INVITATION_ID);

        assertEquals(InvitationsStatus.REVOKED, invitation.getStatus());
        assertNotNull(invitation.getRespondedAt());

        verify(invitationRepository).save(invitation);
        verify(activityLog).record(eq(PROJECT_ID), eq(ACTOR_ID), eq(ActivityAction.INVITATION_REVOKED),
                eq(ActivityTargetType.INVITATION), eq(INVITATION_ID), eq(INVITED_ID), contains("{user}"));
    }

    @Test
    void shouldNotLetAMemberRevoke() {
        actorIs(ProjectRole.MEMBER);

        assertThrows(ForbiddenOperationException.class, () ->
                service.revoke(ACTOR_ID, PROJECT_ID, INVITATION_ID)
        );

        verifyNoInteractions(invitationRepository);
    }

    @Test
    void shouldNotRevokeAnInvitationOfAnotherProject() {
        actorIs(ProjectRole.OWNER);

        when(invitationRepository.findByIdAndProjectId(
                INVITATION_ID, PROJECT_ID
        )).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.revoke(ACTOR_ID, PROJECT_ID, INVITATION_ID)
        );
    }

    @Test
    void shouldNotRevokeAnInvitationThatWasAlreadyAnswered() {
        actorIs(ProjectRole.OWNER);

        when(invitationRepository.findByIdAndProjectId(
                INVITATION_ID, PROJECT_ID
        )).thenReturn(Optional.of(
                invitation(InvitationsStatus.ACCEPTED, now().plusDays(3))
        ));

        assertThrows(ConflictException.class, () ->
                service.revoke(ACTOR_ID, PROJECT_ID, INVITATION_ID)
        );

        verify(invitationRepository, never()).save(any());
    }

    // ---------- My invitations ----------

    @Test
    void shouldListMyPendingInvitations() {
        when(invitationRepository
                .findByInvitedUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        any(), any(), any()
                ))
                .thenReturn(List.of(pending()));

        when(projectRepository.findAllById(any()))
                .thenReturn(List.of(project(false)));

        when(userRepository.findAllById(any()))
                .thenReturn(List.of(
                        user(ACTOR_ID, "ali@example.com"),
                        user(INVITED_ID, "sara@example.com")
                ));

        List<InvitationResponse> result =
                service.getMyInvitations(INVITED_ID);

        assertEquals(1, result.size());
        assertEquals("Website", result.get(0).projectName());
        assertEquals(ProjectRole.MEMBER, result.get(0).role());
    }

    @Test
    void shouldReturnAnEmptyListWhenNobodyInvitedMe() {
        when(invitationRepository
                .findByInvitedUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        any(), any(), any()
                ))
                .thenReturn(List.of());

        when(projectRepository.findAllById(any()))
                .thenReturn(List.of());

        assertTrue(service.getMyInvitations(INVITED_ID).isEmpty());

        verifyNoInteractions(userRepository);
    }

    // ---------- Accept ----------

    @Test
    void shouldAcceptAnInvitationAndJoinWithTheInvitedRole() {
        ProjectInvitationEntity invitation = pending();
        invitation.setRole(ProjectRole.ADMIN);

        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(invitation));

        projectExists(false);

        when(userRepository.findById(INVITED_ID))
                .thenReturn(Optional.of(
                        user(INVITED_ID, "sara@example.com")
                ));

        when(memberRepository.existsByProjectIdAndUserId(
                PROJECT_ID, INVITED_ID
        )).thenReturn(false);

        when(memberRepository.save(any(ProjectMemberEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MemberResponse response = service.accept(
                INVITED_ID, INVITATION_ID
        );

        assertEquals(INVITED_ID, response.userId());
        assertEquals(ProjectRole.ADMIN, response.role());
        assertEquals(InvitationsStatus.ACCEPTED, invitation.getStatus());
        assertNotNull(invitation.getRespondedAt());

        ArgumentCaptor<ProjectMemberEntity> captor =
                ArgumentCaptor.forClass(ProjectMemberEntity.class);

        verify(memberRepository).save(captor.capture());

        assertEquals(PROJECT_ID, captor.getValue().getProjectId());
        assertEquals(INVITED_ID, captor.getValue().getUserId());
        assertEquals(ProjectRole.ADMIN, captor.getValue().getRole());
        verify(activityLog).record(eq(PROJECT_ID), eq(INVITED_ID), eq(ActivityAction.MEMBER_JOINED),
                eq(ActivityTargetType.MEMBER), eq(INVITED_ID), isNull(), contains("ADMIN"));
    }

    @Test
    void shouldNotAcceptSomeoneElsesInvitation() {
        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(pending()));

        assertThrows(ResourceNotFoundException.class, () ->
                service.accept(99L, INVITATION_ID)
        );

        verify(memberRepository, never()).save(any());
    }

    @Test
    void shouldNotAcceptAnExpiredInvitation() {
        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(
                        invitation(
                                InvitationsStatus.PENDING,
                                now().minusMinutes(1)
                        )
                ));

        assertThrows(ConflictException.class, () ->
                service.accept(INVITED_ID, INVITATION_ID)
        );

        verify(memberRepository, never()).save(any());
    }

    @Test
    void shouldNotAcceptAnInvitationTwice() {
        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(
                        invitation(
                                InvitationsStatus.ACCEPTED,
                                now().plusDays(3)
                        )
                ));

        assertThrows(ConflictException.class, () ->
                service.accept(INVITED_ID, INVITATION_ID)
        );

        verify(memberRepository, never()).save(any());
    }

    @Test
    void shouldNotAcceptAnInvitationToAnArchivedProject() {
        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(pending()));

        projectExists(true);

        assertThrows(ConflictException.class, () ->
                service.accept(INVITED_ID, INVITATION_ID)
        );

        verify(memberRepository, never()).save(any());
    }

    // ---------- Reject ----------

    @Test
    void shouldRejectAnInvitation() {
        ProjectInvitationEntity invitation = pending();

        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(invitation));

        service.reject(INVITED_ID, INVITATION_ID);

        assertEquals(InvitationsStatus.REJECTED, invitation.getStatus());
        assertNotNull(invitation.getRespondedAt());

        verify(invitationRepository).save(invitation);
        verify(memberRepository, never()).save(any());
        verify(activityLog).record(eq(PROJECT_ID), eq(INVITED_ID), eq(ActivityAction.INVITATION_REJECTED),
                eq(ActivityTargetType.INVITATION), eq(INVITATION_ID), isNull(), any());
    }

    @Test
    void shouldNotRejectSomeoneElsesInvitation() {
        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(pending()));

        assertThrows(ResourceNotFoundException.class, () ->
                service.reject(99L, INVITATION_ID)
        );

        verify(invitationRepository, never()).save(any());
    }

    @Test
    void shouldNotRejectAnInvitationThatWasRevoked() {
        when(invitationRepository.findById(INVITATION_ID))
                .thenReturn(Optional.of(
                        invitation(
                                InvitationsStatus.REVOKED,
                                now().plusDays(3)
                        )
                ));

        assertThrows(ConflictException.class, () ->
                service.reject(INVITED_ID, INVITATION_ID)
        );

        verify(invitationRepository, never()).save(any());
    }
}