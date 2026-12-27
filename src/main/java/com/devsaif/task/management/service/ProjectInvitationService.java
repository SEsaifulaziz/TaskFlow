package com.devsaif.task.management.service;

import com.devsaif.task.management.dto.request.InviteRequest;
import com.devsaif.task.management.dto.response.InvitationResponse;
import com.devsaif.task.management.dto.response.MemberResponse;

import java.util.List;

public interface ProjectInvitationService {

    // Owner or admin invites a registered user. An invitation is valid for 7 days.
    InvitationResponse invite(Long actorId, Long projectId, InviteRequest request);

    // The pending invitations of a project (owner or admin).
    List<InvitationResponse> getProjectInvitations(Long actorId, Long projectId);

    // Withdraws a pending invitation (owner or admin).
    void revoke(Long actorId, Long projectId, Long invitationId);

    // The pending invitations of the signed-in user.
    List<InvitationResponse> getMyInvitations(Long userId);

    // The invited user joins the project with the invited role.
    MemberResponse accept(Long userId, Long invitationId);

    void reject(Long userId, Long invitationId);
}
