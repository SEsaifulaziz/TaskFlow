package com.devsaif.task.management.service;

import com.devsaif.task.management.dto.response.ActivityResponse;
import com.devsaif.task.management.entity.ActivityAction;
import com.devsaif.task.management.entity.ActivityLogEntity;
import com.devsaif.task.management.entity.ActivityTargetType;
import com.devsaif.task.management.entity.UserEntity;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.repository.ActivityLogRepository;
import com.devsaif.task.management.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivityLogServiceTest {

    private static final Long ACTOR_ID = 7L;
    private static final Long OTHER_ID = 8L;
    private static final Long PROJECT_ID = 1L;
    private static final Long TASK_ID = 50L;

    @Mock
    private ActivityLogRepository activityRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ProjectAccessService accessService;

    @InjectMocks
    private ActivityLogService service;

    private UserEntity user(Long id, String name) {
        return UserEntity.builder().id(id).name(name).email(name + "@example.com").passwordHash("hash").build();
    }

    private ActivityLogEntity entry(Long relatedUserId, String summary) {
        return ActivityLogEntity.builder()
                .id(100L)
                .projectId(PROJECT_ID)
                .actorId(ACTOR_ID)
                .action(ActivityAction.TASK_ASSIGNED)
                .targetType(ActivityTargetType.TASK)
                .targetId(TASK_ID)
                .relatedUserId(relatedUserId)
                .summary(summary)
                .build();
    }

    // ---------- record ----------

    @Test
    void shouldSaveAnEntryWithAllItsFields() {
        service.record(PROJECT_ID, ACTOR_ID, ActivityAction.TASK_CREATED, ActivityTargetType.TASK,
                TASK_ID, null, "created task \"Write tests\"");

        ArgumentCaptor<ActivityLogEntity> captor = ArgumentCaptor.forClass(ActivityLogEntity.class);
        verify(activityRepository).save(captor.capture());
        ActivityLogEntity saved = captor.getValue();
        assertEquals(PROJECT_ID, saved.getProjectId());
        assertEquals(ACTOR_ID, saved.getActorId());
        assertEquals(ActivityAction.TASK_CREATED, saved.getAction());
        assertEquals(ActivityTargetType.TASK, saved.getTargetType());
        assertEquals(TASK_ID, saved.getTargetId());
        assertNull(saved.getRelatedUserId());
        assertEquals("created task \"Write tests\"", saved.getSummary());
    }

    @Test
    void shouldCutASummaryThatIsTooLong() {
        service.record(PROJECT_ID, ACTOR_ID, ActivityAction.TASK_UPDATED, ActivityTargetType.TASK,
                TASK_ID, null, "x".repeat(900));

        ArgumentCaptor<ActivityLogEntity> captor = ArgumentCaptor.forClass(ActivityLogEntity.class);
        verify(activityRepository).save(captor.capture());
        assertEquals(ActivityLogEntity.MAX_SUMMARY_LENGTH, captor.getValue().getSummary().length());
        assertTrue(captor.getValue().getSummary().endsWith("..."));
    }

    // ---------- read ----------

    @Test
    void shouldBuildAReadableMessageWithTheNamesOfBothUsers() {
        Pageable pageable = PageRequest.of(0, 20);
        when(activityRepository.findFeed(PROJECT_ID, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(entry(OTHER_ID, "assigned task \"Design\" to {user}"))));
        when(userRepository.findAllById(any())).thenReturn(List.of(user(ACTOR_ID, "Sara"), user(OTHER_ID, "Ali")));

        Page<ActivityResponse> result = service.getActivity(ACTOR_ID, PROJECT_ID, null, pageable);

        ActivityResponse response = result.getContent().get(0);
        assertEquals("Sara assigned task \"Design\" to Ali", response.message());
        assertEquals("Sara", response.actorName());
        assertEquals("Ali", response.relatedUserName());
        assertEquals(ActivityAction.TASK_ASSIGNED, response.action());
    }

    @Test
    void shouldReadAnEntryWithoutARelatedUser() {
        Pageable pageable = PageRequest.of(0, 20);
        when(activityRepository.findFeed(PROJECT_ID, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(entry(null, "deleted task \"Design\""))));
        when(userRepository.findAllById(any())).thenReturn(List.of(user(ACTOR_ID, "Sara")));

        ActivityResponse response = service.getActivity(ACTOR_ID, PROJECT_ID, null, pageable).getContent().get(0);

        assertEquals("Sara deleted task \"Design\"", response.message());
        assertNull(response.relatedUserName());
    }

    @Test
    void shouldFallBackWhenAUserCannotBeFound() {
        Pageable pageable = PageRequest.of(0, 20);
        when(activityRepository.findFeed(PROJECT_ID, null, null, pageable))
                .thenReturn(new PageImpl<>(List.of(entry(OTHER_ID, "assigned task \"Design\" to {user}"))));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        ActivityResponse response = service.getActivity(ACTOR_ID, PROJECT_ID, null, pageable).getContent().get(0);

        assertEquals("Someone assigned task \"Design\" to someone", response.message());
    }

    @Test
    void shouldFilterByTaskWhenATaskIdIsGiven() {
        Pageable pageable = PageRequest.of(0, 20);
        when(activityRepository.findFeed(PROJECT_ID, ActivityTargetType.TASK, TASK_ID, pageable))
                .thenReturn(new PageImpl<>(List.of()));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        Page<ActivityResponse> result = service.getActivity(ACTOR_ID, PROJECT_ID, TASK_ID, pageable);

        assertTrue(result.isEmpty());
        verify(activityRepository).findFeed(PROJECT_ID, ActivityTargetType.TASK, TASK_ID, pageable);
    }

    @Test
    void shouldHideTheHistoryFromSomeoneOutsideTheProject() {
        when(accessService.requireMember(PROJECT_ID, ACTOR_ID))
                .thenThrow(new ResourceNotFoundException("Project with id 1 not found"));

        assertThrows(ResourceNotFoundException.class,
                () -> service.getActivity(ACTOR_ID, PROJECT_ID, null, PageRequest.of(0, 20)));

        verify(activityRepository, never()).findFeed(eq(PROJECT_ID), isNull(), isNull(), any());
    }
}
