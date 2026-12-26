package com.devsaif.task.management.service;

import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProjectAccessServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long USER_ID = 7L;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository memberRepository;

    @InjectMocks
    private ProjectAccessService accessService;

    @Test
    void shouldReturnTheMembershipOfAMember() {
        ProjectMemberEntity member = ProjectMemberEntity.builder()
                .projectId(PROJECT_ID)
                .userId(USER_ID)
                .role(ProjectRole.ADMIN)
                .build();
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.of(member));

        assertSame(member, accessService.requireMember(PROJECT_ID, USER_ID));
    }

    @Test
    void shouldReportNotFoundWhenTheUserIsNotAMember() {
        when(memberRepository.findByProjectIdAndUserId(PROJECT_ID, USER_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> accessService.requireMember(PROJECT_ID, USER_ID));

        assertEquals("Project with id 1 not found", ex.getMessage());
    }

    @Test
    void shouldReturnProject() {
        ProjectEntity project = ProjectEntity.builder()
                .id(PROJECT_ID)
                .name("Website")
                .createdBy(USER_ID)
                .build();
        when(projectRepository.findById(PROJECT_ID))
                .thenReturn(Optional.of(project));

        assertSame(project, accessService.requireProject(PROJECT_ID));
    }

    @Test
    void shouldReportBotFoundWhenProjectDoesNotExist() {
        when(projectRepository.findById(PROJECT_ID))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> accessService.requireProject(PROJECT_ID));
    }

    @Test
    void shouldTellWhetherAUserIsAMember() {
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, USER_ID))
                .thenReturn(true);
        when(memberRepository.existsByProjectIdAndUserId(PROJECT_ID, 99L))
                .thenReturn(false);

        assertTrue(accessService.isMember(PROJECT_ID, USER_ID));
        assertFalse(accessService.isMember(PROJECT_ID, 99L));
    }
}
