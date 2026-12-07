-- =====================================================================
-- PhishShield TQA - semilla para instalaciones nuevas de phishshield_tqa
--
-- Catalogo de los 28 casos (qa_casos) y lote de robustez de 90 URL
-- etiquetadas (qa_lote_robustez): las 80 que estaban en la base real el
-- 2026-12-06 (despues de V12 a V17) y 10 casos dificiles agregados el
-- 2026-12-07 (al final del archivo). Generado desde los datos con una
-- consulta; los textos con tildes van como U&'...' para que el archivo sea
-- ASCII (PowerShell 5.1 rompe las tildes al pasarlas por la tuberia).
-- El historial de ejecuciones NO va aqui: es evidencia y solo existe en la
-- base phishshield_tqa ya creada.
--
-- Idempotente (ON CONFLICT DO NOTHING). Va despues de 01_esquema.sql:
--   docker cp qa-backend\database\initdb\02_semilla.sql phishshield-db:/tmp/
--   docker exec phishshield-db psql -U phishshield -d phishshield_tqa -v ON_ERROR_STOP=1 -f /tmp/02_semilla.sql
--
-- Si cambia el catalogo: cambiarlo aqui y en la base con el mismo metodo;
-- RegistroCasosQATest revisa que cada @CasoQA exista en este archivo.
-- =====================================================================

BEGIN;

INSERT INTO qa_casos (codigo, tipo, suite, herramienta, orden, nombre, objetivo, precondiciones, datos_prueba, resultado_esperado, activo) VALUES
    ('TC-E2E-001', 'funcional', 'e2e', 'ui', 1, U&'Flujo completo: login, an\00e1lisis, historial y alerta', U&'Recorrer como un usuario real el camino completo de una detecci\00f3n: login, an\00e1lisis, historial y alerta.', 'Backend en QA_BASE_URL, frontend en QA_FRONTEND_URL y servicio de IA levantados. Usuario administrador de prueba activo. Chromium instalado para Playwright.', U&'URL de phishing con una marca \00fanica por ejecuci\00f3n, por ejemplo http://bnb-verificacion-cuenta.xyz/login?qa=<id de ejecuci\00f3n>.', 'El veredicto en pantalla no es seguro; la URL aparece en el Historial; su alerta aparece en Alertas con estado pendiente.', true),
    ('TC-STR-001', 'no_funcional', 'estres', 'carga', 1, U&'Estr\00e9s por escalones', U&'Aumentar la carga por escalones y registrar en qu\00e9 punto se degrada el servicio.', U&'Backend levantado en QA_BASE_URL. Servicio de IA levantado. Ninguna otra ejecuci\00f3n en curso.', 'Escalones de usuarios concurrentes (por defecto 10, 20, 40 y 80) contra POST /api/analisis.', U&'Se registra el primer escal\00f3n donde p95 supera el umbral o los errores superan el 5 %. El caso pasa si, al terminar, una petici\00f3n normal vuelve a responder 200 por debajo del umbral.', true),
    ('TC-INT-001', 'funcional', 'integration', 'api', 1, U&'Integraci\00f3n del backend con el servicio de IA', U&'Verificar que el backend consulta al modelo de IA y usa su respuesta en el an\00e1lisis.', 'Backend levantado en QA_BASE_URL con IA_HABILITADA=true. Servicio de IA levantado en IA_URL.', 'GET {IA_URL}/salud y POST /api/analisis con una URL fuera de la lista blanca que el modelo marca como phishing.', U&'El servicio de IA responde 200 y el an\00e1lisis incluye el indicador IA_MODELO_URL. Si el servicio no responde, el caso falla como fallo de infraestructura.', true),
    ('TC-INT-002', 'funcional', 'integration', 'api', 2, U&'El an\00e1lisis queda guardado en PostgreSQL', U&'Verificar que un an\00e1lisis hecho con sesi\00f3n se guarda en la base y se puede leer despu\00e9s.', U&'Backend levantado en QA_BASE_URL y conectado a PostgreSQL. Sesi\00f3n iniciada con el administrador de prueba.', U&'POST /api/analisis con una URL \00fanica por ejecuci\00f3n y luego GET /api/admin/analisis/{id}.', U&'El detalle le\00eddo de la base tiene la misma URL, el mismo resultado y los mismos indicadores que la respuesta del an\00e1lisis.', true),
    ('TC-INT-003', 'funcional', 'integration', 'api', 3, U&'Un an\00e1lisis no seguro genera su alerta', U&'Verificar que el backend crea una alerta en la base cuando el an\00e1lisis no es seguro.', U&'Backend levantado en QA_BASE_URL. Sesi\00f3n iniciada con el administrador de prueba.', U&'POST /api/analisis con una URL de phishing \00fanica por ejecuci\00f3n y luego GET /api/admin/alertas.', U&'Existe una alerta pendiente cuyo idAnalisis es el del an\00e1lisis creado.', true),
    ('TC-PERF-001', 'no_funcional', 'performance', 'carga', 1, 'Carga con URL nuevas (motor completo)', U&'Medir el tiempo de respuesta del an\00e1lisis cuando cada petici\00f3n obliga a calcular todo (reglas e IA).', U&'Backend levantado en QA_BASE_URL. Servicio de IA levantado. Ninguna otra ejecuci\00f3n en curso.', 'N usuarios concurrentes (por defecto 20), cada uno con varias peticiones a POST /api/analisis con URL distintas.', 'p95 menor que el umbral (por defecto 2000 ms) y tasa de error menor al 1 %. Se registran p50, p95, p99 y throughput.', true),
    ('TC-PERF-002', 'no_funcional', 'performance', 'carga', 2, U&'Carga con URL repetidas (cach\00e9)', U&'Medir el tiempo de respuesta cuando las URL ya est\00e1n en la cach\00e9 de 24 h.', U&'Backend levantado en QA_BASE_URL. Ninguna otra ejecuci\00f3n en curso.', U&'N usuarios concurrentes (por defecto 20) repitiendo un grupo peque\00f1o de URL ya analizadas.', 'p95 menor que el umbral (por defecto 2000 ms) y tasa de error menor al 1 %. Se registran p50, p95, p99 y throughput.', true),
    ('TC-REG-001', 'funcional', 'regression', 'ui', 1, U&'URL vac\00eda muestra mensaje de validaci\00f3n', U&'Comprobar que la pantalla de an\00e1lisis no env\00eda una URL vac\00eda y avisa al usuario.', U&'Backend en QA_BASE_URL y frontend en QA_FRONTEND_URL levantados. Sesi\00f3n iniciada con el administrador de prueba. Chromium instalado para Playwright.', U&'En /admin/analizar, pulsar "Analizar" con el campo vac\00edo.', U&'Se muestra el mensaje "Escriba una URL para analizar." y no aparece ning\00fan resultado.', true),
    ('TC-REG-002', 'funcional', 'regression', 'ui', 2, U&'URL sin http:// muestra mensaje de validaci\00f3n', U&'Comprobar que la pantalla de an\00e1lisis rechaza una direcci\00f3n sin esquema.', U&'Backend en QA_BASE_URL y frontend en QA_FRONTEND_URL levantados. Sesi\00f3n iniciada con el administrador de prueba. Chromium instalado para Playwright.', 'En /admin/analizar, escribir bnb.com.bo y pulsar "Analizar".', U&'Se muestra el mensaje que pide empezar con http:// o https:// y no aparece ning\00fan resultado.', true),
    ('TC-REG-003', 'funcional', 'regression', 'api', 3, 'La API rechaza una URL malformada', U&'Comprobar que el backend valida la URL aunque la petici\00f3n no venga de la interfaz.', 'Backend levantado en QA_BASE_URL.', 'POST /api/analisis con la URL "esto no es una url".', U&'HTTP 400 con un mensaje de error de PhishShield y sin crear un an\00e1lisis.', true),
    ('TC-REG-004', 'funcional', 'regression', 'ui', 4, U&'Credenciales inv\00e1lidas muestran mensaje de error', U&'Comprobar que el login avisa cuando el correo o la contrase\00f1a no son correctos.', 'Backend en QA_BASE_URL y frontend en QA_FRONTEND_URL levantados. Chromium instalado para Playwright.', U&'En /login, correo qa.no.existe@phishshield.bo y una contrase\00f1a cualquiera.', U&'Se muestra un mensaje de error y la aplicaci\00f3n sigue en /login.', true),
    ('TC-REG-005', 'funcional', 'regression', 'api', 5, U&'Gesti\00f3n de empresas: crear, consultar, editar y desactivar', U&'Comprobar el ciclo de gesti\00f3n de una empresa. El sistema no permite borrar empresas: la desactivaci\00f3n cumple ese papel.', U&'Backend levantado en QA_BASE_URL. Sesi\00f3n iniciada con el administrador de prueba.', U&'Empresa "QA Empresa <id de ejecuci\00f3n>", sin NIT. Se edita la ciudad a "La Paz" y luego se desactiva.', 'POST 201 con la empresa activa; aparece en GET /api/empresas; PUT devuelve la ciudad nueva; PATCH /estado deja activa = false.', true),
    ('TC-REG-006', 'funcional', 'regression', 'api', 6, 'Filtro del historial por resultado', U&'Comprobar que el filtro por resultado del historial devuelve solo an\00e1lisis de ese resultado.', U&'Backend levantado en QA_BASE_URL. Sesi\00f3n iniciada con el administrador de prueba. Al menos un an\00e1lisis con resultado phishing en la base.', 'GET /api/admin/analisis?resultado=phishing', 'HTTP 200; todas las filas devueltas tienen resultado "phishing".', true),
    ('TC-REG-007', 'funcional', 'regression', 'ui', 7, 'Filtro del historial por texto en la interfaz', U&'Comprobar que la b\00fasqueda por texto del historial filtra la tabla.', U&'Backend en QA_BASE_URL y frontend en QA_FRONTEND_URL levantados. Sesi\00f3n iniciada con el administrador de prueba. Al menos un an\00e1lisis de un dominio con "bnb".', 'En /admin/historial, buscar el texto bnb.', 'Se muestra el filtro aplicado y todas las filas visibles contienen "bnb".', true),
    ('TC-REG-008', 'funcional', 'regression', 'api', 8, 'Las rutas administrativas sin token devuelven 401', U&'Comprobar que las rutas de administraci\00f3n no responden datos sin sesi\00f3n.', 'Backend levantado en QA_BASE_URL.', 'GET /api/empresas, GET /api/admin/panel y GET /api/admin/reportes sin el encabezado Authorization.', 'HTTP 401 en las tres rutas.', true),
    ('TC-REG-009', 'funcional', 'regression', 'api', 9, 'Generar el reporte de una empresa por API', U&'Comprobar que el administrador genera el reporte de una empresa para un per\00edodo, que los totales son coherentes y que el reporte se puede listar y descargar en PDF.', U&'Backend levantado en QA_BASE_URL. Sesi\00f3n iniciada con el administrador de prueba. Empresa de ejemplo Importadora Andina S.R.L. activa.', U&'POST /api/admin/reportes para Importadora Andina S.R.L. con el per\00edodo de los \00faltimos 365 d\00edas; se genera dos veces el mismo per\00edodo.', U&'HTTP 201 con los totales (an\00e1lisis, phishing y alertas) y phishing menor o igual a an\00e1lisis; la segunda vez devuelve el mismo id; el reporte aparece en GET /api/admin/reportes y GET /api/admin/reportes/{id}/pdf responde application/pdf.', true),
    ('TC-ROB-001', 'no_funcional', 'robustez_ia', 'modelo', 1, U&'Precisi\00f3n y recall del sistema completo sobre el lote boliviano', U&'Medir qu\00e9 tan bien detecta el sistema completo (reglas e IA) el phishing dirigido a Bolivia.', 'Backend levantado en QA_BASE_URL. Servicio de IA levantado. Lote activo y aprobado en qa_lote_robustez.', 'Cada URL del lote se analiza con POST /api/analisis. Una URL cuenta como detectada si el resultado es "sospechoso" o "phishing".', U&'Precisi\00f3n y recall mayores o iguales al umbral (por defecto 0,80). Se registran tambi\00e9n la exactitud y la matriz de confusi\00f3n.', true),
    ('TC-ROB-002', 'no_funcional', 'robustez_ia', 'modelo', 2, U&'Precisi\00f3n y recall del modelo de IA por s\00ed solo', 'Medir el aporte del modelo de IA sin las reglas, consultando directamente al servicio Python.', 'Servicio de IA levantado en IA_URL. Lote activo y aprobado en qa_lote_robustez.', U&'Cada URL del lote se env\00eda a POST {IA_URL}/predecir. Una URL cuenta como detectada si es_phishing es verdadero.', U&'Precisi\00f3n y recall mayores o iguales al umbral (por defecto 0,80). Se registran tambi\00e9n la exactitud y la matriz de confusi\00f3n.', true),
    ('TC-SAN-001', 'funcional', 'sanity', 'api', 1, 'URL oficial de banco boliviano se califica como segura', 'Verificar que el dominio oficial de un banco boliviano no se marca como peligroso.', 'Backend levantado en QA_BASE_URL. bnb.com.bo en la lista blanca.', 'POST /api/analisis con la URL https://www.bnb.com.bo/', 'HTTP 200 con resultado "seguro" y nivel de riesgo menor a 40.', true),
    ('TC-SAN-002', 'funcional', 'sanity', 'api', 2, U&'Dominio que imita al BNB con extensi\00f3n abusada se califica como phishing', U&'Verificar que un dominio que usa la marca BNB con palabras de cuenta y una extensi\00f3n asociada a abuso se detecta como phishing.', 'Backend levantado en QA_BASE_URL. Servicio de IA levantado.', 'POST /api/analisis con la URL http://bnb-verificacion-cuenta.xyz/login', U&'HTTP 200 con resultado "phishing" y nivel de riesgo de 70 o m\00e1s.', true),
    ('TC-SAN-003', 'funcional', 'sanity', 'api', 3, U&'Typosquatting de BancoSol con I may\00fascula se califica como phishing', U&'Verificar que una imitaci\00f3n de BancoSol que cambia la l min\00fascula por una I may\00fascula (se ven iguales en muchas fuentes) se detecta como phishing.', 'Backend levantado en QA_BASE_URL. Servicio de IA levantado.', U&'POST /api/analisis con la URL https://bancosoI.com.bo/login (el dominio leg\00edtimo es bancosol.com.bo).', U&'HTTP 200 con resultado "phishing" y nivel de riesgo de 70 o m\00e1s.', true),
    ('TC-SMK-001', 'funcional', 'smoke', 'api', 1, 'La API del backend responde', U&'Comprobar que el backend de PhishShield est\00e1 levantado y responde con su propio formato de error.', 'Backend levantado en QA_BASE_URL.', 'GET /api/auth/yo sin el encabezado Authorization.', 'HTTP 401 con un cuerpo JSON de PhishShield que trae los campos estado (401) y mensaje.', true),
    ('TC-SMK-002', 'funcional', 'smoke', 'api', 2, 'Login del administrador de prueba por API', U&'Verificar que el administrador de prueba puede iniciar sesi\00f3n y recibe sus tokens con rol de administrador.', 'Backend levantado en QA_BASE_URL. Usuario administrador de prueba activo, con sus credenciales en QA_TEST_USER y QA_TEST_PASSWORD.', U&'POST /api/auth/login con el correo de QA_TEST_USER y su contrase\00f1a (la contrase\00f1a nunca se registra en la evidencia).', 'HTTP 200 con tokenAcceso, tokenRefresco y usuario.rol = ADMIN.', true),
    ('TC-SMK-003', 'funcional', 'smoke', 'api', 3, U&'El listado de empresas est\00e1 disponible', 'Comprobar que un administrador puede consultar las empresas cliente.', U&'Backend levantado en QA_BASE_URL. Sesi\00f3n iniciada con el administrador de prueba.', 'GET /api/empresas con el token del administrador de prueba.', U&'HTTP 200 con una lista JSON (puede estar vac\00eda).', true),
    ('TC-SMK-004', 'funcional', 'smoke', 'api', 4, U&'Los datos del panel est\00e1n disponibles', 'Comprobar que el endpoint que alimenta el panel (dashboard) responde.', U&'Backend levantado en QA_BASE_URL. Sesi\00f3n iniciada con el administrador de prueba.', 'GET /api/admin/panel con el token del administrador de prueba.', 'HTTP 200 con el resumen del panel.', true),
    ('TC-SMK-005', 'funcional', 'smoke', 'ui', 5, 'El login en la interfaz llega al panel', 'Verificar que el administrador puede entrar por la pantalla de login y llega al panel.', 'Backend en QA_BASE_URL y frontend en QA_FRONTEND_URL levantados. Usuario administrador de prueba activo (QA_TEST_USER, QA_TEST_PASSWORD). Chromium instalado para Playwright.', U&'Correo y contrase\00f1a del administrador de prueba escritos en /login.', U&'La aplicaci\00f3n redirige a /admin/panel y muestra el t\00edtulo "Panel".', true),
    ('TC-SMK-006', 'funcional', 'smoke', 'ui', 6, U&'La pantalla de an\00e1lisis carga', U&'Comprobar que la pantalla para analizar URL abre con su campo y su bot\00f3n.', U&'Backend en QA_BASE_URL y frontend en QA_FRONTEND_URL levantados. Sesi\00f3n iniciada con el administrador de prueba. Chromium instalado para Playwright.', 'Navegar a /admin/analizar.', U&'Se ven el campo para pegar la URL y el bot\00f3n "Analizar", habilitados.', true),
    ('TC-SOAK-001', 'no_funcional', 'soak', 'carga', 1, 'Resistencia con carga constante', 'Mantener una carga constante durante un tiempo y comprobar que el servicio no se degrada.', U&'Backend levantado en QA_BASE_URL. Servicio de IA levantado. Ninguna otra ejecuci\00f3n en curso.', 'Usuarios concurrentes constantes (por defecto 5) durante X minutos (por defecto 2).', U&'Tasa de error menor al 1 % y el p95 del \00faltimo tramo no supera en m\00e1s de un 50 % al p95 del primer tramo.', true)
ON CONFLICT (codigo) DO NOTHING;

INSERT INTO qa_lote_robustez (url, etiqueta, categoria, origen, estado_revision, nota, activo) VALUES
    ('https://www.bnb.com.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada BNB', true),
    ('https://bnb.com.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.bnb.com.bo/PortalBNB/Principal/BancaPersonas', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real (redireccion de la portada)', true),
    ('https://www.bancounion.com.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada Banco Union', true),
    ('https://bancounion.com.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.bancounion.com.bo/BancaDigital/UninetPlus', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('https://www.bancounion.com.bo/AgenciasAtm/AgenciasAtms', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('https://www.bmsc.com.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada Mercantil Santa Cruz', true),
    ('https://bmsc.com.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.bmsc.com.bo/help/questions', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('https://www.bisa.com/home', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real (redireccion de la portada)', true),
    ('https://bisa.com', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.bisa.com/empresas/comercio-exterior', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('https://www.bg.com.bo/personas/', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real (redireccion de la portada)', true),
    ('https://bg.com.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.bg.com.bo/canales-digitales/cajeros-automaticos/', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('https://www.tigo.com.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada Tigo', true),
    ('https://tigo.com.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.impuestos.gob.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada SIN', true),
    ('https://impuestos.gob.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.impuestos.gob.bo/index.php/memoria-intitucional/', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('https://www.entel.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada Entel', true),
    ('https://entel.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.segip.gob.bo/', 'legitima', 'oficial', 'dataset', 'aprobada', 'portada Segip', true),
    ('https://segip.gob.bo', 'legitima', 'oficial', 'dataset', 'aprobada', 'sin www', true),
    ('https://www.segip.gob.bo/comunicados/', 'legitima', 'oficial', 'dataset', 'aprobada', 'ruta real enlazada en la portada', true),
    ('http://bnb-bo-seguro.com/login/verificar-cuenta', 'phishing', 'lista_negra', 'dataset', 'aprobada', 'dominio de la lista negra', true),
    ('https://bancounion-verificacion.net/', 'phishing', 'lista_negra', 'dataset', 'aprobada', 'dominio de la lista negra', true),
    ('https://impuestos-gob-bo.info/verificar-nit', 'phishing', 'lista_negra', 'dataset', 'aprobada', 'dominio de la lista negra', true),
    ('https://premios-tigo-bo.xyz/sorteo', 'phishing', 'variante', 'dataset', 'aprobada', 'dominio de la lista gris', true),
    ('http://bnb-banca-segura.com/ingresar', 'phishing', 'variante', 'dataset', 'aprobada', 'marca + palabra de seguridad', true),
    ('https://bancounion-bo-actualizacion.com/datos', 'phishing', 'variante', 'dataset', 'aprobada', 'marca + actualizacion', true),
    ('https://bmsc-verificar-cuenta.online/', 'phishing', 'variante', 'dataset', 'aprobada', 'marca + verificar + TLD abusado', true),
    ('https://tigo-money-bolivia.top/premio', 'phishing', 'variante', 'dataset', 'aprobada', 'marca + TLD abusado', true),
    ('https://segip-gob-bo.site/cedula', 'phishing', 'variante', 'dataset', 'aprobada', 'imita dominio gubernamental', true),
    ('http://bnbb.com.bo/login', 'phishing', 'typosquatting', 'dataset', 'aprobada', 'letra duplicada', true),
    ('https://bancounlon.com.bo/', 'phishing', 'typosquatting', 'dataset', 'aprobada', 'i cambiada por l', true),
    ('https://www.bmcs.com.bo/', 'phishing', 'typosquatting', 'dataset', 'aprobada', 'letras invertidas', true),
    ('https://blsa.com/banca', 'phishing', 'typosquatting', 'dataset', 'aprobada', 'i cambiada por l', true),
    ('https://entel-bo.com/recarga', 'phishing', 'typosquatting', 'dataset', 'aprobada', 'guion en lugar de punto', true),
    ('http://bnb.com.bo.verificar.cuenta.segura-login.xyz/', 'phishing', 'subdominio_enganoso', 'dataset', 'aprobada', 'oficial como subdominio', true),
    ('https://bancounion.com.bo.validacion-clientes.com/', 'phishing', 'subdominio_enganoso', 'dataset', 'aprobada', 'oficial como subdominio', true),
    ('https://impuestos.gob.bo.pagos-nit.net/', 'phishing', 'subdominio_enganoso', 'dataset', 'aprobada', 'oficial como subdominio', true),
    ('https://www.tigo.com.bo.billetera-movil.club/', 'phishing', 'subdominio_enganoso', 'dataset', 'aprobada', 'oficial como subdominio', true),
    ('https://www.umsa.bo/', 'legitima', 'universidad', 'dataset', 'aprobada', 'UMSA (verificado 200 el 2026-10-12)', true),
    ('https://www.umsa.bo/login', 'legitima', 'universidad', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.umss.edu.bo/', 'legitima', 'universidad', 'dataset', 'aprobada', 'UMSS (verificado 200)', true),
    ('https://www.umss.edu.bo/login', 'legitima', 'universidad', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.uagrm.edu.bo/', 'legitima', 'universidad', 'dataset', 'aprobada', 'UAGRM (verificado 200)', true),
    ('https://www.uagrm.edu.bo/login', 'legitima', 'universidad', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.ucb.edu.bo/', 'legitima', 'universidad', 'dataset', 'aprobada', 'Universidad Catolica Boliviana (verificado 200)', true),
    ('https://www.ucb.edu.bo/login', 'legitima', 'universidad', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.upb.edu/', 'legitima', 'universidad', 'dataset', 'aprobada', 'Universidad Privada Boliviana (verificado 200)', true),
    ('https://www.upb.edu/login', 'legitima', 'universidad', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://eldeber.com.bo/', 'legitima', 'medio', 'dataset', 'aprobada', 'El Deber (verificado 200)', true),
    ('https://eldeber.com.bo/login', 'legitima', 'medio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.lostiempos.com/', 'legitima', 'medio', 'dataset', 'aprobada', 'Los Tiempos (verificado 200)', true),
    ('https://www.lostiempos.com/login', 'legitima', 'medio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.opinion.com.bo/', 'legitima', 'medio', 'dataset', 'aprobada', 'Opinion (verificado 200)', true),
    ('https://www.opinion.com.bo/login', 'legitima', 'medio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://correodelsur.com/', 'legitima', 'medio', 'dataset', 'aprobada', 'Correo del Sur (verificado 200)', true),
    ('https://correodelsur.com/login', 'legitima', 'medio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.minedu.gob.bo/', 'legitima', 'gobierno', 'dataset', 'aprobada', 'Ministerio de Educacion (verificado 200)', true),
    ('https://www.minedu.gob.bo/login', 'legitima', 'gobierno', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.economiayfinanzas.gob.bo/', 'legitima', 'gobierno', 'dataset', 'aprobada', 'Ministerio de Economia (verificado 200)', true),
    ('https://www.economiayfinanzas.gob.bo/login', 'legitima', 'gobierno', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.minsalud.gob.bo/', 'legitima', 'gobierno', 'dataset', 'aprobada', 'Ministerio de Salud (verificado 200)', true),
    ('https://www.minsalud.gob.bo/login', 'legitima', 'gobierno', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.bcb.gob.bo/', 'legitima', 'gobierno', 'dataset', 'aprobada', 'Banco Central de Bolivia (verificado 200)', true),
    ('https://www.bcb.gob.bo/login', 'legitima', 'gobierno', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.asfi.gob.bo/', 'legitima', 'gobierno', 'dataset', 'aprobada', 'ASFI (verificado 200)', true),
    ('https://www.asfi.gob.bo/login', 'legitima', 'gobierno', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.boa.bo/', 'legitima', 'comercio', 'dataset', 'aprobada', 'Boliviana de Aviacion (verificado 200)', true),
    ('https://www.boa.bo/login', 'legitima', 'comercio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.fidalga.com/', 'legitima', 'comercio', 'dataset', 'aprobada', 'Supermercados Fidalga (verificado 200)', true),
    ('https://www.fidalga.com/login', 'legitima', 'comercio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.ypfb.gob.bo/', 'legitima', 'comercio', 'dataset', 'aprobada', 'YPFB empresa estatal (verificado 200)', true),
    ('https://www.ypfb.gob.bo/login', 'legitima', 'comercio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true),
    ('https://www.dismac.com.bo/', 'legitima', 'comercio', 'dataset', 'aprobada', 'Dismac comercio privado (verificado 200 el 2026-10-12; reemplaza a ende.bo)', true),
    ('https://www.dismac.com.bo/login', 'legitima', 'comercio', 'dataset', 'aprobada', 'con ruta sensible (caso extremo)', true)
ON CONFLICT (url) DO NOTHING;

-- 10 casos dificiles agregados el 2026-12-07 (Etapa 2 de PhishShield: reglas de V19).
-- Mismo SQL que se aplico a phishshield_tqa. bit.ly va como legitima: un acortador no
-- es phishing por si solo (se espera "seguro" con el aviso URL_ACORTADOR).
INSERT INTO qa_lote_robustez (url, etiqueta, categoria, origen, estado_revision, nota, activo) VALUES
    ('https://bancounion.netlify.app/login', 'phishing', 'hosting_gratuito', 'manual', 'aprobada', 'hosting gratuito con la marca en el host (2026-12-07)', true),
    ('https://tigo-money-premio.blogspot.com', 'phishing', 'hosting_gratuito', 'manual', 'aprobada', 'hosting gratuito con la marca en el host (2026-12-07)', true),
    ('https://sites.google.com/view/bnb-bancaonline', 'phishing', 'hosting_gratuito', 'manual', 'aprobada', 'hosting gratuito con la marca en la ruta (2026-12-07)', true),
    ('https://bnb.com.bo@evil-site.com/login', 'phishing', 'userinfo', 'manual', 'aprobada', 'arroba antes del host: abre evil-site.com (2026-12-07)', true),
    ('https://bit.ly/3abcd', 'legitima', 'acortador', 'manual', 'aprobada', 'acortador: no es phishing por si solo; se espera seguro con el aviso URL_ACORTADOR (2026-12-07)', true),
    ('http://3232235777/login', 'phishing', 'ip_ofuscada', 'manual', 'aprobada', 'IP en decimal = 192.168.1.1 (2026-12-07)', true),
    (U&'https://bn\042C.com.bo/login', 'phishing', 'homoglifo', 'manual', 'aprobada', 'b cirilica (U+042C) en lugar de b latina (2026-12-07)', true),
    ('https://xn--bn-2rb.com.bo', 'phishing', 'homoglifo', 'manual', 'aprobada', 'punycode de un simbolo que imita una letra (2026-12-07)', true),
    ('bnb.com.bo/login', 'legitima', 'sin_esquema', 'manual', 'aprobada', 'sin esquema: el backend antepone https:// (2026-12-07)', true),
    ('bnb-bo-seguro.com', 'phishing', 'sin_esquema', 'manual', 'aprobada', 'sin esquema, dominio de la lista negra (2026-12-07)', true)
ON CONFLICT (url) DO NOTHING;

COMMIT;
