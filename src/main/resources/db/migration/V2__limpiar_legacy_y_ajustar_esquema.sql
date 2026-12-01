-- V2__limpiar_legacy_y_ajustar_esquema.sql
-- 1. Eliminar por completo la tabla legacy horarios
DROP TABLE IF EXISTS horarios CASCADE;

-- 2. Asegurar que docentes tenga tipo_contrato VARCHAR(30) NOT NULL DEFAULT 'TIEMPO_PARCIAL'
DO $$ 
BEGIN
    IF NOT EXISTS (
        SELECT 1 
        FROM information_schema.columns 
        WHERE table_name = 'docentes' 
        AND column_name = 'tipo_contrato'
    ) THEN
        ALTER TABLE docentes ADD COLUMN tipo_contrato VARCHAR(30) NOT NULL DEFAULT 'TIEMPO_PARCIAL';
    END IF;
END $$;
