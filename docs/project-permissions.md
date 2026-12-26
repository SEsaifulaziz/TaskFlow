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
| Add a member (role MEMBER) | yes | yes | no |
| Add an admin | yes | no | no |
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
| Delete a task | yes | yes | only if creator |

- The assignee must be a member of the project (checked by the service and by a composite foreign key in V7).
- When a member is removed or leaves, their tasks become unassigned.
- In an archived project nothing about tasks can change.
- A task id that belongs to another project returns 404 on this project's URL.
- Deleting is permanent for now; soft delete (restore) comes in a later step.

## Rules that always hold

- A project has **exactly one owner**. The database enforces "at most one" with a generated column and a
  unique index (migration V6); the service never creates a second one.
- The owner cannot be removed, cannot leave, and cannot have the role changed. The owner transfers ownership
  to another member first; the old owner then becomes an `ADMIN`.
- Nobody can be given the `OWNER` role through "add member" or "change role". Only "transfer ownership" does that.
- A user can be in a project only once (unique `project_id, user_id`).
- An **archived** project is read-only: no edits and no member changes, except that a member may still leave.
  Only the owner can restore it. Projects are never deleted from the API.

## Temporary shortcut: adding members

For now an owner or admin adds an existing, enabled user directly by **email**. This is replaced by invitations
(the invited user accepts or rejects) in a later step, as described in the design.
