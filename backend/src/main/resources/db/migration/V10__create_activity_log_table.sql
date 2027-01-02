-- Who did what in a project. Rows are only ever added, never changed or deleted.
CREATE TABLE activity_log
(
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    project_id      BIGINT       NOT NULL,
    actor_id        BIGINT       NOT NULL,
    action          VARCHAR(40)  NOT NULL,
    target_type     VARCHAR(20)  NOT NULL,
    target_id       BIGINT       NULL,
    -- The other person in the event (the assignee, the invited user, the member whose role changed).
    related_user_id BIGINT       NULL,
    -- A short sentence without the actor's name. "{user}" is replaced by the related user's name when it is read.
    summary         VARCHAR(500) NOT NULL,
    created_at      DATETIME(6)  NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT fk_activity_log_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_activity_log_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_activity_log_related_user FOREIGN KEY (related_user_id) REFERENCES users (id) ON DELETE RESTRICT
);

-- The project feed, newest first.
CREATE INDEX idx_activity_log_project_created ON activity_log (project_id, created_at);
-- The history of one task.
CREATE INDEX idx_activity_log_target ON activity_log (project_id, target_type, target_id);
