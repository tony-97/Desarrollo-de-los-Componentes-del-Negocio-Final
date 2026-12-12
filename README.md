# SysBiblio — University Library Management API

Spring Boot 4.1.1 REST API (Java 21) with a hybrid persistence model: **MySQL 8** for
`Usuario`, `Libro`, and `Prestamo`, and **MongoDB 7** for the `Historial de Prestamo`
audit trail and revoked JWT tokens. Authentication is stateless JWT with `ADMIN` /
`USUARIO` roles.

## Prerequisites

- Java 21
- Docker (Docker Desktop on Windows)
- No Maven install needed: use the included wrapper (`.\mvnw.cmd` on Windows)

## Quick start (local profile)

```powershell
# 1. Start MySQL (:3306) and MongoDB (:27017)
docker compose up -d

# 2. Load the seed script (creates schema + sample data in the `sysbiblio` database)
cmd /c "docker exec -i sysbiblio-mysql mysql -uroot -prootpassword < seed.sql"

# 3. Run the app with the explicit `local` profile (port 8080)
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
# (equivalent: $env:SPRING_PROFILES_ACTIVE="local" before running)
```

Sin perfil explícito la app **no arranca** a propósito: no hay `spring.profiles.default`
ni secreto JWT por defecto en la configuración base (`app.jwt.secret=${JWT_SECRET}` sin
default, fail-fast). El perfil `local` aporta un secreto **DEV-ONLY** y defaults de
Docker local (incl. password de BD local); cualquier despliegue real debe definir
`JWT_SECRET` por entorno y usar el perfil `cloud`.

Notes on the seed:

- `seed.sql` is **self-contained**: it creates the `sysbiblio` database if needed and
  the `usuarios`, `libros`, and `prestamos` tables exactly as Hibernate generates them,
  then inserts sample data. It **drops and recreates** those three tables, so running it
  again wipes existing loans/books/users in that database.
- Docker Compose does **not** auto-run `seed.sql` (it is not mounted into
  `docker-entrypoint-initdb.d`), so the manual `docker exec` step above is required.
  If you ever mount it as an initdb script yourself, remember initdb scripts only run
  on first initialization of an empty volume — after changing the script you must run
  `docker compose down -v` (which deletes the MySQL/Mongo volumes) before `up -d`.
- Order does not matter: the app uses `ddl-auto=update`, so booting against an empty
  database creates the tables, and booting against the seeded database leaves the data
  untouched.

## Seeded credentials

| Email | Password | Rol |
|---|---|---|
| `admin@uni.edu` | `Admin123*` | `ADMIN` |
| `ana.garcia@uni.edu` | `Usuario123*` | `USUARIO` |
| `luis.perez@uni.edu` | `Usuario123*` | `USUARIO` |

> ⚠️ **Solo local/grading**: la cuenta `admin@uni.edu` / `Admin123*` (y el resto de
> credenciales sembradas) es para evaluación local. Cámbiela —o elimínela— antes de
> cualquier despliegue real.

Seed data: 5 libros (varied `categoria`/`stock`), 3 prestamos (2 `ACTIVO` with stock
already decremented, 1 `DEVUELTO`). Passwords are stored as real BCrypt hashes.

Verify login:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login `
  -ContentType "application/json" -Body '{"email":"admin@uni.edu","password":"Admin123*"}'
```

## Profiles and environment variables

There is intentionally **no default profile**: boot must select one explicitly —
`local` (exact flag above, or `SPRING_PROFILES_ACTIVE=local`) for Docker development,
or `cloud` for deployment. The `cloud` profile
(`application-cloud.properties`) has **no defaults** for the database/JWT values — they
must be supplied via environment variables (see `.env.example`); the base
`application.properties` likewise fails fast without `JWT_SECRET`.

| Variable | Local default | Cloud | Used for |
|---|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/sysbiblio` | required | MySQL JDBC URL (`spring.datasource.url`) |
| `DB_USERNAME` | `sysbiblio` | required | MySQL user |
| `DB_PASSWORD` | `sysbiblio` | required | MySQL password |
| `MONGO_URI` | `mongodb://localhost:27017/sysbiblio` | required | MongoDB URI (`spring.mongodb.uri`) |
| `JWT_SECRET` | DEV-ONLY Base64 default **only in the `local` profile** file (**set your own outside local**) | required | JWT HMAC secret, Base64, ≥256-bit decoded |
| `JWT_EXPIRATION_MS` | `3600000` | optional | Token lifetime in ms |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` | optional | Allowed frontend origins |
| `OPENLIBRARY_BASE_URL` | `https://openlibrary.org` | optional | External ISBN lookup base URL |
| `GOOGLEBOOKS_BASE_URL` | `https://www.googleapis.com/books/v1` | optional | External search base URL |
| `EXTERNAL_CONNECT_TIMEOUT_MS` / `EXTERNAL_READ_TIMEOUT_MS` | `5000` / `5000` | optional | External API timeouts |

Docker Compose variables (defaults in `.env.example`): `MYSQL_DATABASE=sysbiblio`,
`MYSQL_USER=sysbiblio`, `MYSQL_PASSWORD=sysbiblio`, `MYSQL_ROOT_PASSWORD=rootpassword`,
`MYSQL_PORT=3306`, `MONGO_DATABASE=sysbiblio`, `MONGO_PORT=27017`.

Run with the cloud profile (PowerShell):

```powershell
$env:DB_URL="jdbc:mysql://<cloud-host>:3306/<database>"
$env:DB_USERNAME="<cloud-db-user>"
$env:DB_PASSWORD="<cloud-db-password>"
$env:MONGO_URI="mongodb+srv://<user>:<password>@<cloud-cluster>/<database>"
$env:JWT_SECRET="<base64-secret>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=cloud"
```

## API documentation and Bruno collection

- Swagger UI: <http://localhost:8080/swagger-ui.html> (OpenAPI JSON at `/v3/api-docs`;
  authorize with the Bearer token from login)
- Bruno: open the `bruno/` folder as a collection (**Open Collection**), select the
  **Local** environment, run `auth/02-login` with the admin credentials, then paste the
  returned `token` into the `token` variable of `environments/Local.bru`. Requests are
  grouped by resource: `auth`, `usuarios`, `libros`, `externos`, `prestamos`, `historial`.

## External book APIs

- `GET /api/libros/externos/isbn/{isbn}` — Open Library lookup by ISBN (synchronous, `RestTemplate`)
- `GET /api/libros/externos/buscar?q=...` — Google Books search by title/author (asynchronous, `WebClient`)

Both require internet access and an authenticated token; upstream failures map to
`502` and timeouts to `504`.

> Desviación documentada: la búsqueda Google Books mantiene el cliente `WebClient`
> con pipeline `Mono` de la spec, pero el controlador es WebMVC (no puede devolver
> `Mono` sin stack reactivo), así que se hace `block()` en ese borde. Pasar a un
> controlador WebFlux sería el upgrade para async real.

## Tests

Requires the Docker stack running (`docker compose up -d`).

```powershell
.\mvnw.cmd test                              # full suite (MySQL + MongoDB via Docker)
.\mvnw.cmd test -Dtest=PrestamoRollbackTests # MySQL -> MongoDB rollback proof only
```

`PrestamoRollbackTests.siMongoFallaRollbackPrestamoYStock` stubs the MongoDB
`HistorialPrestamoRepository.save` to throw during loan creation and asserts that the
MySQL `Prestamo` insert and the `Libro` stock decrement are both rolled back — proving
the transactional audit flow (Mongo write last, MySQL transaction rolls back on failure).

To verify the rollback **live** against Docker:

```powershell
# 1. Stop MongoDB while the app is running
docker compose stop mongodb

# 2. Attempt to create a loan (returns HTTP 500)
#    Verify via GET /api/prestamos and GET /api/libros/{id} that neither the loan
#    nor the stock decrement persisted in MySQL.

# 3. Restore MongoDB
docker compose start mongodb
```

## Shutdown

```powershell
docker compose down      # stop containers, keep data volumes
docker compose down -v   # stop AND delete MySQL/Mongo volumes (full reset)
```
