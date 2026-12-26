package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.request.AddMemberRequest;
import com.devsaif.task.management.dto.response.MemberResponse;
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
import com.devsaif.task.management.service.ProjectAccessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectMemberServiceImplTest {

    private static final Long ACTOR_ID = 7L;
    private static final Long OTHER_ID = 8L;
    private static final Long PROJECT_ID = 1L;

    @Mock
    private ProjectMemberRepository memberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectAccessService access;

    @InjectMocks
    private ProjectMemberServiceImpl service;

    private ProjectMemberEntity member(Long userId, ProjectRole role) {
        return ProjectMemberEntity.builder()
                .projectId(PROJECT_ID)
                .userId(userId)
                .role(role)
                .joinedAt(LocalDateTime.now())
                .build();
    }

    private UserEntity user(Long id, String email) {
        return UserEntity.builder().id(id).name("User " + id).email(email).passwordHash("hash").build();
    }

    // Makes the signed-in user (ACTOR_ID) a member with the given role of a project that is active or archived.
    private ProjectMemberEntity actorIs(ProjectRole role, boolean archived) {
        ProjectMemberEntity actor = member(ACTOR_ID, role);
        ProjectEntity project = ProjectEntity.builder()
                .id(PROJECT_ID).name("Website").archived(archived).createdBy(ACTOR_ID).build();
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(actor);
        when(access.requireProject(PROJECT_ID)).thenReturn(project);
        return actor;
    }

    private ProjectMemberEntity actorIs(ProjectRole role) {
        return actorIs(role, false);
    }

    // ---------- list ----------

    @Test
    void shouldListMembersWithTheOwnerFirst() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID)).thenReturn(member(ACTOR_ID, ProjectRole.MEMBER));
        when(memberRepository.findByProjectId(PROJECT_ID))
                .thenReturn(List.of(member(ACTOR_ID, ProjectRole.MEMBER), member(OTHER_ID, ProjectRole.OWNER)));
        when(userRepository.findAllById(any()))
                .thenReturn(List.of(user(ACTOR_ID, "ali@example.com"), user(OTHER_ID, "sara@example.com")));

        List<MemberResponse> result = service.getMembers(ACTOR_ID, PROJECT_ID);

        assertEquals(2, result.size());
        assertEquals(OTHER_ID, result.get(0).userId());
        assertEquals(ProjectRole.OWNER, result.get(0).role());
        assertEquals("sara@example.com", result.get(0).email());
        assertEquals(ACTOR_ID, result.get(1).userId());
    }

    @Test
    void shouldNotListMembersForSomeoneOutsideTheProject() {
        when(access.requireMember(PROJECT_ID, ACTOR_ID))
                .thenThrow(new ResourceNotFoundException("Project with id 1 not found"));

        assertThrows(ResourceNotFoundException.class, () -> service.getMembers(ACTOR_ID, PROJECT_ID));

        verify(memberRepository, never()).findByProjectId(any());
    }

    // ---------- add ----------

    @Test
    void shouldLetAnAdminAddAMemberByEmail() {
        actorIs(ProjectRole.ADMIN);
        when(userRepository.findByEmail("sara@example.com")).thenReturn(Optional.of(user(OTHER_ID, "sara@example.com")));
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(false);
        when(memberRepository.save(any(ProjectMemberEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MemberResponse response = service.addMember(ACTOR_ID, PROJECT_ID, new AddMemberRequest("  Sara@Example.com ", null));

        assertEquals(OTHER_ID, response.userId());
        assertEquals(ProjectRole.MEMBER, response.role());
    }

    @Test
    void shouldLetTheOwnerAddAnAdmin() {
        actorIs(ProjectRole.OWNER);
        when(userRepository.findByEmail("sara@example.com")).thenReturn(Optional.of(user(OTHER_ID, "sara@example.com")));
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(false);
        when(memberRepository.save(any(ProjectMemberEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MemberResponse response = service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", ProjectRole.ADMIN));

        assertEquals(ProjectRole.ADMIN, response.role());
    }

    @Test
    void shouldNotLetAnAdminAddAnAdmin() {
        actorIs(ProjectRole.ADMIN);

        assertThrows(ForbiddenOperationException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", ProjectRole.ADMIN)));

        verify(memberRepository, never()).save(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldNotLetAPlainMemberAddAnyone() {
        actorIs(ProjectRole.MEMBER);

        assertThrows(ForbiddenOperationException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", null)));

        verify(memberRepository, never()).save(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldNotAddASecondOwner() {
        actorIs(ProjectRole.OWNER);

        assertThrows(BadRequestException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", ProjectRole.OWNER)));
    }

    @Test
    void shouldReportNotFoundForAnUnknownEmail() {
        actorIs(ProjectRole.OWNER);
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("nobody@example.com", null)));
    }

    @Test
    void shouldNotAddADisabledUser() {
        actorIs(ProjectRole.OWNER);
        UserEntity disabled = user(OTHER_ID, "sara@example.com");
        disabled.setEnabled(false);
        when(userRepository.findByEmail("sara@example.com")).thenReturn(Optional.of(disabled));

        assertThrows(ResourceNotFoundException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", null)));
    }

    @Test
    void shouldNotAddSomeoneWhoIsAlreadyAMember() {
        actorIs(ProjectRole.OWNER);
        when(userRepository.findByEmail("sara@example.com")).thenReturn(Optional.of(user(OTHER_ID, "sara@example.com")));
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", null)));

        verify(memberRepository, never()).save(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldNotAddMembersToAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class, () -> service.addMember(ACTOR_ID, PROJECT_ID,
                new AddMemberRequest("sara@example.com", null)));
    }

    // ---------- change role ----------

    @Test
    void shouldLetTheOwnerChangeARole() {
        actorIs(ProjectRole.OWNER);
        ProjectMemberEntity target = member(OTHER_ID, ProjectRole.MEMBER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(Optional.of(target));
        when(memberRepository.save(any(ProjectMemberEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.findById(OTHER_ID)).thenReturn(Optional.of(user(OTHER_ID, "sara@example.com")));

        MemberResponse response = service.changeRole(ACTOR_ID, PROJECT_ID, OTHER_ID, ProjectRole.ADMIN);

        assertEquals(ProjectRole.ADMIN, response.role());
        assertEquals(ProjectRole.ADMIN, target.getRole());
    }

    @Test
    void shouldNotLetAnAdminChangeRoles() {
        actorIs(ProjectRole.ADMIN);

        assertThrows(ForbiddenOperationException.class,
                () -> service.changeRole(ACTOR_ID, PROJECT_ID, OTHER_ID, ProjectRole.ADMIN));

        verify(memberRepository, never()).save(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldNotMakeSomeoneOwnerThroughAChangeOfRole() {
        actorIs(ProjectRole.OWNER);

        assertThrows(BadRequestException.class,
                () -> service.changeRole(ACTOR_ID, PROJECT_ID, OTHER_ID, ProjectRole.OWNER));
    }

    @Test
    void shouldNotChangeTheRoleOfTheOwner() {
        actorIs(ProjectRole.OWNER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, ACTOR_ID))
                .thenReturn(Optional.of(member(ACTOR_ID, ProjectRole.OWNER)));

        assertThrows(ConflictException.class,
                () -> service.changeRole(ACTOR_ID, PROJECT_ID, ACTOR_ID, ProjectRole.MEMBER));
    }

    @Test
    void shouldReportNotFoundWhenChangingTheRoleOfANonMember() {
        actorIs(ProjectRole.OWNER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.changeRole(ACTOR_ID, PROJECT_ID, OTHER_ID, ProjectRole.ADMIN));
    }

    // ---------- remove / leave ----------

    @Test
    void shouldLetAnAdminRemoveAMember() {
        actorIs(ProjectRole.ADMIN);
        ProjectMemberEntity target = member(OTHER_ID, ProjectRole.MEMBER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(Optional.of(target));

        service.removeMember(ACTOR_ID, PROJECT_ID, OTHER_ID);

        verify(taskRepository).unassignTasksOf(PROJECT_ID, OTHER_ID);
        verify(memberRepository).delete(target);
    }

    @Test
    void shouldNotLetAnAdminRemoveAnotherAdmin() {
        actorIs(ProjectRole.ADMIN);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID))
                .thenReturn(Optional.of(member(OTHER_ID, ProjectRole.ADMIN)));

        assertThrows(ForbiddenOperationException.class, () -> service.removeMember(ACTOR_ID, PROJECT_ID, OTHER_ID));

        verify(taskRepository, never()).unassignTasksOf(any(), any());
        verify(memberRepository, never()).delete(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldLetTheOwnerRemoveAnAdmin() {
        actorIs(ProjectRole.OWNER);
        ProjectMemberEntity target = member(OTHER_ID, ProjectRole.ADMIN);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(Optional.of(target));

        service.removeMember(ACTOR_ID, PROJECT_ID, OTHER_ID);

        verify(memberRepository).delete(target);
    }

    @Test
    void shouldNotLetAPlainMemberRemoveAnotherMember() {
        actorIs(ProjectRole.MEMBER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID))
                .thenReturn(Optional.of(member(OTHER_ID, ProjectRole.MEMBER)));

        assertThrows(ForbiddenOperationException.class, () -> service.removeMember(ACTOR_ID, PROJECT_ID, OTHER_ID));
    }

    @Test
    void shouldNotRemoveTheOwner() {
        actorIs(ProjectRole.ADMIN);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID))
                .thenReturn(Optional.of(member(OTHER_ID, ProjectRole.OWNER)));

        assertThrows(ConflictException.class, () -> service.removeMember(ACTOR_ID, PROJECT_ID, OTHER_ID));

        verify(memberRepository, never()).delete(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldLetAMemberLeave() {
        ProjectMemberEntity actor = actorIs(ProjectRole.MEMBER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, ACTOR_ID)).thenReturn(Optional.of(actor));

        service.removeMember(ACTOR_ID, PROJECT_ID, ACTOR_ID);

        verify(taskRepository).unassignTasksOf(PROJECT_ID, ACTOR_ID);
        verify(memberRepository).delete(actor);
    }

    @Test
    void shouldLetAMemberLeaveAnArchivedProject() {
        ProjectMemberEntity actor = actorIs(ProjectRole.MEMBER, true);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, ACTOR_ID)).thenReturn(Optional.of(actor));

        service.removeMember(ACTOR_ID, PROJECT_ID, ACTOR_ID);

        verify(memberRepository).delete(actor);
    }

    @Test
    void shouldNotLetTheOwnerLeave() {
        ProjectMemberEntity actor = actorIs(ProjectRole.OWNER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, ACTOR_ID)).thenReturn(Optional.of(actor));

        assertThrows(ConflictException.class, () -> service.removeMember(ACTOR_ID, PROJECT_ID, ACTOR_ID));

        verify(memberRepository, never()).delete(any(ProjectMemberEntity.class));
    }

    @Test
    void shouldNotRemoveOthersFromAnArchivedProject() {
        actorIs(ProjectRole.OWNER, true);

        assertThrows(ConflictException.class, () -> service.removeMember(ACTOR_ID, PROJECT_ID, OTHER_ID));
    }

    // ---------- transfer ownership ----------

    @Test
    void shouldTransferOwnershipAndMakeTheOldOwnerAnAdmin() {
        ProjectMemberEntity actor = actorIs(ProjectRole.OWNER);
        ProjectMemberEntity newOwner = member(OTHER_ID, ProjectRole.MEMBER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(Optional.of(newOwner));

        service.transferOwnerShip(ACTOR_ID, PROJECT_ID, OTHER_ID);

        assertEquals(ProjectRole.ADMIN, actor.getRole());
        assertEquals(ProjectRole.OWNER, newOwner.getRole());

        // The old owner is saved and flushed first, so there is never a moment with two owners.
        InOrder order = inOrder(memberRepository);
        order.verify(memberRepository).saveAndFlush(actor);
        order.verify(memberRepository).save(newOwner);
    }

    @Test
    void shouldNotLetAnAdminTransferOwnership() {
        actorIs(ProjectRole.ADMIN);

        assertThrows(ForbiddenOperationException.class,
                () -> service.transferOwnerShip(ACTOR_ID, PROJECT_ID, OTHER_ID));
    }

    @Test
    void shouldNotTransferOwnershipToYourself() {
        actorIs(ProjectRole.OWNER);

        assertThrows(BadRequestException.class,
                () -> service.transferOwnerShip(ACTOR_ID, PROJECT_ID, ACTOR_ID));
    }

    @Test
    void shouldNotTransferOwnershipToSomeoneWhoIsNotAMember() {
        ProjectMemberEntity actor = actorIs(ProjectRole.OWNER);
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, OTHER_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.transferOwnerShip(ACTOR_ID, PROJECT_ID, OTHER_ID));

        assertEquals(ProjectRole.OWNER, actor.getRole());
        verify(memberRepository, never()).saveAndFlush(any(ProjectMemberEntity.class));
    }
}
