-- ============================================================================
-- V1__schema.sql — Fuente única de verdad del esquema en Neon PostgreSQL
-- Compatible con todas las entidades JPA (spring.jpa.hibernate.ddl-auto=validate)
-- ============================================================================

CREATE TABLE IF NOT EXISTS coordinadores (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(30) NOT NULL UNIQUE,
    nombre_completo VARCHAR(180) NOT NULL UNIQUE,
    correo VARCHAR(150) NOT NULL UNIQUE,
    carrera VARCHAR(150) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS docentes (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    nombres VARCHAR(150),
    apellidos VARCHAR(150),
    nombre_completo VARCHAR(220) UNIQUE,

    tipo_contrato VARCHAR(30) NOT NULL DEFAULT 'TIEMPO_PARCIAL'
);

CREATE TABLE IF NOT EXISTS estudiantes (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    nombres VARCHAR(150),
    apellidos VARCHAR(150),
    nombre_completo VARCHAR(220) NOT NULL UNIQUE,
    carrera VARCHAR(150)
);

CREATE TABLE IF NOT EXISTS horarios (
    id BIGSERIAL PRIMARY KEY,
    docente_codigo VARCHAR(50) NOT NULL,
    cod_curso VARCHAR(40),
    curso VARCHAR(150) NOT NULL,
    seccion VARCHAR(30),
    horas_prog INTEGER,
    dia VARCHAR(20) NOT NULL,
    hora_inicio VARCHAR(20) NOT NULL,
    hora_fin VARCHAR(20) NOT NULL,
    aula VARCHAR(50),
    modalidad VARCHAR(40),
    tipo_clase VARCHAR(80),
    tipo_salon VARCHAR(20),
    inscritos INTEGER,
    aforo INTEGER,
    carrera VARCHAR(150),
    coordinador_codigo VARCHAR(30),
    coordinador_nombre VARCHAR(180)
);

CREATE TABLE IF NOT EXISTS horarios_presenciales (
    id BIGSERIAL PRIMARY KEY,
    coordinador_codigo VARCHAR(30),
    coordinador_curso VARCHAR(150),
    cod_docente VARCHAR(30),
    nom_docente VARCHAR(150),
    cod_curso VARCHAR(30) NOT NULL,
    curso VARCHAR(200) NOT NULL,
    catalogo VARCHAR(50),
    ciclo VARCHAR(20),
    seccion VARCHAR(30),
    carrera VARCHAR(150),
    modalidad VARCHAR(40),
    tipo_clase VARCHAR(80),
    tipo_salon VARCHAR(20),
    aforo INTEGER,
    inscritos INTEGER,
    grado VARCHAR(30),
    dia_clase VARCHAR(30),
    hora_inicio TIME,
    hora_fin TIME,
    horas_prog NUMERIC(6, 2),
    clase VARCHAR(50),
    es_aula_virtual BOOLEAN DEFAULT FALSE,
    tiempo_traslado_min INTEGER DEFAULT 15
);

CREATE TABLE IF NOT EXISTS matriculas (
    id BIGSERIAL PRIMARY KEY,
    estudiante_codigo VARCHAR(50) NOT NULL,
    estudiante_nombre_completo VARCHAR(220),
    cod_curso VARCHAR(150) NOT NULL,
    curso VARCHAR(200) NOT NULL,
    seccion VARCHAR(30),
    carrera VARCHAR(150),
    CONSTRAINT uk_matricula_est_codcurso UNIQUE (estudiante_codigo, cod_curso)
);

CREATE TABLE IF NOT EXISTS reprogramaciones (
    id BIGSERIAL PRIMARY KEY,
    codigo_solicitud VARCHAR(40),
    horario_origen_id BIGINT,
    docente_codigo VARCHAR(50) NOT NULL,
    cod_curso VARCHAR(40),
    curso VARCHAR(150) NOT NULL,
    seccion VARCHAR(30),
    fecha_original VARCHAR(20),
    fecha VARCHAR(20) NOT NULL,
    hora_inicio VARCHAR(20) NOT NULL,
    hora_fin VARCHAR(20) NOT NULL,
    aula VARCHAR(50),
    es_aula_virtual BOOLEAN DEFAULT FALSE,
    modalidad VARCHAR(40),
    tipo_clase VARCHAR(80),
    tipo_salon VARCHAR(20),
    cantidad_alumnos INTEGER,
    aforo_salon INTEGER,
    estado VARCHAR(30) DEFAULT 'SOLICITADO',
    motivo VARCHAR(250),
    observacion_coordinador VARCHAR(250),
    porcentaje_asistencia DOUBLE PRECISION,
    semana_academica INTEGER
);

-- Convergencia idempotente para bases Neon preexistentes (SERIAL -> BIGINT y columnas nuevas)
ALTER TABLE coordinadores ALTER COLUMN id TYPE BIGINT;
ALTER TABLE docentes ALTER COLUMN id TYPE BIGINT;
ALTER TABLE estudiantes ALTER COLUMN id TYPE BIGINT;
ALTER TABLE horarios ALTER COLUMN id TYPE BIGINT;
ALTER TABLE horarios_presenciales ALTER COLUMN id TYPE BIGINT;
ALTER TABLE matriculas ALTER COLUMN id TYPE BIGINT;
ALTER TABLE reprogramaciones ALTER COLUMN id TYPE BIGINT;

ALTER TABLE docentes ADD COLUMN IF NOT EXISTS nombre_completo VARCHAR(220);
ALTER TABLE docentes ADD COLUMN IF NOT EXISTS tipo_contrato VARCHAR(30) DEFAULT 'TIEMPO_PARCIAL';

ALTER TABLE estudiantes ADD COLUMN IF NOT EXISTS nombre_completo VARCHAR(220);
ALTER TABLE estudiantes ADD COLUMN IF NOT EXISTS carrera VARCHAR(150);

ALTER TABLE horarios ADD COLUMN IF NOT EXISTS cod_curso VARCHAR(40);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS seccion VARCHAR(30);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS horas_prog INTEGER;
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS modalidad VARCHAR(40);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS tipo_clase VARCHAR(80);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS tipo_salon VARCHAR(20);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS inscritos INTEGER;
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS aforo INTEGER;
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS carrera VARCHAR(150);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS coordinador_codigo VARCHAR(30);
ALTER TABLE horarios ADD COLUMN IF NOT EXISTS coordinador_nombre VARCHAR(180);

ALTER TABLE horarios_presenciales ADD COLUMN IF NOT EXISTS coordinador_codigo VARCHAR(30);
ALTER TABLE horarios_presenciales ADD COLUMN IF NOT EXISTS tipo_salon VARCHAR(20);
ALTER TABLE horarios_presenciales ADD COLUMN IF NOT EXISTS es_aula_virtual BOOLEAN DEFAULT FALSE;
ALTER TABLE horarios_presenciales ADD COLUMN IF NOT EXISTS tiempo_traslado_min INTEGER DEFAULT 15;

ALTER TABLE matriculas ADD COLUMN IF NOT EXISTS estudiante_nombre_completo VARCHAR(220);
ALTER TABLE matriculas ADD COLUMN IF NOT EXISTS cod_curso VARCHAR(150);
ALTER TABLE matriculas ADD COLUMN IF NOT EXISTS seccion VARCHAR(30);
ALTER TABLE matriculas ADD COLUMN IF NOT EXISTS carrera VARCHAR(150);

ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS codigo_solicitud VARCHAR(40);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS horario_origen_id BIGINT;
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS cod_curso VARCHAR(40);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS seccion VARCHAR(30);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS fecha_original VARCHAR(20);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS es_aula_virtual BOOLEAN DEFAULT FALSE;
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS modalidad VARCHAR(40);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS tipo_clase VARCHAR(80);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS tipo_salon VARCHAR(20);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS cantidad_alumnos INTEGER;
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS aforo_salon INTEGER;
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS motivo VARCHAR(250);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS observacion_coordinador VARCHAR(250);
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS porcentaje_asistencia DOUBLE PRECISION;
ALTER TABLE reprogramaciones ADD COLUMN IF NOT EXISTS semana_academica INTEGER;

-- Índices de consulta frecuente
CREATE INDEX IF NOT EXISTS idx_hp_clase_dia ON horarios_presenciales (clase, dia_clase);
CREATE INDEX IF NOT EXISTS idx_hp_carrera ON horarios_presenciales (carrera);
CREATE INDEX IF NOT EXISTS idx_hp_cod_docente ON horarios_presenciales (cod_docente);
CREATE INDEX IF NOT EXISTS idx_mat_codcurso_seccion ON matriculas (cod_curso, seccion);
CREATE INDEX IF NOT EXISTS idx_mat_est_codigo ON matriculas (estudiante_codigo);
CREATE INDEX IF NOT EXISTS idx_reprog_docente ON reprogramaciones (docente_codigo);
