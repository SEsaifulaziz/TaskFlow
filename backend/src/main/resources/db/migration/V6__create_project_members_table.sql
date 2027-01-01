
-- who belongs to which project, and with which project role (OWNER, ADMIN, MEMBER).

CREATE TABLE project_members
(
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    project_id BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    role       VARCHAR(20) NOT NULL,
    joined_at  DATETIME(6) NOT NULL,

    -- Holds the project id only for the OWNER row and NULL for everyone else.
    -- MySQL allows many NULLs in a unique index, so the unique index below means
    -- "at most one OWNER per project", enforced by the database itself.
    owner_project_id BIGINT GENERATED ALWAYS AS (CASE WHEN role = 'OWNER' THEN project_id END) STORED,

    PRIMARY KEY (id),
    -- A user can be in a project only once. also needed later for a foreign key form tasks.
    CONSTRAINT uk_project_members_project_user UNIQUE (project_id, user_id),
    CONSTRAINT un_project_members_one_owner UNIQUE (owner_project_id),
    -- RESTRICT (not CASCADE): MySQL does not allow CASCADE on a column user by a stored generated column.
    CONSTRAINT fk_project_members_project FOREIGN KEY (project_id) REFERENCES projects (id) ON DELETE RESTRICT,
    CONSTRAINT fk_project_members_user FOREIGN KEY (user_id) REFERENCES  users (id) ON DELETE RESTRICT
)