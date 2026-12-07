-- =====================================================================
-- PhishShield Bolivia - Migracion V18: quitar las tablas del Centro de Pruebas
--
-- Que hace:
--   Elimina las 6 tablas qa_* que creo V12 (y ajustaron V13, V15, V16 y V17):
--   qa_metricas, qa_pasos, qa_resultados, qa_ejecuciones, qa_casos y
--   qa_lote_robustez. Nada mas: no toca otras tablas ni la funcion
--   fn_set_actualizado_en(), que siguen usando empresas, usuarios, etc.
--
-- Por que:
--   El Centro de Pruebas se separo de PhishShield: ahora es PhishShield TQA
--   (qa-backend/ y qa-frontend/), con su propia base phishshield_tqa. Ya no
--   hay codigo en el backend que lea o escriba estas tablas.
--
-- ANTES DE APLICARLA (esta migracion BORRA DATOS: es la excepcion a la regla
-- "las migraciones nunca borran datos", autorizada aparte):
--   1. Confirmar que phishshield_tqa tiene los datos (qa-backend/database/README.md:
--      63 ejecuciones, 218 resultados, 804 pasos, 292 metricas, 28 casos, 80 URL).
--   2. Respaldo previo de la base donde se aplique (pg_dump -Fc) en
--      C:\respaldos-phishshield, como con V9, V11, V12, V13, V16 y V17.
--   3. Aplicarla primero en phishshield_qa y despues en phishshield.
--
-- Idempotente: DROP TABLE IF EXISTS. Correrla dos veces no falla. Se borran
-- en orden de dependencias (hijas antes que padres), sin CASCADE, para que
-- falle si algo inesperado depende de estas tablas en lugar de arrastrarlo.
--
-- Como aplicarla (PowerShell, desde la raiz del repo; archivo en ASCII):
--   Get-Content database\migraciones\V18__quitar_modulo_qa.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield_qa -v ON_ERROR_STOP=1 --single-transaction
--   Get-Content database\migraciones\V18__quitar_modulo_qa.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield -v ON_ERROR_STOP=1 --single-transaction
-- =====================================================================

DROP TABLE IF EXISTS qa_metricas;
DROP TABLE IF EXISTS qa_pasos;
DROP TABLE IF EXISTS qa_resultados;
DROP TABLE IF EXISTS qa_ejecuciones;
DROP TABLE IF EXISTS qa_casos;
DROP TABLE IF EXISTS qa_lote_robustez;

-- Verificacion: debe devolver 0
SELECT COUNT(*) AS tablas_qa_restantes
FROM information_schema.tables
WHERE table_schema = 'public' AND table_name LIKE 'qa\_%';
