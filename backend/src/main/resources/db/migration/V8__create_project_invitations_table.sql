-- Invitations: the only way into a project. An owner or admin invites a registered user;
-- the user accepts (becomes a member) or rejects.

CREATE TABLE project_invitations
(
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    project_id      BIGINT      NOT NULL,
    invited_user_id BIGINT      NOT NULL,
    invited_by      BIGINT      NOT NULL,
    role            VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL,
    expires_at      DATETIME(6) NOT NULL,
    created_at      DATETIME(6) NOT NULL,
    responded_at    DATETIME(6) NULL,

    -- Filled only while the invitation is PENDING and NULL otherwise. MySQL allows many NULLs in a
    -- unique index, so the unique index below means "at most one pending invitation per project and user".
    pending_slot    VARCHAR(45) GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN CONCAT(project_id, '-', invited_user_id) END) STORED,

    PRIMARY KEY (id),
    CONSTRAINT uk_project_invitations_one_pending UNIQUE (pending_slot),
    -- RESTRICT (not CASCADE): MySQL does not allow CASCADE on a column used by a stored generated column.
    CONSTRAINT fk_project_invitations_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_invitations_invited_user FOREIGN KEY (invited_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_invitations_invited_by FOREIGN KEY (invited_by) REFERENCES users (id) ON DELETE RESTRICT
);

CREATE INDEX idx_project_invitations_project_status ON project_invitations (project_id, status);
CREATE INDEX idx_project_invitations_user_status ON project_invitations (invited_user_id, status);