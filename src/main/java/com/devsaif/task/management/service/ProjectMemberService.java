package com.devsaif.task.management.service;

import com.devsaif.task.management.dto.request.AddMemberRequest;
import com.devsaif.task.management.dto.request.TransferOwnerShipRequest;
import com.devsaif.task.management.dto.response.MemberResponse;
import com.devsaif.task.management.entity.ProjectRole;

import java.util.List;

public interface ProjectMemberService {

    List<MemberResponse> getMembers(Long actorId, Long projectId);

    MemberResponse addMember(Long actorId, Long projectId, AddMemberRequest request);

    MemberResponse changeRole(Long actorId, Long projectId, Long targetUserId, ProjectRole role);

    // Removes a member. When the actor and the target are the same user, the user leaves the project.
    void removeMember(Long actorId, Long projectId, Long targetId);

    void transferOwnerShip(Long actorId, Long projectId, Long ownerId);
}
