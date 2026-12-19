package com.devsaif.task.management.service;

import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.entity.ProjectRole;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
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

}
