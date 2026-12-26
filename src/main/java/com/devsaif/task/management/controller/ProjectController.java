package com.devsaif.task.management.controller;

import com.devsaif.task.management.dto.request.ProjectRequest;
import com.devsaif.task.management.dto.response.ProjectResponse;
import com.devsaif.task.management.service.ProjectService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(

        name = "Projects",
        description = "Create and manage projects. Only members of a project can see it."
)

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody ProjectRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(projectService.createProject(userId(jwt), request));
    }

       // archived is optional: true = only archived, false = only active, missing = both
    @GetMapping
    public ResponseEntity<List<ProjectResponse>> getMyProjects(@AuthenticationPrincipal Jwt jwt,
                                                               @RequestParam(required = false) Boolean archived) {
        return ResponseEntity.ok(projectService.getMyProjects(userId(jwt), archived));
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> getProject(@AuthenticationPrincipal Jwt jwt,
                                                      @PathVariable Long projectId) {
        return ResponseEntity.ok(projectService.getProject(userId(jwt), projectId));
    }

    @PutMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> updateProject(@AuthenticationPrincipal Jwt jwt,
                                                         @PathVariable Long projectId,
                                                         @Valid @RequestBody ProjectRequest request) {
        return ResponseEntity.ok(projectService.updateProject(userId(jwt), projectId, request));
    }

    @PostMapping("/{projectId}/archive")
    public ResponseEntity<ProjectResponse> archiveProject(@AuthenticationPrincipal Jwt jwt,
                                                          @PathVariable Long projectId) {

        return ResponseEntity.ok(projectService.archivedProject(userId(jwt), projectId));
    }

    @PostMapping("/{projectId}/unarchive")
    public ResponseEntity<ProjectResponse> unarchiveProject(@AuthenticationPrincipal Jwt jwt,
                                                            @PathVariable Long projectId) {
        return ResponseEntity.ok(projectService.unarchiveProject(userId(jwt), projectId));
    }

    private Long userId(Jwt jwt){
        return Long.valueOf(jwt.getSubject());
    }
}