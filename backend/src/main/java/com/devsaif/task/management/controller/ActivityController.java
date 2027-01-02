package com.devsaif.task.management.controller;

import com.devsaif.task.management.dto.response.ActivityResponse;
import com.devsaif.task.management.service.ActivityLogService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(
        name = "Activity",
        description = "The history of a project: who did what and when. Only members can read it."
)
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/projects/{projectId}/activity")
public class ActivityController {

    private static final int MAX_PAGE_SIZE = 100;

    private final ActivityLogService activityLogService;

    // Newest first. taskId is optional: with it only the history of that task is returned.
    // The order cannot be changed, so there is no sort parameter.
    @GetMapping
    public ResponseEntity<Page<ActivityResponse>> getActivity(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long projectId,
            @RequestParam(required = false) Long taskId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        return ResponseEntity.ok(
                activityLogService.getActivity(Long.valueOf(jwt.getSubject()), projectId, taskId, pageable));
    }
}
