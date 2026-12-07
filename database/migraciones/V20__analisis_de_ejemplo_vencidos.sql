-- =====================================================================
-- PhishShield Bolivia - Migracion V20: los analisis de ejemplo quedan vencidos
-- =====================================================================
-- Que hace (N1, correcciones para la defensa, 2026-12-07):
--   Los 4 analisis de ejemplo de 02_seed.sql tienen puntajes escritos a mano.
--   Se les pone calculado_en y, si su fecha es de los ultimos 30 dias, se la
--   lleva a hace 31 dias. Asi la cache (que solo reutiliza calculos de menos
--   de 24 h) nunca los devuelve como resultado de un analisis nuevo.
--
--   Se reconocen porque son los unicos que usan los modelos de EJEMPLO
--   (phishshield-url y phishshield-texto, inactivos desde V10): el backend
--   solo guarda el id del modelo real phishshield-url-ia.
--
--   En la base real las 4 filas ya tienen mas de 30 dias: solo reciben
--   calculado_en (= su fecha_analisis). Las bases nuevas ya vienen asi desde
--   initdb/02_seed.sql.
--
-- Idempotente: solo toca filas con calculado_en NULL. No borra filas.
-- Respeta chk_analisis_calculado_en (calculado_en <= fecha_analisis): las dos
-- columnas reciben el mismo valor.
--
-- Como aplicarla (PowerShell, desde la raiz del repositorio):
--   Get-Content database\migraciones\V20__analisis_de_ejemplo_vencidos.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield -v ON_ERROR_STOP=1 --single-transaction
--
-- Archivo en ASCII a proposito: PowerShell 5.1 convierte los acentos en '?'.
-- =====================================================================

UPDATE analisis
SET fecha_analisis = LEAST(fecha_analisis, NOW() - INTERVAL '31 days'),
    calculado_en   = LEAST(fecha_analisis, NOW() - INTERVAL '31 days')
WHERE calculado_en IS NULL
  AND id_modelo IN (SELECT id_modelo FROM modelos_ia
                    WHERE nombre IN ('phishshield-url', 'phishshield-texto'));

-- Comprobacion: los analisis de ejemplo, todos con calculado_en y mas de 30 dias
SELECT a.dominio, a.fecha_analisis::date AS fecha, a.calculado_en::date AS calculado,
       (a.fecha_analisis < NOW() - INTERVAL '30 days') AS vencido
FROM analisis a
JOIN modelos_ia m ON m.id_modelo = a.id_modelo
WHERE m.nombre IN ('phishshield-url', 'phishshield-texto')
ORDER BY a.fecha_analisis;
