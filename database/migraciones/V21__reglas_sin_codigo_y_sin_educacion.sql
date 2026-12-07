-- =====================================================================
-- PhishShield Bolivia - Migracion V21: reglas sin codigo inactivas y sin
-- modulo educativo
-- =====================================================================
-- Que hace (D2, correcciones para la defensa, 2026-12-07):
--   1. Pone activa = FALSE en las 7 reglas de reglas_deteccion que no tienen
--      codigo en el backend: TXT_PIDE_CREDENCIAL, TXT_URGENCIA, TXT_PREMIO,
--      MAIL_SPF_FALLA, MAIL_DOMINIO_DISTINTO, IMG_LOGO_ALTERADO y
--      URL_DOMINIO_NUEVO. No se borran: los analisis de ejemplo las citan
--      en analisis_indicadores.
--   2. Elimina las tablas del modulo educativo (lecciones y
--      progreso_lecciones), que salio del alcance y ningun codigo usa. La
--      base real nunca las tuvo; las bases creadas con el 01_schema.sql
--      anterior (por ejemplo phishshield_qa) si, solo con los datos de
--      ejemplo de 02_seed.sql (5 lecciones y 3 filas de progreso).
--      Reemplaza a la rama feature/quitar-educacion, cuya migracion tenia
--      un numero ya ocupado.
--   Despues de V21, una instalacion nueva y la base real tienen las mismas
--   13 tablas.
--
-- ATENCION: el punto 2 BORRA DATOS (excepcion autorizada el 2026-12-07,
-- como V18). Respaldo previo con pg_dump en C:\respaldos-phishshield.
--
-- Idempotente: el UPDATE solo cambia las que siguen activas y los DROP
-- llevan IF EXISTS. Sin CASCADE: si algo nuevo dependiera de estas tablas,
-- el DROP falla y la transaccion se deshace entera. progreso_lecciones va
-- primero porque tiene la FK hacia lecciones.
--
-- Como aplicarla (PowerShell, desde la raiz del repositorio):
--   Get-Content database\migraciones\V21__reglas_sin_codigo_y_sin_educacion.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield -v ON_ERROR_STOP=1 --single-transaction
--
-- Archivo en ASCII a proposito: PowerShell 5.1 convierte los acentos en '?'.
-- =====================================================================

UPDATE reglas_deteccion
SET activa = FALSE
WHERE activa
  AND codigo IN ('TXT_PIDE_CREDENCIAL', 'TXT_URGENCIA', 'TXT_PREMIO',
                 'MAIL_SPF_FALLA', 'MAIL_DOMINIO_DISTINTO',
                 'IMG_LOGO_ALTERADO', 'URL_DOMINIO_NUEVO');

DROP TABLE IF EXISTS progreso_lecciones;
DROP TABLE IF EXISTS lecciones;

-- Comprobacion 1: las 7 reglas deben salir con activa = f
SELECT codigo, activa FROM reglas_deteccion
WHERE codigo IN ('TXT_PIDE_CREDENCIAL', 'TXT_URGENCIA', 'TXT_PREMIO',
                 'MAIL_SPF_FALLA', 'MAIL_DOMINIO_DISTINTO',
                 'IMG_LOGO_ALTERADO', 'URL_DOMINIO_NUEVO')
ORDER BY codigo;

-- Comprobacion 2: debe devolver 13
SELECT COUNT(*) AS tablas
FROM information_schema.tables
WHERE table_schema = 'public' AND table_type = 'BASE TABLE';
