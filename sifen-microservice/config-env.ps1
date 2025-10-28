# ============================================
# SIFEN Microservice - Variables de Entorno
# ============================================
# RUC: 3518733-6 (GALEANO RAMON ANTONIO)
# ============================================

# ⚠️ REEMPLAZAR CON TU CONTRASEÑA REAL
# Contraseña del certificado digital
# (la que usaste al descargar el certificado desde SET)
$CERT_PASSWORD = Read-Host "Ingrese la contraseña del certificado" -AsSecureString
$env:SIFEN_CERT_PASSWORD = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto([System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($CERT_PASSWORD))

# Ambiente: DEV para testing, PROD para producción
$env:SIFEN_AMBIENTE="DEV"

# CSC para Testing (ambiente de pruebas)
$env:SIFEN_CSC="ABCD0000000000000000000000000000"
$env:SIFEN_CSC_ID="1"

# Tipo de certificado
$env:SIFEN_CERT_TYPE="PFX"

# Path del certificado (relativo al proyecto)
$env:SIFEN_CERT_PATH="keystore/certificado.pfx"

# Java Home
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-11.0.16.101-hotspot"
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"

# ============================================
# Para producción (cuando actives):
# ============================================
# $env:SIFEN_AMBIENTE="PROD"
# $env:SIFEN_CSC="91C17AB3bD8A1db74537eB519B51DCf7"
# $env:SIFEN_CSC_ID="1"
# Timbrado: 18376695

Write-Host ""
Write-Host "✅ Variables de entorno configuradas para SIFEN Testing" -ForegroundColor Green
Write-Host "RUC: 3518733-6" -ForegroundColor Cyan
Write-Host "Ambiente: $env:SIFEN_AMBIENTE" -ForegroundColor Cyan
Write-Host "CSC ID: $env:SIFEN_CSC_ID" -ForegroundColor Cyan
Write-Host "Certificado: $env:SIFEN_CERT_PATH" -ForegroundColor Cyan
Write-Host ""
Write-Host "Para ejecutar el microservicio:" -ForegroundColor Yellow
Write-Host "java -jar target\sifen-microservice-1.0.0.jar --server.port=8081" -ForegroundColor White
Write-Host ""
