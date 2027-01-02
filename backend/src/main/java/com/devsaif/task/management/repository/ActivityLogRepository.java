package com.devsaif.task.management.repository;

import com.devsaif.task.management.entity.ActivityLogEntity;
import com.devsaif.task.management.entity.ActivityTargetType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ActivityLogRepository extends JpaRepository<ActivityLogEntity, Long> {

    // The feed of a project, newest first. With a target (for example one task) only its history is returned.
    // The order is fixed here, so callers cannot sort by a column that does not exist.
    @Query("""
            SELECT a FROM ActivityLogEntity a
            WHERE a.projectId = :projectId
            AND (:targetId IS NULL OR (a.targetType = :targetType AND a.targetId = :targetId))
            ORDER BY a.createdAt DESC, a.id DESC
            """)
    Page<ActivityLogEntity> findFeed(
            @Param("projectId") Long projectId,
            @Param("targetType") ActivityTargetType targetType,
            @Param("targetId") Long targetId,
            Pageable pageable
    );
}
