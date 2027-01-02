# Project roles and permissions

Two kinds of roles exist and they are different things:

- **Platform role** (`users.platform_role`): `ROLE_USER` or `ROLE_SUPER_ADMIN`. Applies to the whole platform.
- **Project role** (`project_members.role`): `OWNER`, `ADMIN` or `MEMBER`. Applies to one project only.

## Who can see a project

Only its members. Anyone else gets **404 Not Found**, exactly as if the project did not exist, so project ids
cannot be probed. A member who lacks the right for an action gets **403 Forbidden**.

## Permission matrix

| Action | OWNER | ADMIN | MEMBER |
|---|---|---|---|
| See the project and its members | yes | yes | yes |
| Rename / edit the project | yes | yes | no |
| Invite a person as MEMBER | yes | yes | no |
| Invite a person as ADMIN | yes | no | no |
| See / revoke the project's pending invitations | yes | yes | no |
| Remove a member | yes | yes | no |
| Remove an admin | yes | no | no |
| Change a member's role | yes | no | no |
| Transfer ownership | yes | no | no |
| Archive / restore the project | yes | no | no |
| Leave the project | no (transfer ownership first) | yes | yes |

## Tasks inside a project

A task is either **personal** (no project, visible only to its creator) or belongs to **one project**.
A task never moves between a project and your personal list.

| Action | OWNER | ADMIN | MEMBER |
|---|---|---|---|
| See the project's tasks | yes | yes | yes |
| Create a task | yes | yes | yes |
| Assign a task to any member / unassign | yes | yes | yes |
| Change the status | yes | yes | yes |
| Edit title, description, due date, priority | yes | yes | only if creator or assignee |
| Delete a task (moves it to the trash) | yes | yes | only if creator |
| See the trash | yes | yes | yes |
| Restore a task from the trash | yes | yes | only if creator |

- The assignee must be a member of the project (checked by the service and by a composite foreign key in V7).
- When a member is removed or leaves, their tasks become unassigned.
- In an archived project nothing about tasks can change.
- A task id that belongs to another project returns 404 on this project's URL.
- Deleting is a **soft delete**: the task gets `deleted_at` and disappears from lists, counts and lookups (a normal
  request for it gives 404), but the row stays and can be restored. Nothing removes trash automatically yet, and
  there is no permanent delete yet.
- Restoring a task from an archived project is not allowed (409). A task id that is not in the trash gives 404.
- A task in the trash is not editable, assignable or visible in the dashboard counts.
- If a member leaves, their tasks are unassigned, including the ones in the trash.
- Personal tasks have their own trash (`/api/tasks/trash`), visible only to their creator.

## Rules that always hold

- A project has **exactly one owner**. The database enforces "at most one" with a generated column and a
  unique index (migration V6); the service never creates a second one.
- The owner cannot be removed, cannot leave, and cannot have the role changed. The owner transfers ownership
  to another member first; the old owner then becomes an `ADMIN`.
- Nobody can be given the `OWNER` role through an invitation or "change role". Only "transfer ownership" does that.
- A user can be in a project only once (unique `project_id, user_id`).
- An **archived** project is read-only: no edits and no member changes, except that a member may still leave.
  Only the owner can restore it. Projects are never deleted from the API.

## Invitations

The only way into a project. There is no "add a member directly" any more.

1. An owner or admin invites a **registered, enabled** user by email, with the role `MEMBER` (default) or `ADMIN`
   (only the owner can invite an admin). `OWNER` cannot be invited.
2. The invited user sees it in `GET /api/invitations` and **accepts** (a `project_members` row is created with the
   invited role) or **rejects**.
3. An owner or admin can **revoke** an invitation that is still pending.

| Rule | Result |
|---|---|
| Invitations stay valid for 7 days | afterwards the invitation shows as `EXPIRED` and cannot be accepted (409) |
| Only one pending invitation per project and person | a second one gives 409 (the database enforces it with a generated column, V8) |
| The person is already a member | 409 |
| The project is archived | inviting and accepting give 409 |
| Somebody else's invitation id | 404 |
| An invitation that was already accepted, rejected, revoked or expired | 409 when you answer or revoke it |

Expiry is checked when the invitation is read or answered. No background job changes the status in the database;
an old pending row is closed (set to `EXPIRED`) the next time the same person is invited again.
Invitations for people who have no account yet, e-mails and join requests come in later steps.

## Activity log

Every project keeps a history of what happened in it. Any member can read it; someone outside the project gets 404.

| Recorded | Who is named |
|---|---|
| Project created, updated, archived, restored | the person who did it |
| Task created, edited, status changed, assigned, unassigned, deleted, restored | the person who did it (and the assignee) |
| Invitation sent, revoked, rejected; person joined | the person who did it (and the invited person) |
| Member removed, left, role changed, ownership transferred | the person who did it (and the member) |

- `GET /api/projects/{projectId}/activity` is paged (`page`, `size`, at most 100) and always newest first. There is no `sort` parameter.
- `?taskId=5` returns only the history of task 5.
- Each entry has a ready `message`, for example `Sara assigned task "Design" to Ali`, plus the ids and names to build your own text.
- The entry is saved in the same transaction as the change, so the history can never disagree with the data.
- Entries are never edited or deleted, and the task title is written into the text when the event happens, so later renames do not change old entries.
- Personal tasks are not logged; only their owner sees them.
- History starts when the feature is installed. Older changes are not reconstructed.
