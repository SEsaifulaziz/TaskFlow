package com.devsaif.task.management.controller;

import com.devsaif.task.management.dto.request.InviteRequest;
import com.devsaif.task.management.dto.response.InvitationResponse;
import com.devsaif.task.management.dto.response.MemberResponse;
import com.devsaif.task.management.service.ProjectInvitationService;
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
        name = "Invitations",
        description = "Invite people into a project, and accept or reject the invitations you received"
)
@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class ProjectInvitationController {

    private final ProjectInvitationService invitationService;

    // ---------- project side (owner, admin) ----------

    @PostMapping("/projects/{projectId}/invitations")
    public ResponseEntity<InvitationResponse> invite(@AuthenticationPrincipal Jwt jwt,
                                                     @PathVariable Long projectId,
                                                     @Valid @RequestBody InviteRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(invitationService.invite(userId(jwt), projectId, request));
    }

    @GetMapping("/projects/{projectId}/invitations")
    public ResponseEntity<List<InvitationResponse>> getProjectInvitations(@AuthenticationPrincipal Jwt jwt,
                                                                          @PathVariable Long projectId) {
        return ResponseEntity.ok(invitationService.getProjectInvitations(userId(jwt), projectId));
    }

    @DeleteMapping("/projects/{projectId}/invitations/{invitationId}")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal Jwt jwt,
                                       @PathVariable Long projectId,
                                       @PathVariable Long invitationId) {
        invitationService.revoke(userId(jwt), projectId, invitationId);
        return ResponseEntity.noContent().build();
    }

    // ---------- invited user side ----------

    @GetMapping("/invitations")
    public ResponseEntity<List<InvitationResponse>> getMyInvitations(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(invitationService.getMyInvitations(userId(jwt)));
    }

    @PostMapping("/invitations/{invitationId}/accept")
    public ResponseEntity<MemberResponse> accept(@AuthenticationPrincipal Jwt jwt,
                                                 @PathVariable Long invitationId) {
        return ResponseEntity.ok(invitationService.accept(userId(jwt), invitationId));
    }

    @PostMapping("/invitations/{invitationId}/reject")
    public ResponseEntity<Void> reject(@AuthenticationPrincipal Jwt jwt,
                                       @PathVariable Long invitationId) {
        invitationService.reject(userId(jwt), invitationId);
        return ResponseEntity.noContent().build();
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
