package com.devsaif.task.management.mapper;

import com.devsaif.task.management.dto.request.ProjectRequest;
import com.devsaif.task.management.dto.response.ProjectResponse;
import com.devsaif.task.management.entity.ProjectEntity;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ProjectMapper {

    ProjectEntity toEntity(ProjectRequest projectRequest);

    ProjectResponse toDto(ProjectEntity projectEntity);

}
