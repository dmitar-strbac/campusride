<div align="center">

# 🚗 CampusRide

### Same direction. Better company.

A student carpooling platform for finding rides, sharing costs, and connecting with fellow travelers.

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![React](https://img.shields.io/badge/React-TypeScript-61DAFB?style=flat-square&logo=react&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=flat-square&logo=docker&logoColor=white)

[Features](#-features) · [Architecture](#architecture) · [Getting Started](#-getting-started) · [Roadmap](#-roadmap)

</div>

## 💡 About the Project

CampusRide helps university students organize shared intercity trips — from finding a ride and reserving seats to coordinating pickup details and reviewing the experience.

Instead of spreading ride offers, booking requests, and conversations across group posts and messaging apps, CampusRide brings the entire journey into one platform.

Built as a full-stack portfolio project, it combines a straightforward user experience with transactional booking workflows, real-time communication, and event-driven notifications.

## 📸 Preview

> Screenshots and a short walkthrough will be added once the interface is finalized.

## ✨ Features

|     | Feature          | What it offers                                                                      |
| --- | ---------------- | ----------------------------------------------------------------------------------- |
| 🔎  | Ride discovery   | Find trips by origin, destination, departure date, and available seats.             |
| 🚗  | Ride management  | Publish offers, manage departures, and track completed or cancelled trips.          |
| 🎟️  | Seat bookings    | Request seats and manage approvals, rejections, and cancellations.                  |
| 💬  | Group chat       | Coordinate each ride with real-time messages, typing indicators, and unread counts. |
| 🔔  | Notifications    | Stay informed about booking decisions and ride updates.                             |
| 👤  | User profiles    | View traveler information, trip statistics, and community feedback.                 |
| ⭐  | Mutual ratings   | Review drivers and passengers after completed rides.                                |
| 🗺️  | Interactive maps | Explore ride routes and locations on a map.                                         |

See the [roadmap](#-roadmap) for implementation progress.

<a id="architecture"></a>

## 🏗️ Architecture

CampusRide is designed as a **modular monolith**, with a React frontend and a Spring Boot backend organized around business domains.

```mermaid
flowchart TD
    frontend["React + TypeScript"]
    backend["Spring Boot · Modular Monolith"]

    frontend <-->|REST API · STOMP over WebSocket| backend

    backend -->|Application data| postgres[("PostgreSQL")]
    backend -->|Caching · Presence · Rate limiting| redis[("Redis")]
    backend <-->|Asynchronous notifications| rabbit["RabbitMQ"]
```

The backend is organized into **Auth**, **Users**, **Rides**, **Bookings**, **Chat**, **Notifications**, and **Ratings** modules, each grouping its related API and business logic.

**PostgreSQL** stores persistent application data, **RabbitMQ** supports asynchronous notification processing, and **Redis** supports the caching and transient-state layer in the target architecture.

## 🔧 Technical Highlights

- **Concurrent booking protection** — transactional seat allocation with pessimistic locking.
- **Reliable notifications** — transactional outbox, publisher confirmations, and idempotent event processing.
- **Real-time communication** — authenticated STOMP messaging with participant-level access checks.
- **Backend-enforced permissions** — ownership and participation rules for rides, bookings, chat, and ratings.
- **Database integrity** — versioned Flyway migrations and constraints protecting business invariants.
- **Integration testing** — PostgreSQL-backed tests with Testcontainers, including concurrent booking scenarios.
- **Consistent development tooling** — reproducible local infrastructure and automated code-quality checks.

## 🛠️ Tech Stack

| Area                   | Technologies                                                      |
| ---------------------- | ----------------------------------------------------------------- |
| Backend                | Java 21, Spring Boot, Spring Security, Spring Data JPA, Hibernate |
| Frontend               | React, TypeScript, Vite, Tailwind CSS, React Router               |
| Data & Messaging       | PostgreSQL, Redis, RabbitMQ, STOMP over WebSocket                 |
| Maps & API Clients     | Leaflet, Axios                                                    |
| API & Migrations       | Swagger / OpenAPI, Flyway                                         |
| Testing                | JUnit 5, Mockito, MockMvc, Testcontainers                         |
| Development & Delivery | Docker Compose, GitHub Actions, Maven Wrapper, Git hooks          |
| Code Quality           | Spotless, ESLint, Prettier                                        |

## 🚀 Getting Started

### Prerequisites

- Java 21
- Node.js and npm
- Docker with Docker Compose

### Clone

```bash
git clone https://github.com/dmitar-strbac/campusride.git
cd campusride
```

### Start infrastructure

```bash
docker compose up -d
```

### Backend

Create `backend/local.properties` for local configuration. This file is ignored by Git:

```properties
JWT_SECRET=your_base64_encoded_secret
DB_URL=jdbc:postgresql://localhost:5432/campusride
DB_USERNAME=postgres
DB_PASSWORD=postgres
```

```bash
cd backend
./mvnw spring-boot:run   # .\mvnw.cmd spring-boot:run on Windows
```

Flyway applies database migrations on startup.

### Frontend

Copy `frontend/.env.example` to `frontend/.env`, then run:

```bash
cd frontend
npm ci
npm run dev
```

After starting the application:

| Service             | URL                                   |
| ------------------- | ------------------------------------- |
| Frontend            | http://localhost:5173                 |
| Backend API         | http://localhost:8080                 |
| Swagger UI          | http://localhost:8080/swagger-ui.html |
| RabbitMQ Management | http://localhost:15672                |

## 📁 Project Structure

```
campusride
│
├── backend
├── frontend
├── docker-compose.yml
└── README.md
```

## 🧪 Quality & Tooling

The project follows automated code quality checks before every commit.

- ESLint for frontend static analysis
- Prettier for frontend code formatting
- Spotless (Google Java Format) for backend formatting
- Git pre-commit hooks for automated quality checks
- Docker Compose for local development
- GitHub Actions CI for build and test automation

Run the backend tests and verification checks:

```bash
cd backend
./mvnw verify
```

On Windows, use `.\mvnw.cmd verify`.

Run frontend checks from the repository root in a separate terminal:

```bash
cd frontend
npm run lint
npm run build
```

## 📌 Roadmap

- [x] Project setup
- [x] Authentication
- [x] Ride management
- [x] Booking workflow
- [x] Chat
- [x] Notifications
- [ ] Ratings
- [ ] Maps
- [ ] CI/CD
- [ ] Deployment

## 📄 License

This project is licensed under the **MIT License**.
See the `LICENSE` file for details.

## 👤 Author

**Dmitar Štrbac**
📧 Contact: [dmitarstrbac04@gmail.com](mailto:dmitarstrbac04@gmail.com)
🗓️ 2026
