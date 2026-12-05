# Deploy Patient Management System — Render, Vercel and Neon

This branch now targets a modular monolith deployment:

- **Frontend:** Next.js on Vercel
- **Backend:** one Spring Boot application on Render
- **Database:** one PostgreSQL database on Neon

The backend source and Dockerfile are in `patient-service/`. Despite the folder's historical name, this is now the complete backend application, including authentication and the patient/doctor/appointment domain model.

## 1. Prepare Neon PostgreSQL

Create a Neon project and database. Copy its direct connection details and use SSL. The backend expects a JDBC URL:

```text
jdbc:postgresql://YOUR_NEON_HOST/YOUR_DATABASE?sslmode=require
```

Configure one database user that can create and modify tables in the schema used by the app. The current configuration uses the `public` schema.

### Existing database: preserve old data before switching

The previous deployment used two schemas in the same PostgreSQL database:
- `auth.users`
- `patient.patients`

The monolith maps both entities into `public`. Before deploying against the old Neon database, run the following migration in Neon SQL Editor using a database owner/admin role. It copies existing user and patient rows without overwriting rows already present in the destination.

```sql
DO $$
BEGIN
    IF to_regclass('auth.users') IS NOT NULL THEN
        EXECUTE $copy$
            INSERT INTO public.users (id, email, password, role, name)
            SELECT id, email, password, role, name
            FROM auth.users
            ON CONFLICT (email) DO NOTHING
        $copy$;
    END IF;

    IF to_regclass('patient.patients') IS NOT NULL THEN
        EXECUTE $copy$
            INSERT INTO public.patients
                (id, name, email, phone, address, date_of_birth, registered_date)
            SELECT
                id, name, email, phone, address, date_of_birth, registered_date
            FROM patient.patients
            ON CONFLICT (id) DO NOTHING
        $copy$;
    END IF;
END $$;
```

Run this once, after taking a Neon backup/restore point and before switching the backend. Verify row counts in `public.users` and `public.patients`. Keep the old schemas until the new deployment has been validated; do not drop them as part of this migration. The new backend will create `doctors` and `appointments` tables on startup.

For a brand-new database, no copy step is required.

## 2. Configure backend environment variables

Create a Render Web Service from this repository and select branch `deployment/cloud-run-neon`.

Recommended service configuration:
- Runtime: Docker
- Root Directory: `patient-service`
- Dockerfile: `Dockerfile`
- Health check path: `/actuator/health`

Set these environment variables in Render:

| Variable | Value |
|---|---|
| `SPRING_DATASOURCE_URL` | Neon JDBC URL ending in `?sslmode=require` |
| `SPRING_DATASOURCE_USERNAME` | Neon database role |
| `SPRING_DATASOURCE_PASSWORD` | Neon database password |
| `JWT_SECRET` | Base64-encoded random secret containing at least 32 random bytes |
| `RECAPTCHA_SECRET_KEY` | Secret key paired with the frontend reCAPTCHA site key |
| `FRONTEND_ORIGIN` | Exact Vercel production origin, e.g. `https://your-app.vercel.app` |
| `MAIL_USERNAME` | Optional SMTP username |
| `MAIL_PASSWORD` | Optional SMTP password |
| `FAST2SMS_API_KEY` | Optional SMS API key |

Render supplies the `PORT` environment variable; the Spring Boot app listens on it. Do not hardcode a port for production.

Generate a JWT secret locally in PowerShell (do not share it or commit it):

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

The application Base64-decodes this secret for HMAC signing. Do not use a plain text password.

Registration uses Google reCAPTCHA. If the secret key is not configured, registration will not successfully verify CAPTCHA; configure both the frontend site key and backend secret key.

## 3. Configure Vercel

Set these environment variables in the Vercel project:

| Variable | Value |
|---|---|
| `NEXT_PUBLIC_API_BASE_URL` | Render backend URL, with no trailing slash |
| `NEXT_PUBLIC_RECAPTCHA_SITE_KEY` | Public reCAPTCHA site key |

Add the Vercel production domain to the reCAPTCHA site's allowed domains. The frontend values are read at build time, so redeploy the frontend after changing them.

The backend CORS configuration allows:
- `http://localhost:3000`
- the exact origin supplied in `FRONTEND_ORIGIN`

## 4. Local Docker Compose

Copy `.env.example` to `.env`, set the database password and JWT secret, then run:

```bash
docker compose up --build
```

The local backend is available at `http://localhost:8080`. The PostgreSQL container is private to the Compose network.

## 5. Verify the deployment

1. Open `https://YOUR_RENDER_SERVICE/actuator/health`; expect `UP`.
2. Register a website User with a valid reCAPTCHA token.
3. Log in and confirm a JWT is returned.
4. Use the JWT to create, read, update, and delete a Patient through `/api/patients`.
5. Verify existing users and patients were copied from the legacy schemas if migrating an existing database.

## Current scope and limitations

- Authentication and existing patient CRUD are included in the monolith.
- Patient, Doctor, and Appointment entities are defined with their relationships.
- Doctor weekly availability is stored as JSONB on the Doctor row. The core relational model remains four tables: `users`, `patients`, `doctors`, and `appointments`.
- Doctor and appointment CRUD endpoints and booking workflows are not implemented yet.
- The appointment entity alone does not enforce all booking rules. Before exposing booking, implement transactional checks and database-level protection for doctor time overlaps and the patient/same-doctor/same-calendar-day rule. Your business rule allows the same patient to have overlapping appointments with different doctors.
- Hibernate `ddl-auto=update` remains enabled for this portfolio stage. Add Flyway or Liquibase before production.
- This guide describes deployment configuration; it does not claim that Render, Vercel, or Neon have been configured or deployed.
