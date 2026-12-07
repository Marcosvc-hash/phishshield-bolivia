-- =====================================================================
-- PhishShield Bolivia - Migracion V22: bloqueo temporal de cuentas
-- =====================================================================
-- Que hace (S3, correcciones para la defensa, 2026-12-07):
--   Agrega a usuarios la columna bloqueado_hasta (TIMESTAMPTZ, admite NULL).
--   El backend la llena cuando hay 5 contrasenas incorrectas seguidas: la
--   cuenta queda bloqueada 15 minutos y el login responde 423. NULL = sin
--   bloqueo. Las filas existentes quedan en NULL; no borra datos.
--
--   **El backend la necesita**: con ddl-auto: validate no arranca sin ella.
--   En bases nuevas ya viene en initdb/01_schema.sql.
--
-- Idempotente: ADD COLUMN IF NOT EXISTS.
--
-- Como aplicarla (PowerShell, desde la raiz del repositorio):
--   Get-Content database\migraciones\V22__bloqueo_temporal_usuarios.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield -v ON_ERROR_STOP=1 --single-transaction
--
-- Archivo en ASCII a proposito: PowerShell 5.1 convierte los acentos en '?'.
-- =====================================================================

ALTER TABLE usuarios ADD COLUMN IF NOT EXISTS bloqueado_hasta TIMESTAMPTZ;

COMMENT ON COLUMN usuarios.bloqueado_hasta IS
    'Bloqueo temporal por intentos fallidos (5 seguidos = 15 min). NULL si no esta bloqueado (V22).';

-- Comprobacion: debe salir una fila (bloqueado_hasta, timestamp with time zone, YES)
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name = 'usuarios' AND column_name = 'bloqueado_hasta';
