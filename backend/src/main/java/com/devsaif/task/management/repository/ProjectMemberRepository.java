package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.ProjectMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectMemberRepository extends JpaRepository<ProjectMemberEntity, Long> {

    Optional<ProjectMemberEntity> findByProjectIdAndUserId(Long project_id, Long userId);

    boolean existsByProjectIdAndUserId(Long projectId, Long userId);

    List<ProjectMemberEntity> findByProjectId(Long projectId);

    List<ProjectMemberEntity> findByUserId(Long userId);
}
