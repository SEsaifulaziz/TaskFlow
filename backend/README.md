# TaskFlow - Task Management Backend

Spring Boot REST API for managing tasks and projects. It is the backend foundation of TaskFlow, a
multi-user task and project management platform (see the roadmap below).

**Stack:** Java 17, Spring Boot 4, Spring Data JPA, MySQL, MapStruct, Lombok, springdoc OpenAPI.

## Run locally

1. Create a MySQL user for the app (do not use `root`).
2. Set the environment variables from `.env.example` (`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, optionally `DB_URL`).
   `JWT_SECRET` is a random string of at least 32 characters, for example from `openssl rand -base64 48`.
3. Start the app:

```bash
./mvnw spring-boot:run
```

Swagger UI: http://localhost:8080/swagger-ui.html  
Health check: http://localhost:8080/actuator/health

## Tests

```bash
./mvnw test
```

Tests use an in-memory H2 database (`test` profile); no MySQL is required.

## Current API

Public endpoints: register, login, Swagger UI and `/actuator/health`. Everything else needs the header
`Authorization: Bearer <token>`.

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Create an account (name, email, password of 8-72 characters) |
| POST | `/api/auth/login` | Log in, returns an access token |
| GET | `/api/users/me` | The signed-in account |
| POST | `/api/tasks` | Create a task |
| GET | `/api/tasks?status=&priority=&page=&size=&sort=` | List your tasks (filter + pagination) |
| GET | `/api/tasks/{id}` | Get one of your tasks |
| PUT | `/api/tasks/{id}` | Update a task (status/priority kept if omitted) |
| DELETE | `/api/tasks/{id}` | Move a task to the trash (204) |
| GET | `/api/tasks/trash` | Your deleted personal tasks |
| POST | `/api/tasks/{id}/restore` | Take a task out of the trash |
| GET | `/api/tasks/dashboard` | Statistics of your tasks |
| POST | `/api/projects` | Create a project (you become its owner) |
| GET | `/api/projects?archived=` | The projects you belong to |
| GET | `/api/projects/{projectId}` | One project (members only) |
| PUT | `/api/projects/{projectId}` | Rename / edit (owner, admin) |
| POST | `/api/projects/{projectId}/archive` | Archive (owner) |
| POST | `/api/projects/{projectId}/unarchive` | Restore (owner) |
| GET | `/api/projects/{projectId}/members` | List members |
| PUT | `/api/projects/{projectId}/members/{userId}/role` | Change a role (owner) |
| DELETE | `/api/projects/{projectId}/members/{userId}` | Remove a member, or leave (yourself) |
| POST | `/api/projects/{projectId}/transfer-ownership` | Make another member the owner (owner) |
| POST | `/api/projects/{projectId}/invitations` | Invite a registered user by email (owner, admin; only the owner can invite an admin) |
| GET | `/api/projects/{projectId}/invitations` | Pending invitations of the project (owner, admin) |
| DELETE | `/api/projects/{projectId}/invitations/{invitationId}` | Revoke a pending invitation (owner, admin) |
| GET | `/api/invitations` | Invitations waiting for you |
| POST | `/api/invitations/{invitationId}/accept` | Accept: you become a member with the invited role |
| POST | `/api/invitations/{invitationId}/reject` | Reject (204) |
| POST | `/api/projects/{projectId}/tasks` | Create a task in a project (any member) |
| GET | `/api/projects/{projectId}/tasks?status=&priority=&assignedTo=&page=&size=` | List the project's tasks |
| GET | `/api/projects/{projectId}/tasks/{taskId}` | One task |
| PUT | `/api/projects/{projectId}/tasks/{taskId}` | Edit (creator, assignee, admin, owner) |
| PATCH | `/api/projects/{projectId}/tasks/{taskId}/status` | Change the status (any member) |
| PUT | `/api/projects/{projectId}/tasks/{taskId}/assignee` | Assign to a member, or `null` to unassign (any member) |
| DELETE | `/api/projects/{projectId}/tasks/{taskId}` | Move to the trash (creator, admin, owner) |
| GET | `/api/projects/{projectId}/tasks/trash` | The project's deleted tasks (any member) |
| POST | `/api/projects/{projectId}/tasks/{taskId}/restore` | Take a task out of the trash (creator, admin, owner) |
| GET | `/api/projects/{projectId}/activity?taskId=&page=&size=` | The project's history, newest first (any member). `taskId` shows one task's history |

Personal tasks (`/api/tasks`) belong to the account that created them; another user's task id returns 404. Project roles and
who may do what are in [docs/project-permissions.md](docs/project-permissions.md).

**Upgrading an existing database:** V7 only adds two nullable columns, so existing tasks stay personal. V8 only creates the
`project_invitations` table. V9 adds two nullable columns to `tasks` (`deleted_at`, `deleted_by`); nothing existing is deleted or changed. V10 creates the `activity_log` table; history starts from the day you apply it (older events are not reconstructed). Nothing else changes in the database, but `POST /api/projects/{projectId}/members` no longer
exists: people join a project through an invitation.

Earlier upgrade note: migration V4 gives old tasks to the earliest registered account. If no
account exists yet, old tasks are deleted because they cannot belong to anyone.

## Roadmap

Comments, activity history,
notifications, hardening (refresh tokens, rate limiting, CORS), analytics, Docker and CI/CD. See the development life cycle document.
