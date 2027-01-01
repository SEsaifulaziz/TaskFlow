# TaskFlow

TaskFlow is a multi-user task and project management application designed to help individuals and teams organize tasks, collaborate through projects, and track their progress.

## Project Repositories

TaskFlow is organized into separate repositories:

| Component | Repository | Description |
|---|---|---|
| Main repository | [TaskFlow](https://github.com/SEsaifulaziz/TaskFlow) | Project documentation and submodule configuration |
| Backend | [taskflow-backend](https://github.com/SEsaifulaziz/taskflow-backend) | Spring Boot REST API |
| Frontend | Coming soon | Frontend application |

## Architecture

```text
TaskFlow/
├── .github/
│   └── workflows/
├── docs/
│   └── project-permissions.md
├── backend/       # Backend Git submodule
├── frontend/      # Frontend Git submodule (planned)
├── .gitmodules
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

## Getting Started

### Clone the complete project

Use recursive cloning to download the root repository and its submodules:

```bash
git clone --recurse-submodules https://github.com/SEsaifulaziz/TaskFlow.git
cd TaskFlow
```

If you already cloned the repository without submodules:

```bash
git submodule update --init --recursive
```

### Backend Setup

The backend has its own README containing the environment configuration, database setup, API documentation, and instructions for running the application.

See [Backend Repository](https://github.com/SEsaifulaziz/taskflow-backend).

## Documentation

- [Project Permissions](docs/project-permissions.md)

## Development

The root repository manages the overall project structure and shared documentation. Backend and frontend development are maintained independently in their respective repositories.

Contributions and improvements are welcome.