# Patient Management System

A Spring Boot modular monolith for managing patient records, doctors, and appointments. The frontend is built with Next.js. The backend uses one PostgreSQL database and JWT authentication.

## Architecture

```text
Next.js frontend (Vercel)
        |
        | HTTPS + Bearer JWT
        v
Spring Boot application (Render)
  ├── Authentication module
  ├── Patient module
  ├── Doctor domain model
  └── Appointment domain model
        |
        v
PostgreSQL (Neon)
```

This branch is intentionally a modular monolith: one deployable Spring Boot application, one REST API, and one PostgreSQL database. There is no API Gateway, service-to-service HTTP, Kafka, or gRPC in the target architecture.

## Domain model

The core relational model contains four tables:

| Table | Responsibility |
|---|---|
| `users` | Website accounts used by operators to sign in |
| `patients` | Patient demographic and contact information |
| `doctors` | Doctor details and availability |
| `appointments` | Appointment records linking one patient to one doctor |

A website `User` is not a `Patient` or a `Doctor`. The authenticated user manages the domain records. Doctor weekly availability is stored as JSONB on the doctor row, so it does not introduce a fifth relational table.

Relationships:
- One Patient has many Appointments.
- One Doctor has many Appointments.
- Each Appointment references exactly one Patient and one Doctor.

Appointment booking rules (doctor overlap prevention, same-patient/same-doctor/day uniqueness, and doctor availability enforcement) belong in the booking service/transaction layer. They are not yet implemented by this entity-model foundation.

## Current backend functionality

- User registration and login with BCrypt password hashing and JWT issuance.
- JWT-protected patient CRUD endpoints.
- JPA entities and relationships for Patient, Doctor, and Appointment.
- Doctor weekly availability value objects stored in PostgreSQL JSONB.
- Optional patient email and SMS notifications.

Doctor and appointment CRUD/booking APIs are intentionally future work. The current scope is the domain model and consolidation of the existing authentication and patient functionality.

## API endpoints

Authentication (public):
- `POST /auth/register`
- `POST /auth/login`

Patient management (JWT required):
- `GET /api/patients`
- `GET /api/patients/{id}`
- `POST /api/patients`
- `PUT /api/patients/{id}`
- `DELETE /api/patients/{id}`

Registration currently expects `name`, `email`, `password`, and `captchaToken`. The frontend must be configured with a matching reCAPTCHA site key and the backend with `RECAPTCHA_SECRET_KEY`.

## Technology

- Java 21
- Spring Boot 3.5.x
- Spring MVC, Spring Data JPA, Spring Security
- PostgreSQL 16 (Neon in hosted environments)
- JWT (JJWT) and BCrypt
- Next.js (Vercel)
- Docker Compose for local development
- Maven and GitHub Actions

## Run locally

Prerequisites: Java 21, Maven (or the included Maven wrapper), Docker Desktop, and Node.js for the frontend.

1. Copy `.env.example` to `.env`.
2. Set `DB_PASSWORD` and a Base64-encoded `JWT_SECRET` containing at least 32 random bytes.
3. Set `RECAPTCHA_SECRET_KEY` if you want registration to verify real reCAPTCHA tokens.
4. Start the backend and PostgreSQL:

```bash
docker compose up --build
```

The backend listens on `http://localhost:8080`; PostgreSQL is available internally to the backend. Configure the frontend's `NEXT_PUBLIC_API_BASE_URL` as `http://localhost:8080` and `NEXT_PUBLIC_RECAPTCHA_SITE_KEY` for registration.

To run the backend directly:

```bash
cd patient-service
./mvnw spring-boot:run
```

Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, and `JWT_SECRET` in the environment first.

## Deployment

- Frontend: Vercel
- Backend: Render (Docker deployment from `patient-service/Dockerfile`)
- Database: Neon PostgreSQL

See [DEPLOYMENT_CLOUD_RUN_NEON.md](./DEPLOYMENT_CLOUD_RUN_NEON.md) for the updated deployment and legacy-data migration notes.

## Important notes

- Hibernate schema auto-update is retained for this portfolio project. Before production use, introduce Flyway or Liquibase migrations.
- Do not commit populated environment files, JWT secrets, CAPTCHA secrets, or database credentials.
- Existing data from the former `auth` and `patient` PostgreSQL schemas must be copied into the new `public` schema before pointing the new backend at that database. Follow the SQL migration instructions in the deployment guide.
- Booking invariants are not yet guaranteed by the current entity mappings; implement and test them transactionally before enabling appointment booking.
