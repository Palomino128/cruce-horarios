CREATE TABLE IF NOT EXISTS notificaciones (
    id BIGSERIAL PRIMARY KEY,
    destinatario_codigo VARCHAR(60) NOT NULL,
    destinatario_rol VARCHAR(30) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    titulo VARCHAR(160) NOT NULL,
    mensaje VARCHAR(600) NOT NULL,
    reprogramacion_id BIGINT,
    leida BOOLEAN NOT NULL DEFAULT FALSE,
    creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notificaciones_dest_codigo
    ON notificaciones (destinatario_codigo, leida, creada_en DESC);

CREATE INDEX IF NOT EXISTS idx_notificaciones_dest_rol
    ON notificaciones (destinatario_rol, leida, creada_en DESC);
