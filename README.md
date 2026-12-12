# SysBiblio — API de Gestión de Biblioteca Universitaria

API RESTful desarrollada con **Spring Boot 4.1.1** y **Java 21** con un modelo de persistencia híbrida: **MySQL 8** para las entidades `Usuario`, `Libro` y `Prestamo`, y **MongoDB 7** para el registro de auditoría (`Historial de Prestamo`) y los tokens JWT revocados. La autenticación se gestiona mediante **JWT sin estado (_stateless_)** con control de acceso basado en los roles `ADMIN` y `USUARIO`.

## Repositorio del proyecto

Código fuente del proyecto:

https://github.com/tony-97/Desarrollo-de-los-Componentes-del-Negocio-Final

## Requisitos previos

Antes de ejecutar el proyecto, asegúrate de contar con:

- **Java 21**
- **Docker** (Docker Desktop en Windows)
- **Git** (para clonar el repositorio)

No es necesario instalar Maven manualmente: el proyecto incluye el wrapper (`.\mvnw.cmd` en Windows).

## 1. Clonar el repositorio

```bash
git clone https://github.com/tony-97/Desarrollo-de-los-Componentes-del-Negocio-Final.git
cd Desarrollo-de-los-Componentes-del-Negocio-Final
```

## 2. Inicio rápido (perfil `local`)

```powershell
# 1. Levantar MySQL (:3306) y MongoDB (:27017)
docker compose up -d

# 2. Cargar el script semilla (crea el esquema y datos de prueba en la base de datos `sysbiblio`)
cmd /c "docker exec -i sysbiblio-mysql mysql -uroot -prootpassword < seed.sql"

# 3. Ejecutar la aplicación indicando explícitamente el perfil `local` (puerto 8080)
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
# (equivalente: definir $env:SPRING_PROFILES_ACTIVE="local" antes de ejecutar)
```

Sin un perfil explícito la aplicación **no arranca** a propósito: no hay `spring.profiles.default` ni secreto JWT por defecto en la configuración base (`app.jwt.secret=${JWT_SECRET}` sin valor predeterminado, enfoque _fail-fast_). El perfil `local` aporta un secreto **solo para desarrollo (DEV-ONLY)** y valores predeterminados de Docker local (incluida la contraseña de la base de datos local); cualquier despliegue real debe definir `JWT_SECRET` por variables de entorno y usar el perfil `cloud`.

### Notas sobre el script `seed.sql`

- `seed.sql` es **autocontenido**: crea la base de datos `sysbiblio` si no existe y las tablas `usuarios`, `libros` y `prestamos` exactamente como las genera Hibernate, para luego insertar los datos de prueba. El script **elimina y recrea** esas tres tablas, por lo que volver a ejecutarlo borrará los préstamos, libros y usuarios existentes en esa base de datos.
- Docker Compose **no** ejecuta `seed.sql` automáticamente (no está montado en `docker-entrypoint-initdb.d`), así que el paso manual con `docker exec` es obligatorio. Si decides montarlo como script de inicialización, recuerda que `initdb` solo corre la primera vez sobre un volumen vacío: tras modificar el script deberás ejecutar `docker compose down -v` (lo que elimina los volúmenes de MySQL y MongoDB) antes de `docker compose up -d`.
- El orden no afecta el funcionamiento: la aplicación utiliza `ddl-auto=update`, por lo que al iniciar contra una base de datos vacía crea las tablas, y al iniciar contra la base de datos ya poblada conserva los datos intactos.

## 3. Credenciales precargadas

| Correo               | Contraseña    | Rol       |
| -------------------- | ------------- | --------- |
| `admin@uni.edu`      | `Admin123*`   | `ADMIN`   |
| `ana.garcia@uni.edu` | `Usuario123*` | `USUARIO` |
| `luis.perez@uni.edu` | `Usuario123*` | `USUARIO` |

Los datos iniciales incluyen **5 libros** (con distinta `categoria` y `stock`) y **3 préstamos** (2 en estado `ACTIVO` con el stock ya descontado y 1 en estado `DEVUELTO`). Las contraseñas se almacenan como hashes BCrypt reales.

Para verificar el inicio de sesión en PowerShell:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/login `
  -ContentType "application/json" -Body '{"email":"admin@uni.edu","password":"Admin123*"}'
```

## 4. Perfiles y variables de entorno

De forma intencional **no existe un perfil por defecto**: al iniciar la aplicación debes seleccionar uno explícitamente —`local` (con el parámetro mostrado arriba o `SPRING_PROFILES_ACTIVE=local`) para desarrollo con Docker, o `cloud` para despliegue en la nube. El perfil `cloud` (`application-cloud.properties`) **no define valores predeterminados** para la base de datos ni para JWT: todos deben proporcionarse mediante variables de entorno (consulta `.env.example`). Asimismo, `application.properties` falla de inmediato si falta `JWT_SECRET`.

| Variable                                                   | Valor local por defecto                                                                                  | Cloud     | Uso                                                           |
| ---------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- | --------- | ------------------------------------------------------------- |
| `DB_URL`                                                   | `jdbc:mysql://localhost:3306/sysbiblio`                                                                  | Requerida | URL JDBC de MySQL (`spring.datasource.url`)                   |
| `DB_USERNAME`                                              | `sysbiblio`                                                                                              | Requerida | Usuario de MySQL                                              |
| `DB_PASSWORD`                                              | `sysbiblio`                                                                                              | Requerida | Contraseña de MySQL                                           |
| `MONGO_URI`                                                | `mongodb://localhost:27017/sysbiblio`                                                                    | Requerida | URI de conexión a MongoDB (`spring.mongodb.uri`)              |
| `JWT_SECRET`                                               | Secreto Base64 DEV-ONLY **solo en el archivo del perfil `local`** (**define uno propio fuera de local**) | Requerida | Clave HMAC para JWT en Base64 (≥256 bits decodificados)       |
| `JWT_EXPIRATION_MS`                                        | `3600000`                                                                                                | Opcional  | Tiempo de vida del token en milisegundos                      |
| `CORS_ALLOWED_ORIGINS`                                     | `http://localhost:3000,http://localhost:5173`                                                            | Opcional  | Orígenes permitidos para CORS                                 |
| `OPENLIBRARY_BASE_URL`                                     | `https://openlibrary.org`                                                                                | Opcional  | URL base para consultas externas por ISBN                     |
| `GOOGLEBOOKS_BASE_URL`                                     | `https://www.googleapis.com/books/v1`                                                                    | Opcional  | URL base para búsquedas externas de libros                    |
| `EXTERNAL_CONNECT_TIMEOUT_MS` / `EXTERNAL_READ_TIMEOUT_MS` | `5000` / `5000`                                                                                          | Opcional  | Tiempos máximos de conexión y lectura para APIs externas (ms) |

Variables de Docker Compose (valores por defecto en `.env.example`): `MYSQL_DATABASE=sysbiblio`, `MYSQL_USER=sysbiblio`, `MYSQL_PASSWORD=sysbiblio`, `MYSQL_ROOT_PASSWORD=rootpassword`, `MYSQL_PORT=3306`, `MONGO_DATABASE=sysbiblio`, `MONGO_PORT=27017`.

### Ejecutar con el perfil `cloud` (PowerShell)

```powershell
$env:DB_URL="jdbc:mysql://<cloud-host>:3306/<database>"
$env:DB_USERNAME="<cloud-db-user>"
$env:DB_PASSWORD="<cloud-db-password>"
$env:MONGO_URI="mongodb+srv://<user>:<password>@<cloud-cluster>/<database>"
$env:JWT_SECRET="<base64-secret>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=cloud"
```

## 5. Documentación de la API y colección de Bruno

- **Swagger UI:** http://localhost:8080/swagger-ui.html (especificación OpenAPI JSON en `/v3/api-docs`; autoriza las peticiones usando el token Bearer devuelto por el endpoint de login).
- **Bruno:** abre la carpeta `bruno/` como colección (**Open Collection**), selecciona el entorno **Local**, ejecuta `auth/02-login` con las credenciales de administrador y pega el `token` obtenido en la variable `token` del archivo `environments/Local.bru`. Las solicitudes están organizadas por recurso: `auth`, `usuarios`, `libros`, `externos`, `prestamos` e `historial`.

## 6. APIs externas de libros

- `GET /api/libros/externos/isbn/{isbn}` — Consulta en Open Library por ISBN (consumo síncrono con `RestTemplate`).
- `GET /api/libros/externos/buscar?q=...` — Búsqueda en Google Books por título o autor (consumo asíncrono con `WebClient`).

Ambos endpoints requieren conexión a internet y un token autenticado. Los errores del servicio externo se mapean a `502` y los tiempos de espera agotados (_timeouts_) a `504`.

> **Desviación documentada:** la búsqueda en Google Books mantiene el cliente `WebClient` con pipeline `Mono` de la especificación, pero el controlador es WebMVC (no puede devolver `Mono` sin un stack reactivo), por lo que se aplica `block()` en ese borde. Migrar a un controlador WebFlux sería el paso necesario para un flujo asíncrono de extremo a extremo.

## 7. Pruebas

Requiere tener los contenedores de Docker en ejecución (`docker compose up -d`).

```powershell
.\mvnw.cmd test                              # suite completa (MySQL + MongoDB vía Docker)
.\mvnw.cmd test -Dtest=PrestamoRollbackTests # solo la prueba de rollback MySQL -> MongoDB
```

La prueba `PrestamoRollbackTests.siMongoFallaRollbackPrestamoYStock` simula un fallo en `HistorialPrestamoRepository.save` de MongoDB durante el registro de un préstamo y verifica que tanto la inserción de `Prestamo` como el descuento de stock de `Libro` en MySQL se reviertan por completo, demostrando el flujo transaccional de auditoría (la escritura en MongoDB ocurre al final y la transacción de MySQL realiza _rollback_ si falla).

### Verificación manual del rollback contra Docker

```powershell
# 1. Detener MongoDB mientras la aplicación sigue en ejecución
docker compose stop mongodb

# 2. Intentar registrar un préstamo (devolverá HTTP 500).
#    Verificar mediante GET /api/prestamos y GET /api/libros/{id} que ni el préstamo
#    ni el descuento de stock se hayan guardado en MySQL.

# 3. Volver a iniciar MongoDB
docker compose start mongodb
```

## 8. Resumen de servicios

| Servicio                    | Host        | Puerto  |
| --------------------------- | ----------- | ------- |
| Spring Boot (SysBiblio API) | `localhost` | `8080`  |
| MySQL 8                     | `localhost` | `3306`  |
| MongoDB 7                   | `localhost` | `27017` |

## 9. Detener el entorno

```powershell
docker compose down      # detiene los contenedores y conserva los volúmenes de datos
docker compose down -v   # detiene los contenedores y elimina los volúmenes de MySQL/MongoDB (reinicio limpio)
```

**Curso:** Desarrollo de los Componentes del Negocio  
**Periodo académico:** 2026-III
