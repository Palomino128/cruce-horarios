-- ============================================================================
-- V3__seguridad_usuarios.sql — Autenticación real con BCrypt por usuario
-- Agrega password_hash VARCHAR(255) en coordinadores, docentes y estudiantes.
-- ============================================================================

ALTER TABLE coordinadores ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);
ALTER TABLE docentes ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);
ALTER TABLE estudiantes ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);
