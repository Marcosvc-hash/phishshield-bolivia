# =====================================================================
# Crea el administrador de prueba DE PHISHSHIELD en la base phishshield_qa
# (NUNCA en la base real) y guarda sus datos en qa-backend\.env.
# Es la cuenta con la que el TQA entra a PhishShield; no es el login del TQA
# (ese lo crea crear-admin-tqa.ps1).
#
# Uso (desde cualquier carpeta):
#   powershell -ExecutionPolicy Bypass -File C:\proyectos\phishshield-bolivia\qa-backend\herramientas\crear-usuario-qa.ps1
#
# Que hace:
#   1. Genera una contrasena aleatoria de 24 caracteres (no se muestra).
#   2. Calcula su hash BCrypt con herramientas\GenerarHashBcrypt.java.
#   3. Inserta qa.admin@phishshield.bo (rol admin, activo) en phishshield_qa.
#      Si ya existe, le pone la contrasena nueva.
#   4. Escribe QA_BASE_URL, QA_FRONTEND_URL, QA_URLS_PERMITIDAS, QA_TEST_USER,
#      QA_TEST_PASSWORD y QA_AMBIENTE en qa-backend\.env (ignorado por git),
#      conservando las demas lineas del archivo.
#
# Este archivo va en ASCII a proposito (PowerShell 5.1 rompe las tildes).
# =====================================================================

$ErrorActionPreference = 'Stop'
$qaBackend = Split-Path -Parent $PSScriptRoot
Set-Location $qaBackend
$correo = 'qa.admin@phishshield.bo'

# 1. Contrasena aleatoria, sin imprimirla
$letras = [char[]]'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
$bytes = New-Object byte[] 24
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$contrasena = -join ($bytes | ForEach-Object { $letras[$_ % $letras.Length] })

# 2. Hash BCrypt (la herramienta lee la contrasena por la entrada estandar)
& .\mvnw.cmd -q dependency:build-classpath "-Dmdep.outputFile=target\cp.txt" | Out-Null
$hash = ($contrasena | java -cp (Get-Content target\cp.txt) herramientas\GenerarHashBcrypt.java).Trim()
if (-not $hash.StartsWith('$2')) { throw 'No se pudo calcular el hash BCrypt' }

# 3. Usuario en phishshield_qa
$sql = "INSERT INTO usuarios (nombres, apellidos, email, password_hash, rol, estado, email_verificado) " +
       "VALUES ('Admin', 'de Pruebas QA', '$correo', '$hash', 'admin', 'activo', true) " +
       "ON CONFLICT (email) DO UPDATE SET password_hash = EXCLUDED.password_hash, estado = 'activo', intentos_fallidos = 0;"
$sql | docker exec -i phishshield-db psql -U phishshield -d phishshield_qa -v ON_ERROR_STOP=1 -q
if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el usuario en phishshield_qa' }

# 4. qa-backend\.env: se reemplazan solo estas variables QA_*
$nuevas = [ordered]@{
    QA_BASE_URL      = 'http://localhost:8080'
    QA_FRONTEND_URL  = 'http://localhost:4200'
    QA_URLS_PERMITIDAS = 'http://localhost:8080,http://localhost:4200'
    QA_TEST_USER     = $correo
    QA_TEST_PASSWORD = $contrasena
    QA_AMBIENTE      = 'phishshield_qa'
}
$archivo = Join-Path $qaBackend '.env'
$lineas = @()
if (Test-Path $archivo) {
    $lineas = @(Get-Content $archivo | Where-Object { $_ -notmatch '^\s*(QA_BASE_URL|QA_FRONTEND_URL|QA_URLS_PERMITIDAS|QA_TEST_USER|QA_TEST_PASSWORD|QA_AMBIENTE)\s*=' })
} else {
    $lineas = @('# Variables de qa-backend (NO va a git). Ver .env.example.')
}
foreach ($nombre in $nuevas.Keys) { $lineas += "$nombre=$($nuevas[$nombre])" }
Set-Content -Path $archivo -Value $lineas -Encoding ascii

Remove-Variable contrasena, hash, sql
Write-Host "Usuario $correo listo en phishshield_qa. Credenciales guardadas en qa-backend\.env (no se muestran)."
