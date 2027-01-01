package com.devsaif.task.management.service.impl;

import com.devsaif.task.management.dto.request.ProjectRequest;
import com.devsaif.task.management.dto.response.ProjectResponse;
import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.service.ActivityLogService;
import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.mapper.ProjectMapper;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import com.devsaif.task.management.service.ProjectAccessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProjectServiceImplTest{

    private static final Long USER_ID = 7L;
    private static final Long PROJECT_ID = 1L;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository memberRepository;

    @Mock
    private ProjectAccessService access;

    @Mock
    private ProjectMapper projectMapper;

    @Mock
    private ActivityLogService activityLog;

    @InjectMocks
    private ProjectServiceImpl service;

    private ProjectMemberEntity member(Long projectId, ProjectRole role) {
        return ProjectMemberEntity.builder().projectId(projectId).userId(USER_ID).role(role).build();
    }

    private ProjectEntity project(Long id, boolean archived, LocalDateTime createdAt) {
        return ProjectEntity.builder()
                .id(id)
                .name("Website")
                .description("Redesign")
                .archived(archived)
                .createdBy(USER_ID)
                .createdAt(createdAt)
                .build();
    }

    @Test
    void shouldCreateTheProjectAndMAkeTheCreatorItsOwner() {

        when(projectMapper.toEntity(any(ProjectRequest.class)))
                .thenReturn(ProjectEntity.builder().description("Redesign").build());
        when(projectRepository.save(any(ProjectEntity.class)))
                .thenAnswer(invocation -> {
                    ProjectEntity saved = invocation.getArgument(0);
                    saved.setId(PROJECT_ID);
                    return saved;
                });

        ProjectResponse response = service.createProject(USER_ID, new ProjectRequest(" website", "Redesign"));

        assertEquals(PROJECT_ID, response.id());
        assertEquals("website", response.name());
        assertEquals(ProjectRole.OWNER, response.myRole());
        assertFalse(response.archived());

        ArgumentCaptor<ProjectMemberEntity> captor = ArgumentCaptor.forClass(ProjectMemberEntity.class);
        verify(memberRepository).save(captor.capture());
        assertEquals(PROJECT_ID, captor.getValue().getProjectId());
        assertEquals(USER_ID, captor.getValue().getUserId());
        assertEquals(ProjectRole.OWNER, captor.getValue().getRole());
        verify(activityLog).record(eq(PROJECT_ID), eq(USER_ID), eq(ActivityAction.PROJECT_CREATED),
                eq(ActivityTargetType.PROJECT), eq(PROJECT_ID), isNull(), contains("website"));
    }

    @Test
    void shouldListOnlyTheProjectsOfTheUserNewestFirst() {
        LocalDateTime now = LocalDateTime.now();
        ProjectEntity older = project(1L, false, now.minusDays(2));
        ProjectEntity newer = project(2L, false, now.minusDays(1));

        when(memberRepository.findByUserId(USER_ID))
                .thenReturn(List.of(member(1L, ProjectRole.OWNER), member(2L, ProjectRole.MEMBER)));
        when(projectRepository.findAllById(any())).thenReturn(List.of(older, newer));

        List<ProjectResponse> result = service.getMyProjects(USER_ID, null);

        assertEquals(2, result.size());
        assertEquals(2L, result.get(0).id());
        assertEquals(ProjectRole.MEMBER, result.get(0).myRole());
        assertEquals(1L, result.get(1).id());
        assertEquals(ProjectRole.OWNER, result.get(1).myRole());
    }

    @Test
    void shouldFilterProjectsByArchivedFlag() {
        LocalDateTime now = LocalDateTime.now();
        ProjectEntity active = project(1L, false, now.minusDays(2));
        ProjectEntity archived = project(2L, true, now.minusDays(1));

        when(memberRepository.findByUserId(USER_ID))
                .thenReturn(List.of(member(1L, ProjectRole.OWNER), member(2L, ProjectRole.OWNER)));
        when(projectRepository.findAllById(any())).thenReturn(List.of(active, archived));

        List<ProjectResponse> onlyActive = service.getMyProjects(USER_ID, false);
        List<ProjectResponse> onlyArchived = service.getMyProjects(USER_ID, true);

        assertEquals(1, onlyActive.size());
        assertEquals(1L, onlyActive.get(0).id());
        assertEquals(1, onlyArchived.size());
        assertEquals(2L, onlyArchived.get(0).id());
    }

    @Test
    void shouldReturnTheProjectWithTheRoleOfTheCaller() {
        when(access.requireMember(PROJECT_ID, USER_ID)).thenReturn(member(PROJECT_ID, ProjectRole.MEMBER));

        when(access.requireProject(PROJECT_ID)).thenReturn(project(PROJECT_ID, false, LocalDateTime.now()));

        ProjectResponse response = service.getProject(USER_ID, PROJECT_ID);

        assertEquals(PROJECT_ID, response.id());
        assertEquals(ProjectRole.MEMBER, response.myRole());
    }
}
