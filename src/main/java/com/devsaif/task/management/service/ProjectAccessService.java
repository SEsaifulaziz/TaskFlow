package com.devsaif.task.management.service;

import com.devsaif.task.management.entity.ProjectEntity;
import com.devsaif.task.management.entity.ProjectMemberEntity;
import com.devsaif.task.management.exception.ResourceNotFoundException;
import com.devsaif.task.management.repository.ProjectMemberRepository;
import com.devsaif.task.management.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProjectAccessService {

    private final ProjectRepository projectRepository;
    private  final ProjectMemberRepository memberRepository;

    public ProjectMemberEntity requireMember(Long projectId, Long userId) {
        return memberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> projectNotFound(projectId));
    }

    public ProjectEntity requireProject(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> projectNotFound(projectId));
    }

    private ResourceNotFoundException projectNotFound(Long projectId) {
        return new ResourceNotFoundException("Project with id " +projectId+ " not found");
    }

}
