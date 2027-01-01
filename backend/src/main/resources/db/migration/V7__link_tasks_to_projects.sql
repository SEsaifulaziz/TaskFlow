-- A task is either personal (project_id is NULL) or belongs to one project.
-- assigned_to is the member of that project the task is assigned to (or NULL).
ALTER TABLE tasks
    ADD COLUMN project_id  BIGINT NULL,
    ADD COLUMN assigned_to BIGINT NULL;

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE RESTRICT,
    -- Composite key: the assignee must be a member of the same project.
    -- MySQL (InnoDB) does not check it when project_id or assigned_to is NULL.
    -- RESTRICT: a member who still has assigned tasks cannot be removed; the service unassigns them first.
    ADD CONSTRAINT fk_tasks_assignee_member FOREIGN KEY (project_id, assigned_to)
        REFERENCES project_members (project_id, user_id) ON DELETE RESTRICT;

-- Project task list, filtered by status.
CREATE INDEX idx_tasks_project_status ON tasks (project_id, status);
-- Tasks assigned to one user.
CREATE INDEX idx_tasks_assigned_to ON tasks (assigned_to);
