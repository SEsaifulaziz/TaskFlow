package com.devsaif.task.management.controller;

import com.devsaif.task.management.dto.request.ChangeRoleRequest;
import com.devsaif.task.management.dto.request.TransferOwnerShipRequest;
import com.devsaif.task.management.dto.response.MemberResponse;
import com.devsaif.task.management.service.ProjectMemberService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(
        name = "Project member",
        description = "List, remove and change the roles of the people in a project (people join through invitations)"
)
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/projects/{projectId}")
public class ProjectMemberController {

    private final ProjectMemberService memberService;

    @GetMapping("/members")
    public ResponseEntity<List<MemberResponse>> getMembers(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long projectId) {
        return ResponseEntity.ok(memberService.getMembers(userId(jwt), projectId));
    }

    @PutMapping("members/{memberUserId}/role")
    public ResponseEntity<MemberResponse> changeRole(@AuthenticationPrincipal Jwt jwt,
                                                     @PathVariable Long projectId,
                                                     @PathVariable Long memberUserId,
                                                     @Valid @RequestBody ChangeRoleRequest roleRequest) {
        return ResponseEntity.ok(
                memberService.changeRole(userId(jwt), projectId, memberUserId, roleRequest.role()));
    }

    @PostMapping("/transfer-ownership")
    public ResponseEntity<Void> transferOwnerShip(@AuthenticationPrincipal Jwt jwt,
                                                  @PathVariable Long projectId,
                                                  @Valid @RequestBody TransferOwnerShipRequest request){
        memberService.transferOwnerShip(userId(jwt), projectId, request.userId());
        return ResponseEntity.noContent().build();
    }

    // Removing yourself means leaving the project.
    @DeleteMapping("/members/{memberUserId}")
    public ResponseEntity<Void> removeMember(@AuthenticationPrincipal Jwt jwt,
                                             @PathVariable Long projectId,
                                             @PathVariable Long memberUserId) {
        memberService.removeMember(userId(jwt), projectId, memberUserId);
        return ResponseEntity.noContent().build();
    }

    private Long userId( Jwt jwt){
        return Long.valueOf(jwt.getSubject());
    }
}
