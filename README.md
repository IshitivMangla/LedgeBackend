# Ledge ERP — Backend (Spring Boot 3.5 + PostgreSQL + Flyway)

Standalone backend service repository for **Ledge ERP**.

## Local Setup (Supabase)
1. Copy `.env.example` to `.env` and fill in your Supabase **Session Pooler** (port `5432`) credentials.
2. Run the backend:
   ```powershell
   mvn spring-boot:run
   ```
   - Health check: `http://localhost:8080/actuator/health`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`

> To run locally with an embedded H2 database instead of `.env` / Supabase:
> ```powershell
> mvn spring-boot:run -Dspring-boot.run.arguments="--spring.profiles.active=local"
> ```

## Tests
```powershell
mvn test
```

## Deploy to Render (from this standalone repo)
1. Push this `backend` folder as its own GitHub repository.
2. In Render Dashboard: **New + -> Blueprint** (uses `render.yaml`) or **New + -> Web Service** (Docker, `Dockerfile`).
3. Set environment variables when prompted:
   - `DB_URL` (`jdbc:postgresql://aws-1-...pooler.supabase.com:5432/postgres?sslmode=require`)
   - `DB_USERNAME` (`postgres.<PROJECT_REF>`)
   - `DB_PASSWORD` (your Supabase DB password)
   - `CORS_ALLOWED_ORIGINS` (`https://<your-frontend-app>.onrender.com`)
