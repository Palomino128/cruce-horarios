# Sistema Web de Verificación de Cruce de Horarios Académicos — UTP (Sede Arequipa)

![Java](https://img.shields.io/badge/Java-21-007396?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Angular](https://img.shields.io/badge/Angular-22%20Standalone-C8102E?style=flat-square&logo=angular&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/Neon%20PostgreSQL-18-336791?style=flat-square&logo=postgresql&logoColor=white)
![Flyway](https://img.shields.io/badge/Flyway-V1--V4-CC0200?style=flat-square)
![Security](https://img.shields.io/badge/Security-JWT%20HS256%20%2B%20BCrypt-111827?style=flat-square)
![Tests](https://img.shields.io/badge/Tests-25%2F25%20PASS-059669?style=flat-square)

Plataforma web **Full-Stack (Versión 6.0)** para la **consulta, auditoría preventiva de cruces y reprogramación reactiva de horarios académicos** de la **Universidad Tecnológica del Perú (UTP — Campus Arequipa)**.

El sistema reemplaza las validaciones manuales en hojas de cálculo por un motor automatizado que verifica simultáneamente disponibilidad de **docentes, estudiantes matriculados y salones**, exige un **buffer obligatorio de 15 minutos** de traslado entre las tres sedes físicas de Arequipa, controla **topes de carga horaria semanal por contrato**, detecta **feriados oficiales del Perú y Arequipa**, y gestiona un flujo 100 % reactivo de aprobación y notificaciones en tiempo real.

---

## Escala Real de Datos en Producción (Neon PostgreSQL 18)

Poblado mediante el pipeline ETL en Python (`02_subir_neon.py`) a partir de la programación académica real:

| Entidad / Recurso | Volumen Real Cargado | Detalle Técnico |
|---|---:|---|
| **Coordinadores** | `31` | Cuentas por carrera con acceso `COORDINADOR` (BCrypt) |
| **Docentes** | `807` | Regímenes `TIEMPO_PARCIAL` (`<= 28 h`) y `TIEMPO_COMPLETO` (`33–38 h`) |
| **Estudiantes** | `35,997` | Matriculados entre 1 y 5 cursos (máximo institucional validado: 10 cursos) |
| **Aulas / Salones** | `440` | 3 sedes físicas de Arequipa + aulas virtuales `AV*` (excluyendo `A0000`) |
| **Horarios Presenciales** | `10,227` | Programación regular deduplicada por curso, sección, día y franja |
| **Matrículas** | `163,195` | Generadas y verificadas sin cruces horarios |

---

## 1. Stack Tecnológico

| Capa | Tecnologías y Estándares |
|---|---|
| **Backend** | Java 21, Spring Boot 4.1.1, Spring Security (`STATELESS`), JJWT `0.12.6` (HS256), `BCryptPasswordEncoder`, Spring Data JPA (`ddl-auto=validate`, `open-in-view=false`), Jakarta Bean Validation (`@Valid`), OpenAPI 3 / Swagger UI (`springdoc-openapi`) |
| **Base de Datos y Migraciones** | **Neon PostgreSQL 18** (JDBC + HikariCP pool máx. 10) gobernado por **Flyway** (`V1__schema.sql`, `V2__limpiar_legacy_y_ajustar_esquema.sql`, `V3__seguridad_usuarios.sql`, `V4__notificaciones.sql`) |
| **Frontend** | **Angular 22** (Arquitectura 100 % Standalone, TypeScript estricto, RxJS, `authGuard` / `roleGuard`, `authInterceptor` funcional JWT, exportación PDF, diseño responsivo `@media` y sistema de diseño claro institucional UTP `_utp-theme.scss` en `#C8102E`, `#FFFFFF` y `#111827`) |
| **Pipeline ETL** | Python (`02_subir_neon.py` y `migracion_horarios/01_preparar_excel.py`) para normalización de aulas, cálculo de carga docente y siembra masiva en Neon |
| **Calidad y QA** | **JUnit 5 + Mockito** (`25` pruebas unitarias en `7` clases — `100 % PASS`), **JaCoCo `0.8.12`** (`60.1 %` cobertura en `service`) y script automatizado de capturas responsivas (`scripts/capturar_responsivo.py`) |

---

## 2. Arquitectura, Proceso BPMN y Diseño UML (v6.0)

### Arquitectura en Capas y Despliegue
![Arquitectura en Capas v6.0](docs/figuras_v6/fig5_arquitectura_v6.png)

### Flujo de Negocio BPMN 2.0 (v6.0)
![Flujo BPMN 2.0 v6.0](docs/figuras_v6/fig1_bpmn_v6.png)

### Diagrama de Clases UML (v6.0)
![Diagrama UML v6.0](docs/figuras_v6/fig4_uml_clases_v6.png)

---

## 3. Reglas de Negocio y Servicios Cohesivos

Se eliminó definitivamente la entidad legacy `Horario` consolidando el dominio sobre `HorarioPresencial` + `HorarioDTO`, y se refactorizó la lógica en **4 servicios cohesivos** orquestados por `CruceHorarioService`, acompañados por `NotificacionService` y `GlobalExceptionHandler`:

1. **`SedeAulaResolver`:**
   - Resuelve automáticamente las 3 sedes de Arequipa: **Sede Tacna y Arica**, **Sede Parra 1** y **Sede Parra 2** (incluyendo aulas de sótano como `JS101`/`JS201`).
   - Clasifica estrictamente las aulas virtuales por prefijo **`AV*`** y descarta el marcador remoto `A0000` de los listados físicos.
2. **`CargaDocenteService`:**
   - Calcula horas regulares deduplicadas por `curso|seccion|dia|horaInicio|horaFin` y horas de recuperación independientes (las recuperaciones no penalizan el tope contractual semanal).
   - Valida topes contractuales: **`<= 28 h/sem`** para `TIEMPO_PARCIAL` y **`33–38 h/sem`** para `TIEMPO_COMPLETO`.
3. **`ValidadorCruceService`:**
   - Audita cruces tridimensionales (docente, aula física y estudiantes matriculados) sin `findAll()` en memoria.
   - Impone la franja lectiva (**07:00–22:30** Lun–Sáb; **07:00–14:00** Dom) en bloques múltiplos de **45 minutos**.
   - Exige un **buffer obligatorio de 15 minutos** de traslado entre sedes físicas distintas de Arequipa.
4. **`DisponibilidadService`:**
   - Opera dentro del calendario académico de **18 semanas** (inicio Semana 1: `10/08/2026`; Semana 17: `02/12/2026`; cierre Semana 18: `13/12/2026`) proyectando opciones futuras desde la fecha actual en adelante.
   - Unifica la estimación de asistencia estudiantil por **`codCurso + seccion`**, destacando recomendaciones con asistencia **`>= 50 %`** sin ocultar opciones alternativas.
5. **`NotificacionService` (Flyway `V4`) y Flujo Reactivo:**
   - Al registrar una solicitud (`SOLICITADO`), notifica al coordinador de la carrera.
   - Al confirmar (`CONFIRMADO`), notifica al docente y a todos los estudiantes matriculados en el curso/sección.
   - Al rechazar (`RECHAZADO`), exige un **motivo obligatorio** y lo comunica inmediatamente al docente.
6. **`GlobalExceptionHandler` (`@RestControllerAdvice`):**
   - Estandariza todos los errores (`400`, `401`, `403`, `404`, `409`, `500`) bajo el contrato JSON `ApiErrorDTO`.

---

## 4. Interfaz Web Institucional UTP y Diseño Responsivo

El frontend en Angular 22 implementa el tema claro oficial de la UTP (**rojo `#C8102E`, blanco `#FFFFFF` / `#F8FAFC` y negro `#111827`**), agrupación de sesiones por curso y sección, filtros de salones (`Todos`, `Presencial`, `Virtual` y sedes), alertas de **feriados del Perú y Arequipa**, navegación semanal en tabla, **Panel Lateral Deslizable (Drawer)** al hacer clic en *Horas de Recuperación* y campana de notificaciones reactivas.

### Vistas de Escritorio (`1366×768` px)
| Consulta de Horarios, KPIs y Salones | Reprogramación, Semanas 1–18 y Drawer |
| :---: | :---: |
| ![Escritorio Consulta](docs/figuras_v6/ui_desktop_consulta.png) | ![Escritorio Reprogramación](docs/figuras_v6/ui_desktop_reprogramacion.png) |

### Evidencia de Diseño Responsivo — Tablet (`768×1024`) y Móvil (`390×844`)
| Tablet iPad (`768×1024` px) | Móvil Smartphone (`390×844` px) |
| :---: | :---: |
| ![Tablet Consulta](docs/figuras_v6/ui_tablet_consulta.png) | ![Móvil Consulta](docs/figuras_v6/ui_mobile_consulta.png) |

---

## 5. Catálogo Principal de Endpoints REST y RBAC

| Método y Endpoint | Roles Permitidos (`@PreAuthorize`) | Descripción |
|---|---|---|
| `POST /api/auth/login` | Público | Autentica con BCrypt y emite token JWT HS256 |
| `GET /api/auth/me` | Autenticado | Retorna el perfil vigente desde el token Bearer |
| `GET /api/horarios-presenciales` | `COORDINADOR`, `DOCENTE`, `ESTUDIANTE` | Consulta horarios regulares filtrables por actor, curso o sede |
| `GET /api/horarios/carga-docente/{cod}` | `COORDINADOR`, `DOCENTE` | Calcula carga regular, horas de recuperación y margen contractual |
| `GET /api/horarios/reprogramaciones` | `COORDINADOR`, `DOCENTE`, `ESTUDIANTE` | Lista solicitudes y su estado (`SOLICITADO`, `CONFIRMADO`, `RECHAZADO`) |
| `GET /api/horarios/reprogramaciones/opciones` | `COORDINADOR`, `DOCENTE` | Sugiere franjas futuras (semanas 1–18) y aulas libres |
| `GET /api/horarios/reprogramaciones/asistencia-estimada` | `COORDINADOR`, `DOCENTE` | Estima % de asistencia estudiantil por `codCurso + seccion` |
| `POST /api/horarios/reprogramaciones` | `COORDINADOR`, `DOCENTE` | Valida cruces/buffer 15 min y registra solicitud (`SOLICITADO`) |
| `PATCH /api/horarios/reprogramaciones/{id}/confirmar` | `COORDINADOR` | Aprueba solicitud (`CONFIRMADO`) y notifica a docente y alumnos |
| `PATCH /api/horarios/reprogramaciones/{id}/rechazar` | `COORDINADOR` | Rechaza solicitud (`RECHAZADO`) exigiendo motivo obligatorio |
| `GET /api/notificaciones` / `PATCH .../leer` | `COORDINADOR`, `DOCENTE`, `ESTUDIANTE` | Gestión de notificaciones reactivas de la campana |
| `CRUD /api/coordinadores`, `/docentes`, `/estudiantes` | `COORDINADOR` (escritura) | Administración de usuarios, contraseñas BCrypt y matrículas |
| `GET /api/salones` | `COORDINADOR`, `DOCENTE`, `ESTUDIANTE` | Catálogo de las 440 aulas físicas y virtuales (`AV*`) sin `A0000` |

---

## 6. Estructura del Repositorio

```text
Cruce_de_Horario/
├── .env.example                                     # Plantilla de variables de entorno (sin secretos)
├── 02_subir_neon.py                                 # Pipeline ETL Python hacia Neon PostgreSQL 18
├── pom.xml                                          # Maven (Java 21, Spring Boot 4.1.1, JJWT, Flyway, JaCoCo)
├── Anexo_2_Codigo_Fuente_Cruce_Horarios.pdf         # Anexo 2 compilado (180 págs., 91 archivos fuente)
├── Presentacion_Proyecto_Cruce_Horarios_v6.0_Animada.pptx # Presentación ejecutiva animada (5 min)
├── docs/
│   └── figuras_v6/                                  # Diagramas UML/BPMN/Arquitectura + capturas Desktop/Tablet/Mobile
├── scripts/
│   └── capturar_responsivo.py                       # Script automatizado de capturas responsivas (CDP Headless)
├── src/
│   ├── main/
│   │   ├── java/utp/edu/pe/cruce_horarios/
│   │   │   ├── config/                              # DataSeeder (idempotente + BCrypt), OpenApiConfig
│   │   │   ├── controller/                          # 10 controladores REST (incl. Auth, Horario, Notificacion, SpaForward)
│   │   │   ├── exception/                           # GlobalExceptionHandler + 3 excepciones de dominio
│   │   │   ├── model/                               # dto/ (11), entity/ (8), enums/ (4)
│   │   │   ├── repository/                          # 7 repositorios JPA con consultas optimizadas
│   │   │   ├── security/                            # SecurityConfig, JwtService, JwtAuthenticationFilter
│   │   │   └── service/                             # CruceHorarioService + 4 servicios cohesivos + NotificacionService
│   │   └── resources/
│   │       ├── application.properties               # Neon JDBC, HikariCP, Flyway y configuración JWT
│   │       └── db/migration/                        # V1__schema.sql ... V4__notificaciones.sql
│   └── test/java/utp/edu/pe/cruce_horarios/         # 7 clases JUnit 5/Mockito (25 pruebas unitarias)
└── frontend-horarios/
    ├── proxy.conf.json                              # Proxy /api -> http://localhost:8082
    └── src/
        ├── styles/_utp-theme.scss                   # Sistema de diseño claro institucional UTP + @media
        └── app/
            ├── components/                          # 8 componentes standalone (acceso-registro, navbar, consulta-horario, ...)
            ├── guards/auth.guard.ts                 # authGuard y roleGuard
            ├── interceptors/auth.interceptor.ts     # Inyección Bearer JWT + manejo global 401/403
            ├── services/                            # 8 servicios (auth, horario, horario-presencial, notificacion, pdf-export, ...)
            └── utils/                               # sedes-utp.util.ts y feriados-peru.util.ts
```

---

## 7. Instalación y Ejecución Local

### Requisitos previos
- **Java 21** (JDK 21)
- **Node.js 20+** y **npm**
- **Python 3.11+** (solo para ETL opcional o capturas responsivas)
- Acceso a una instancia **Neon PostgreSQL 18**

### Paso 1: Configurar `.env`
Copia `.env.example` como `.env` en la raíz del proyecto (ignorado por Git):

```properties
NEON_DB_URL=jdbc:postgresql://<host-pooler>.neon.tech/neondb?sslmode=require&prepareThreshold=0
NEON_DB_USER=neondb_owner
NEON_DB_PASSWORD=<tu-password-neon>
DEFAULT_USER_PASSWORD=<password-inicial-usuarios>
APP_JWT_SECRET=<clave-secreta-minimo-32-caracteres>
```

### Paso 2: Ejecutar pruebas unitarias y levantar el Backend (puerto `8082`)
```powershell
# Ejecutar las 25 pruebas unitarias y generar reporte JaCoCo (target/site/jacoco/index.html)
.\mvnw.cmd test

# Levantar Spring Boot (aplica Flyway V1-V4 y sirve API + SPA compilada en http://localhost:8082)
.\mvnw.cmd spring-boot:run
```
- **Swagger UI (OpenAPI 3 + Bearer JWT):** `http://localhost:8082/swagger-ui.html`

### Paso 3: Levantar el Frontend en modo desarrollo (puerto `4200`)
```powershell
cd frontend-horarios
npm install
npm start
```
- **Aplicación Angular:** `http://localhost:4200` (con proxy automático `/api -> http://localhost:8082`).

### Cuentas de prueba institucionales
| Rol | Código de ejemplo | Contraseña |
|---|---|---|
| **Coordinador Académico** | `COORD-01` | Configurada en `DEFAULT_USER_PASSWORD` (hash BCrypt en Neon) |
| **Docente** | `DOC-101` / `DOC-102` | Configurada en `DEFAULT_USER_PASSWORD` |
| **Estudiante** | `U23231304` | Configurada en `DEFAULT_USER_PASSWORD` |

---

## 8. Calidad QA — 25 Pruebas Unitarias y Cobertura JaCoCo

![Evidencia Maven 25 Tests y JaCoCo](docs/figuras_v6/fig6_evidencia_tests_jacoco_v6.png)

- **Suite Unitaria (`.\mvnw.cmd test`):** `25` pruebas (`PU-01` a `PU-25`) en `7` clases (`CruceHorarioServiceTest`: 14, `CruceHorariosApplicationTests`: 3, `CargaDocenteServiceTest`: 2, `DisponibilidadServiceTest`: 2, `SedeAulaResolverTest`: 2, `ValidadorCruceServiceTest`: 1, `GlobalExceptionHandlerTest`: 1) → **`Tests run: 25, Failures: 0, Errors: 0`**.
- **Cobertura JaCoCo `0.8.12`:** `60.1 %` instrucciones en `service`, `60.3 %` en `exception`, `61.6 %` en `model.enums`, `52.5 %` ramas en `security`.
- **Pruebas E2E (`PI-01` a `PI-06`):** verificadas contra Neon PostgreSQL 18 + JWT con `COORD-01`, `DOC-101` y `U23231304`.

---

## 9. Equipo y Créditos Académicos

- **Institución:** Universidad Tecnológica del Perú (UTP) — Campus Arequipa
- **Facultad / Carrera:** Facultad de Ingeniería — Ingeniería de Sistemas e Informática
- **Curso:** Desarrollo Web Integrado (Ciclo 08 — 2026)
- **Docente:** MBA Mg. Ing. Carlos Atencio Torres
- **Integrantes:**
  - **Alarcon Cardenas, Sayely Rosalyn** (`U23231304`)
  - **Muriel Cruzado, Mariella Nancy** (`U23261984`)
  - **Palomino Berrocal, Cesar Edu** (`U23235344`)
