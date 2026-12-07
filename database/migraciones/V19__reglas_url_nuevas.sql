-- =====================================================================
-- PhishShield Bolivia - Migracion V19: cuatro reglas de URL nuevas
-- =====================================================================
-- Que hace:
--   Registra en reglas_deteccion las reglas que agrego el backend en la
--   Etapa 2 de las correcciones para la defensa (2026-12-07):
--     URL_HOSTING_MARCA  50  hosting gratuito (netlify.app, blogspot.com,
--                            sites.google.com...) con la marca o el dominio
--                            de una entidad del catalogo en el host o la ruta
--     URL_USERINFO       45  arroba antes del host (bnb.com.bo@evil.com)
--     URL_HOMOGLIFO      40  dominio con letras de otro alfabeto (Ь cirilica)
--     URL_ACORTADOR      15  acortador (bit.ly, tinyurl.com...): destino oculto
--   Sin estas filas, cada regla aporta 0 puntos y VerificacionReglasAlArrancar
--   deja un WARN al arrancar.
--
-- Cuando aplicarla:
--   En bases creadas antes de este cambio. Las bases nuevas ya las reciben
--   desde initdb/02_seed.sql. Idempotente (ON CONFLICT DO NOTHING); no borra
--   ni cambia filas existentes.
--
-- Como aplicarla (PowerShell, desde la raiz del repositorio):
--   Get-Content database\migraciones\V19__reglas_url_nuevas.sql | docker exec -i phishshield-db psql -U phishshield -d phishshield -v ON_ERROR_STOP=1 --single-transaction
--
-- Archivo en ASCII a proposito: PowerShell 5.1 convierte los acentos en '?'.
-- =====================================================================

INSERT INTO reglas_deteccion (codigo, descripcion, categoria, peso) VALUES
    ('URL_HOSTING_MARCA', 'Hosting gratuito con la marca o el dominio de una entidad conocida', 'url', 50.00),
    ('URL_USERINFO',      'Arroba antes del dominio: el navegador abre otro sitio',              'url', 45.00),
    ('URL_HOMOGLIFO',     'El dominio usa letras de otro alfabeto que imitan a las latinas',      'url', 40.00),
    ('URL_ACORTADOR',     'Enlace acortado: no se puede ver el destino',                          'url', 15.00)
ON CONFLICT (codigo) DO NOTHING;

-- Comprobacion: deben salir las 4 filas, activas
SELECT codigo, categoria, peso, activa
FROM reglas_deteccion
WHERE codigo IN ('URL_HOSTING_MARCA', 'URL_USERINFO', 'URL_HOMOGLIFO', 'URL_ACORTADOR')
ORDER BY codigo;
