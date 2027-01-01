# TaskFlow

TaskFlow is a multi-user task and project management application designed to help individuals and teams organize tasks, collaborate through projects, and track their progress.

## Repository Structure

TaskFlow is maintained in a single repository containing the application components and shared documentation.

| Component | Description |
|---|---|
| Backend | Spring Boot REST API |
| Frontend | Frontend application (planned) |
| Docs | Project documentation |

## Architecture

```text
TaskFlow/
├── .github/
│   └── workflows/
├── backend/
│   ├── src/
│   ├── docs/
│   ├── pom.xml
│   └── README.md
├── docs/
│   └── project-permissions.md
├── frontend/       # Planned
├── .gitignore
└── README.md
```

## Features

- User registration and authentication
- Personal task management
- Task priorities, statuses, and due dates
- Task filtering and pagination
- Project creation and management
- Project membership and role-based access control
- Project invitations
- Task assignment and collaboration
- Soft deletion and task restoration
- Task dashboard and statistics

## Technology Stack

**Backend**
- Java
- Spring Boot
- Spring Data JPA
- MySQL
- Spring Security and JWT
- MapStruct
- Maven

**Frontend**

Frontend development is planned.

## Getting Started

### Clone the repository

```bash
git clone https://github.com/SEsaifulaziz/TaskFlow.git
cd TaskFlow
```

### Backend Setup

The backend is located in the `backend/` directory.

```bash
cd backend
```

The backend README contains instructions for environment configuration, database setup, API documentation, and running the application.

See [Backend README](backend/README.md).

## Documentation

- [Project Permissions](docs/project-permissions.md)

## Development

TaskFlow uses a single repository to manage the application components and shared documentation.

The backend and frontend are organized into separate directories within the root repository.

Contributions and improvements are welcome.
