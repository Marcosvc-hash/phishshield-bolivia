# =====================================================================
# Crea (o renueva) el administrador del sistema PhishShield TQA.
# No toca ninguna base: el administrador vive en qa-backend\.env.
#
# Uso (desde cualquier carpeta):
#   powershell -ExecutionPolicy Bypass -File C:\proyectos\phishshield-bolivia\qa-backend\herramientas\crear-admin-tqa.ps1
#   (opcional) -Usuario otro.correo@phishshield.bo
#
# Que hace:
#   1. Genera una contrasena aleatoria de 20 caracteres (no se muestra).
#   2. Calcula su hash BCrypt con herramientas\GenerarHashBcrypt.java.
#   3. Escribe QA_ADMIN_USUARIO, QA_ADMIN_HASH y QA_ADMIN_CONTRASENA_INICIAL
#      en qa-backend\.env (ignorado por git), conservando las demas lineas.
#      qa-backend NO lee QA_ADMIN_CONTRASENA_INICIAL: esta ahi solo para que
#      usted la copie la primera vez. Borre esa linea despues de entrar.
#
# Para elegir su propia contrasena use GenerarHashBcrypt.java a mano (ver su
# comentario) y pegue el hash en QA_ADMIN_HASH.
# Este archivo va en ASCII a proposito (PowerShell 5.1 rompe las tildes).
# =====================================================================

param([string]$Usuario = 'tqa.admin@phishshield.bo')

$ErrorActionPreference = 'Stop'
$qaBackend = Split-Path -Parent $PSScriptRoot
Set-Location $qaBackend

# 1. Contrasena aleatoria, sin imprimirla
$letras = [char[]]'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
$bytes = New-Object byte[] 20
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
$contrasena = -join ($bytes | ForEach-Object { $letras[$_ % $letras.Length] })

# 2. Hash BCrypt (la herramienta lee la contrasena por la entrada estandar)
& .\mvnw.cmd -q dependency:build-classpath "-Dmdep.outputFile=target\cp.txt" | Out-Null
$hash = ($contrasena | java -cp (Get-Content target\cp.txt) herramientas\GenerarHashBcrypt.java).Trim()
if (-not $hash.StartsWith('$2')) { throw 'No se pudo calcular el hash BCrypt' }

# 3. qa-backend\.env: se reemplazan solo las variables QA_ADMIN_*
$nuevas = [ordered]@{
    QA_ADMIN_USUARIO            = $Usuario
    QA_ADMIN_HASH               = $hash
    QA_ADMIN_CONTRASENA_INICIAL = $contrasena
}
$archivo = Join-Path $qaBackend '.env'
$lineas = @()
if (Test-Path $archivo) {
    $lineas = @(Get-Content $archivo | Where-Object { $_ -notmatch '^\s*(QA_ADMIN_USUARIO|QA_ADMIN_HASH|QA_ADMIN_CONTRASENA_INICIAL)\s*=' })
} else {
    $lineas = @('# Variables de qa-backend (NO va a git). Ver .env.example.')
}
foreach ($nombre in $nuevas.Keys) { $lineas += "$nombre=$($nuevas[$nombre])" }
Set-Content -Path $archivo -Value $lineas -Encoding ascii

Remove-Variable contrasena, hash
Write-Host "Administrador $Usuario listo. Usuario, hash y contrasena inicial en qa-backend\.env (no se muestran)."
Write-Host 'Reinicie qa-backend para que tome el cambio.'
