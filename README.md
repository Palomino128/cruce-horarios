# Sistema de Gestión y Validación de Cruces de Horarios Académicos — UTP (Sede Arequipa)

Aplicación web full-stack para la **consulta, auditoría y reprogramación de horarios académicos** de la Universidad Tecnológica del Perú (UTP — Sede Arequipa), con detección automática de cruces de docentes, aulas y estudiantes, control de traslado inter-sede, validación de carga horaria por contrato y seguridad institucional basada en **JWT + BCrypt + RBAC**.

---

## 1. Stack Tecnológico

| Capa | Tecnologías |
|---|---|
| **Backend** | Java 21, Spring Boot 4.1.1, Spring Security, JJWT 0.12.6 (HMAC-SHA256), BCrypt (`BCryptPasswordEncoder`), Spring Data JPA (`ddl-auto=validate`), Flyway (`V1__schema.sql`, `V2__limpiar_legacy_y_ajustar_esquema.sql`, `V3__seguridad_usuarios.sql`), Jakarta Validation (`@Valid`), OpenAPI / Swagger UI (`springdoc-openapi`) |
| **Base de Datos** | **Neon PostgreSQL 18** conectado exclusivamente vía JDBC + HikariCP (sin H2 ni tablas legacy) |
| **Frontend** | Angular 22 (Standalone Components, TypeScript, RxJS, Interceptor JWT funcional, Guards por rol, proxy de desarrollo `/api -> localhost:8082`, estética institucional UTP `#B5121B` / `#1E293B`) |
| **Pipeline ETL** | Python (`02_subir_neon.py` y `migracion_horarios/01_preparar_excel.py`) para limpieza de códigos de salón, cálculo deduplicado de carga docente, generación de matrículas sin cruces y exportación de CSV semilla |
| **Pruebas** | JUnit 5 + Mockito (25 pruebas unitarias puras sin contexto de BD) + JaCoCo |

---

## 2. Arquitectura y Reglas de Negocio

El núcleo de negocio del backend aplica el **Principio de Responsabilidad Única (SRP)** dividiendo la lógica en cuatro servicios cohesivos orquestados por la fachada ligera `CruceHorarioService`:

- **`SedeAulaResolver`:** normaliza códigos de salón (`CLASE`), aplica la regla estricta de aulas virtuales (`AV*` → `esAulaVirtual = true`, sin marcar `A0000` ni `TV`), valida el formato de pabellones/sótanos UTP y resuelve la sede en Arequipa (`Tacna y Arica`, `Parra 1`, `Parra 2`, `Virtual`).
- **`CargaDocenteService`:** calcula la carga regular desde `HorarioPresencialRepository` deduplicando sesiones por `curso|seccion|dia|horaInicio|horaFin`, suma reprogramaciones activas (no rechazadas) y valida los topes contractuales:
  - **`TIEMPO_COMPLETO`:** rango obligatorio de **33 a 38 horas** semanales.
  - **`TIEMPO_PARCIAL`:** máximo **28 horas** semanales.
- **`ValidadorCruceService`:** detecta solapamientos horarios de docente, estudiantes matriculados y aulas físicas usando consultas filtradas en BD (sin `findAll()` en memoria ni consultas N+1). Incluye:
  - Franja universitaria permitida: **07:00 – 22:30** (lunes a sábado) y **07:00 – 14:00** (domingos), en bloques múltiplos de **45 minutos**.
  - **Buffer obligatorio de 15 minutos** de traslado inter-sede cuando un docente cambia entre `Tacna y Arica` (pabellones `A–B`), `Parra 1` (`C–G`) y `Parra 2` (`H–I`).
  - Validación de aforo (`inscritos <= aforo`) y compatibilidad de tipo de salón (`TEORIA` / `PRACTICA`).
- **`DisponibilidadService`:** calcula la semana académica (**1 a 18**), filtra aulas libres por modalidad/tipo (`Teoría`, `Práctica`, `Virtual`) y aforo requerido, y estima el porcentaje de asistencia estudiantil sin cruces.
- **`GlobalExceptionHandler` (`@RestControllerAdvice`):** estandariza todas las respuestas de error (`400`, `401`, `403`, `404`, `409`, `500`) en formato JSON uniforme:
  ```json
  {
    "timestamp": "2026-12-01T23:11:39.483Z",
    "status": 401,
    "error": "Unauthorized",
    "message": "Credenciales institucionales incorrectas.",
    "path": "/api/auth/login"
  }
  ```

Todos los controladores exponen exclusivamente **DTOs** (`HorarioDTO`, `HorarioPresencialDTO`, `ReprogramacionRequestDTO`, `ReprogramacionResponseDTO`, `DocenteDTO`, `EstudianteDTO`, `CoordinadorDTO`, `MatriculaDTO`) con validación `@Valid` en los cuerpos de entrada.

---

## 3. Estructura del Repositorio

```text
Cruce_de_Horario/
├── .env.example                          # Plantilla de variables de entorno (sin credenciales)
├── 02_subir_neon.py                      # Pipeline ETL unificado (limpieza, carga docente, CSVs y Neon)
├── pom.xml                               # Configuración Maven (Java 21, Spring Boot 4.1.1, JJWT, Flyway, JaCoCo)
├── migracion_horarios/
│   └── 01_preparar_excel.py              # Script de preparación previa de Excel fuente (*.xlsx ignorados por Git)
├── src/
│   ├── main/
│   │   ├── java/utp/edu/pe/cruce_horarios/
│   │   │   ├── config/                   # DataSeeder (idempotente + BCrypt), OpenApiConfig
│   │   │   ├── controller/               # Auth, Horario, HorarioPresencial, Docente, Estudiante, Coordinador, Matricula, Salon
│   │   │   ├── exception/                # GlobalExceptionHandler, ConflictoHorarioException, RecursoNoEncontradoException, ReglaNegocioException
│   │   │   ├── model/                    # dto/, entity/, enums/
│   │   │   ├── repository/               # Repositorios Spring Data JPA con consultas filtradas
│   │   │   ├── security/                 # SecurityConfig (CORS global + @EnableMethodSecurity), JwtService, JwtAuthenticationFilter
│   │   │   └── service/                  # SedeAulaResolver, CargaDocenteService, ValidadorCruceService, DisponibilidadService, CruceHorarioService
│   │   └── resources/
│   │       ├── application.properties    # Configuración Neon JDBC, HikariCP, Flyway y JWT
│   │       ├── data/                     # CSVs semilla limpios (coordinadores, docentes, estudiantes_presenciales, horarios_presenciales, matriculas_presenciales)
│   │       └── db/migration/             # V1__schema.sql, V2__limpiar_legacy_y_ajustar_esquema.sql, V3__seguridad_usuarios.sql
│   └── test/
│       └── java/utp/edu/pe/cruce_horarios/ # 7 suites Mockito (25 pruebas unitarias puras)
└── frontend-horarios/
    ├── proxy.conf.json                   # Proxy local /api -> http://localhost:8082
    └── src/
        ├── environments/                 # environment.ts (apiBase: '/api')
        ├── styles/                       # _utp-theme.scss (paleta institucional UTP)
        └── app/
            ├── components/               # acceso-registro, consulta-horario, registro-reprogramacion, confirmacion, base-presencial, gestion-usuarios, navbar, portales
            ├── guards/                   # auth.guard.ts (authGuard y roleGuard)
            ├── interceptors/             # auth.interceptor.ts (Bearer JWT + manejo 401/403)
            ├── models/                   # Interfaces TypeScript
            └── services/                 # auth.service.ts, horario.service.ts, horario-presencial.service.ts, docente, estudiante, coordinador, pdf-export
```

---

## 4. Guía de Instalación y Ejecución Local

### Requisitos previos
- **Java 21** (JDK 21)
- **Node.js 20+** y **npm**
- Acceso a **Neon PostgreSQL** con salida TLS en el puerto TCP `5432`

### Paso 1: Configurar variables de entorno (`.env`)
Copia `.env.example` como `.env` en la raíz del proyecto y completa tus credenciales reales (`.env` está ignorado por Git):

```properties
# --- Backend Spring Boot (JDBC contra host -pooler de Neon) ---
NEON_DB_URL=jdbc:postgresql://<host-pooler>.neon.tech/neondb?sslmode=require&prepareThreshold=0
NEON_DB_USER=neondb_owner
NEON_DB_PASSWORD=<tu-password-neon>

# --- Seguridad Spring Security + JWT + BCrypt ---
DEFAULT_USER_PASSWORD=<password-inicial-para-DataSeeder>
APP_JWT_SECRET=<clave-aleatoria-minimo-32-caracteres>
```

> Al arrancar por primera vez contra Neon, **Flyway** aplica `V1`, `V2` y `V3`, **Hibernate** valida el esquema (`ddl-auto=validate`) y **`DataSeeder`** inicializa de forma idempotente los registros base y el `password_hash` (BCrypt) únicamente donde sea `NULL`.

### Paso 2: Ejecutar el Backend y Pruebas Unitarias
Desde la raíz del repositorio:

```powershell
# Ejecutar las 25 pruebas unitarias puras (Mockito + JaCoCo, sin requerir BD)
.\mvnw.cmd test

# Iniciar el servidor Spring Boot en http://localhost:8082
.\mvnw.cmd spring-boot:run
```

- **API Base:** `http://localhost:8082/api`
- **Documentación OpenAPI / Swagger UI:** `http://localhost:8082/swagger-ui.html`
- **Healthcheck:** `http://localhost:8082/actuator/health`

### Paso 3: Ejecutar el Frontend Angular
En otra terminal:

```powershell
cd frontend-horarios
npm install
npm start
```

- **Interfaz Web UTP:** `http://localhost:4200` (el proxy `proxy.conf.json` redirige `/api/**` hacia `http://localhost:8082`).
- **Compilación de producción:** `npm run build` dentro de `frontend-horarios/`.

---

## 5. Seguridad, JWT y Roles (`RBAC`)

1. **Autenticación (`POST /api/auth/login`):** recibe `{ "codigo": "...", "password": "..." }`, valida el hash BCrypt almacenado en PostgreSQL (`coordinadores`, `docentes` o `estudiantes`) y emite un **JWT HS256** firmado con el `subject` (código institucional) y el rol canónico (`COORDINADOR`, `DOCENTE` o `ESTUDIANTE`).
2. **Autorización en Backend (`@PreAuthorize` + `SecurityConfig`):**
   - `POST /api/horarios/reprogramaciones`, `PUT /api/horarios/reprogramaciones/{id}/confirmar`, `PUT /api/horarios/reprogramaciones/{id}/rechazar`, `DELETE /api/horarios/reprogramaciones/{id}` → requieren cabecera `Authorization: Bearer <token>` con rol **`DOCENTE`** o **`COORDINADOR`**.
   - `POST /api/docentes`, `POST /api/estudiantes`, `POST /api/horarios/matriculas`, `POST /api/horarios` → exclusivos de **`COORDINADOR`**.
   - Resto de endpoints `/api/**` → requieren sesión JWT válida (los estudiantes tienen acceso de consulta y reciben `403 Forbidden` en operaciones de escritura).
3. **Integración en Frontend:** `AuthService` gestiona la sesión JWT, `authInterceptor` adjunta el token automáticamente y maneja respuestas `401`/`403`, y `authGuard`/`roleGuard` protegen las rutas y botones de acción según el rol autenticado.

### Códigos de ejemplo para pruebas locales
Usando la contraseña definida en tu variable local `DEFAULT_USER_PASSWORD`:

| Rol | Código de ejemplo | Perfil |
|---|---|---|
| **Coordinador Académico** | `COORD-01` | Gestión total, confirmación/rechazo/eliminación y auditoría |
| **Docente** | `DOC-101` | Consulta de carga, verificación de cruces y gestión de reprogramaciones |
| **Estudiante** | `U23231304` | Consulta de horarios matriculados y recuperaciones (solo lectura) |
