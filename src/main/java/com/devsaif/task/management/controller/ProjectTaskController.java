package com.devsaif.task.management.controller;

import com.devsaif.task.management.dto.request.AssignTaskRequest;
import com.devsaif.task.management.dto.request.ChangeTaskStatusRequest;
import com.devsaif.task.management.dto.request.TaskRequest;
import com.devsaif.task.management.dto.response.ProjectTaskResponse;
import com.devsaif.task.management.dto.response.TrashedTaskResponse;
import com.devsaif.task.management.entity.TaskPriority;
import com.devsaif.task.management.entity.TaskStatus;
import com.devsaif.task.management.service.ProjectTaskService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(
        name = "Project Tasks",
        description = "Tasks inside a project. Only members of the project can use them."
)
@RestController
@RequestMapping("/api/projects/{projectId}/tasks")
@RequiredArgsConstructor
public class ProjectTaskController {

    private final ProjectTaskService taskService;

    @PostMapping
    public ResponseEntity<ProjectTaskResponse> createTask(@AuthenticationPrincipal Jwt jwt,
                                                          @PathVariable Long projectId,
                                                          @Valid @RequestBody TaskRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(taskService.createTask(userId(jwt), projectId, request));
    }

    @GetMapping
    public ResponseEntity<Page<ProjectTaskResponse>> getTasks(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) TaskPriority priority,
            @RequestParam(required = false) Long assignedTo,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(
                taskService.getTasks(userId(jwt), projectId, status, priority, assignedTo, pageable));
    }

    @GetMapping("/trash")
    public ResponseEntity<List<TrashedTaskResponse>> getTrash(@AuthenticationPrincipal Jwt jwt,
                                                              @PathVariable Long projectId) {
        return ResponseEntity.ok(taskService.getTrash(userId(jwt), projectId));
    }

    @PostMapping("/{taskId}/restore")
    public ResponseEntity<ProjectTaskResponse> restoreTask(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long projectId,
                                                           @PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.restoreTask(userId(jwt), projectId, taskId));
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<ProjectTaskResponse> getTask(@AuthenticationPrincipal Jwt jwt,
                                                       @PathVariable Long projectId,
                                                       @PathVariable Long taskId) {
        return ResponseEntity.ok(taskService.getTask(userId(jwt), projectId, taskId));
    }

    @PutMapping("/{taskId}")
    public ResponseEntity<ProjectTaskResponse> updateTask(@AuthenticationPrincipal Jwt jwt,
                                                          @PathVariable Long projectId,
                                                          @PathVariable Long taskId,
                                                          @Valid @RequestBody TaskRequest request) {
        return ResponseEntity.ok(taskService.updateTask(userId(jwt), projectId, taskId, request));
    }

    // Any member may change the status, even without the right to edit the other fields.
    @PatchMapping("/{taskId}/status")
    public ResponseEntity<ProjectTaskResponse> changeStatus(@AuthenticationPrincipal Jwt jwt,
                                                            @PathVariable Long projectId,
                                                            @PathVariable Long taskId,
                                                            @Valid @RequestBody ChangeTaskStatusRequest request) {
        return ResponseEntity.ok(taskService.changeStatus(userId(jwt), projectId, taskId, request.status()));
    }

    // Body {"assigneeId": 5} assigns the task, {"assigneeId": null} unassigns it.
    @PutMapping("/{taskId}/assignee")
    public ResponseEntity<ProjectTaskResponse> assignTask(@AuthenticationPrincipal Jwt jwt,
                                                          @PathVariable Long projectId,
                                                          @PathVariable Long taskId,
                                                          @RequestBody AssignTaskRequest request) {
        return ResponseEntity.ok(taskService.assignTask(userId(jwt), projectId, taskId, request.assigneeId()));
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> deleteTask(@AuthenticationPrincipal Jwt jwt,
                                           @PathVariable Long projectId,
                                           @PathVariable Long taskId) {
        taskService.deleteTask(userId(jwt), projectId, taskId);
        return ResponseEntity.noContent().build();
    }

    // the token subject is the id of the signed-in user (see JwtTokenService).
    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}