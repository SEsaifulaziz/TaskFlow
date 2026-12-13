package com.devsaif.task.management.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(

        name = "Projects",
        description = "Create and manage projects. Only members of a project can see it."
)

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

}
