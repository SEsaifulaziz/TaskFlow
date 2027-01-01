CREATE TABLE projects
(
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    name           VARCHAR(100)  NOT NULL,
    description    VARCHAR(2000),
    archived       BOOLEAN       NOT NULL DEFAULT FALSE,
    archived_at    DATETIME(6),
    created_by     BIGINT        NOT NULL,
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    -- RESTRICT:  a user who created projects cannot be deleted.
    CONSTRAINT ft_projects_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
)