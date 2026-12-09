# =====================================================================
# Levanta qa-backend (PhishShield TQA) en el puerto 8090.
#
# Uso (desde cualquier carpeta):
#   powershell -ExecutionPolicy Bypass -File C:\proyectos\phishshield-bolivia\qa-backend\herramientas\levantar-qa-backend.ps1
#
# Antes: PhishShield levantado contra phishshield_qa
#   (backend\herramientas\levantar-backend-qa.ps1 y el frontend en 4200).
#
# Que hace:
#   1. Lee qa-backend\.env si existe (lineas NOMBRE=valor; # es comentario).
#   2. QA_DB_PASSWORD: si no esta definida, la toma del contenedor phishshield-db.
#   3. QA_JWT_SECRET: si no esta definida, genera una al azar (las sesiones
#      abiertas se pierden al reiniciar qa-backend).
#   4. Muestra a que PhishShield van a apuntar las pruebas y la lista permitida.
#   5. Arranca con .\mvnw.cmd spring-boot:run (Ctrl+C para parar).
#
# -SinCorreo vacia las variables MAIL_* solo para esta sesion: los reportes
# se generan igual pero no se envian (util para pruebas y demostraciones).
#
# Nunca muestra el valor de un secreto: solo dice si esta definido.
# Este archivo va en ASCII a proposito (PowerShell 5.1 rompe las tildes).
# =====================================================================

param([switch]$SinCorreo)

$ErrorActionPreference = 'Stop'
$qaBackend = Split-Path -Parent $PSScriptRoot
Set-Location $qaBackend

# 1. Variables de qa-backend\.env
$archivoEnv = Join-Path $qaBackend '.env'
if (Test-Path $archivoEnv) {
    foreach ($linea in Get-Content $archivoEnv) {
        if ($linea -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$') {
            $valor = $Matches[2]
            if ($valor -match '^"(.*)"$' -or $valor -match "^'(.*)'$") { $valor = $Matches[1] }
            Set-Item -Path "env:$($Matches[1])" -Value $valor
        }
    }
    Write-Host 'Variables leidas de qa-backend\.env'
} else {
    Write-Host 'No existe qa-backend\.env (copie .env.example y ejecute herramientas\crear-admin-tqa.ps1)'
}

if ($SinCorreo) {
    foreach ($nombre in 'MAIL_HOST', 'MAIL_PORT', 'MAIL_USERNAME', 'MAIL_PASSWORD', 'MAIL_FROM') {
        Remove-Item -Path "env:$nombre" -ErrorAction SilentlyContinue
    }
    Write-Host 'Correo desactivado para esta sesion (-SinCorreo)'
}

# 2. Contrasena de la base, sin imprimirla
if (-not $env:QA_DB_PASSWORD) {
    $env:QA_DB_PASSWORD = (docker exec phishshield-db printenv POSTGRES_PASSWORD)
    if (-not $env:QA_DB_PASSWORD) { throw 'No se pudo leer POSTGRES_PASSWORD del contenedor phishshield-db. Esta levantado? (docker ps)' }
}

# 3. Secreto del JWT al azar si no se definio
if (-not $env:QA_JWT_SECRET) {
    $bytes = New-Object byte[] 48
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $env:QA_JWT_SECRET = [Convert]::ToBase64String($bytes)
}

# 4. Resumen: las URL no son secretas y se muestran; los secretos no
function ValorO($nombre, $porDefecto) {
    $v = [Environment]::GetEnvironmentVariable($nombre)
    if ($v) { return $v } else { return "$porDefecto (por defecto)" }
}
Write-Host ''
Write-Host ('Base de datos      : {0}' -f (ValorO 'QA_DB_URL' 'jdbc:postgresql://localhost:5432/phishshield_tqa'))
Write-Host ('PhishShield API    : {0}' -f (ValorO 'QA_BASE_URL' 'http://localhost:8080'))
Write-Host ('PhishShield web    : {0}' -f (ValorO 'QA_FRONTEND_URL' 'http://localhost:4200'))
Write-Host ('URLs permitidas    : {0}' -f (ValorO 'QA_URLS_PERMITIDAS' '(vacia: ninguna ejecucion corre)'))
Write-Host ('Asistente de IA    : {0}' -f (ValorO 'QA_IA_PROVEEDOR' 'claude'))
foreach ($nombre in 'QA_DB_PASSWORD', 'QA_JWT_SECRET', 'QA_ADMIN_USUARIO', 'QA_ADMIN_HASH', 'QA_TEST_USER', 'QA_TEST_PASSWORD', 'MAIL_HOST', 'MAIL_PORT', 'MAIL_USERNAME', 'MAIL_PASSWORD', 'ANTHROPIC_API_KEY', 'QA_IA_CLAVE') {
    $definida = if ([Environment]::GetEnvironmentVariable($nombre)) { 'definida' } else { 'NO definida' }
    Write-Host ('{0,-19}: {1}' -f $nombre, $definida)
}
Write-Host ''
Write-Host 'Recuerde: PhishShield debe estar levantado contra phishshield_qa (las pruebas crean datos).'
Write-Host ''

# 5. Arrancar
& .\mvnw.cmd spring-boot:run
