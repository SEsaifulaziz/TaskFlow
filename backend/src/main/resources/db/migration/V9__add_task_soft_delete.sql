-- Soft delete: a deleted task stays in the table with deleted_at set, so it can be restored.
-- NULL deleted_at means the task is not deleted.
ALTER TABLE tasks
    ADD COLUMN deleted_at DATETIME(6) NULL,
    ADD COLUMN deleted_by BIGINT      NULL;

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_deleted_by FOREIGN KEY (deleted_by) REFERENCES users (id) ON DELETE RESTRICT;

-- Trash of a project, and trash of one user's personal tasks.
CREATE INDEX idx_tasks_project_deleted ON tasks (project_id, deleted_at);
CREATE INDEX idx_tasks_creator_deleted ON tasks (created_by, deleted_at);