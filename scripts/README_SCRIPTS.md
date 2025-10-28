# Scripts de Certificados para SIFEN

Este directorio contiene scripts para configurar certificados digitales necesarios para SIFEN.

## convert-pfx-to-jks.ps1
**Convierte certificado PFX a Java KeyStore (JKS)**

```powershell
# convert-pfx-to-jks.ps1
# Script para convertir certificado PFX a JKS para uso con rshk-jsifenlib

param(
    [Parameter(Mandatory=$true)]
    [string]$PfxPath,
    
    [Parameter(Mandatory=$true)]
    [string]$PfxPassword,
    
    [Parameter(Mandatory=$false)]
    [string]$JksPath = "certificado.jks",
    
    [Parameter(Mandatory=$false)]
    [string]$JksPassword = "changeit"
)

Write-Host "=== Conversión de Certificado PFX a JKS ===" -ForegroundColor Green
Write-Host ""

# Verificar que el archivo PFX existe
if (-Not (Test-Path $PfxPath)) {
    Write-Host "ERROR: El archivo PFX no existe: $PfxPath" -ForegroundColor Red
    exit 1
}

# Verificar que keytool está disponible
try {
    $null = Get-Command keytool -ErrorAction Stop
} catch {
    Write-Host "ERROR: keytool no está disponible. Asegúrese de que Java JDK esté instalado y en el PATH" -ForegroundColor Red
    exit 1
}

Write-Host "Archivo PFX: $PfxPath" -ForegroundColor Cyan
Write-Host "Archivo JKS destino: $JksPath" -ForegroundColor Cyan
Write-Host ""

# Eliminar JKS si ya existe
if (Test-Path $JksPath) {
    Write-Host "Eliminando JKS existente..." -ForegroundColor Yellow
    Remove-Item $JksPath -Force
}

# Convertir PFX a JKS
Write-Host "Convirtiendo PFX a JKS..." -ForegroundColor Yellow
Write-Host ""

$keytoolCmd = "keytool -importkeystore " +
    "-srckeystore `"$PfxPath`" " +
    "-srcstoretype PKCS12 " +
    "-srcstorepass `"$PfxPassword`" " +
    "-destkeystore `"$JksPath`" " +
    "-deststoretype JKS " +
    "-deststorepass `"$JksPassword`" " +
    "-destkeypass `"$JksPassword`""

Invoke-Expression $keytoolCmd

if ($LASTEXITCODE -eq 0) {
    Write-Host ""
    Write-Host "✓ Conversión exitosa!" -ForegroundColor Green
    Write-Host ""
    Write-Host "Información del KeyStore generado:" -ForegroundColor Cyan
    keytool -list -keystore "$JksPath" -storepass "$JksPassword"
    
    Write-Host ""
    Write-Host "=== Siguiente paso ===" -ForegroundColor Green
    Write-Host "Actualizar application.yml con:" -ForegroundColor White
    Write-Host "  sifen:" -ForegroundColor Gray
    Write-Host "    certificado_cliente:" -ForegroundColor Gray
    Write-Host "      tipo: JKS" -ForegroundColor Gray
    Write-Host "      archivo: keystore/$JksPath" -ForegroundColor Gray
    Write-Host "      contrasena: $JksPassword" -ForegroundColor Gray
} else {
    Write-Host ""
    Write-Host "✗ Error en la conversión" -ForegroundColor Red
    exit 1
}
```

**Uso:**
```powershell
.\scripts\convert-pfx-to-jks.ps1 `
    -PfxPath "certificado.pfx" `
    -PfxPassword "mi_password" `
    -JksPath "keystore/certificado.jks" `
    -JksPassword "changeit"
```

---

## import-sifen-cert.ps1
**Importa certificado SSL de SIFEN al truststore**

```powershell
# import-sifen-cert.ps1
# Script para importar certificado SSL de SIFEN al truststore de Java

param(
    [Parameter(Mandatory=$false)]
    [string]$SifenUrl = "sifen-test.set.gov.py",
    
    [Parameter(Mandatory=$false)]
    [int]$Port = 443,
    
    [Parameter(Mandatory=$false)]
    [string]$TruststorePath = "keystore/sifen-truststore.jks",
    
    [Parameter(Mandatory=$false)]
    [string]$TruststorePassword = "changeit",
    
    [Parameter(Mandatory=$false)]
    [string]$Alias = "sifen-test"
)

Write-Host "=== Importación de Certificado SSL de SIFEN ===" -ForegroundColor Green
Write-Host ""

Write-Host "URL de SIFEN: $SifenUrl" -ForegroundColor Cyan
Write-Host "Puerto: $Port" -ForegroundColor Cyan
Write-Host "Truststore: $TruststorePath" -ForegroundColor Cyan
Write-Host "Alias: $Alias" -ForegroundColor Cyan
Write-Host ""

# Verificar conectividad
Write-Host "Verificando conectividad con SIFEN..." -ForegroundColor Yellow

try {
    $testConnection = Test-NetConnection -ComputerName $SifenUrl -Port $Port -WarningAction SilentlyContinue
    
    if (-Not $testConnection.TcpTestSucceeded) {
        Write-Host "ERROR: No se puede conectar a $SifenUrl`:$Port" -ForegroundColor Red
        Write-Host "Verifique su conexión a Internet y que el servidor esté activo" -ForegroundColor Yellow
        exit 1
    }
    
    Write-Host "✓ Conectividad OK" -ForegroundColor Green
} catch {
    Write-Host "WARNING: No se pudo verificar conectividad (Test-NetConnection no disponible)" -ForegroundColor Yellow
}

Write-Host ""

# Descargar certificado usando OpenSSL (si está disponible)
Write-Host "Descargando certificado SSL..." -ForegroundColor Yellow

$certFile = "$Alias.crt"

try {
    # Intentar con openssl
    $opensslCmd = "openssl s_client -connect ${SifenUrl}:${Port} -showcerts < NUL 2>NUL | openssl x509 -outform PEM > $certFile"
    
    Invoke-Expression $opensslCmd
    
    if (Test-Path $certFile) {
        Write-Host "✓ Certificado descargado: $certFile" -ForegroundColor Green
    } else {
        throw "No se pudo descargar el certificado"
    }
    
} catch {
    Write-Host "ERROR: No se pudo descargar el certificado automáticamente" -ForegroundColor Red
    Write-Host "Por favor, descargue manualmente el certificado desde el navegador:" -ForegroundColor Yellow
    Write-Host "  1. Abra https://$SifenUrl en el navegador" -ForegroundColor Gray
    Write-Host "  2. Haga clic en el candado y exporte el certificado" -ForegroundColor Gray
    Write-Host "  3. Guarde como $certFile" -ForegroundColor Gray
    Write-Host "  4. Vuelva a ejecutar este script" -ForegroundColor Gray
    exit 1
}

Write-Host ""

# Crear directorio de keystore si no existe
$keystoreDir = Split-Path -Parent $TruststorePath
if ($keystoreDir -and -Not (Test-Path $keystoreDir)) {
    New-Item -ItemType Directory -Path $keystoreDir -Force | Out-Null
    Write-Host "✓ Directorio creado: $keystoreDir" -ForegroundColor Green
}

# Importar certificado al truststore
Write-Host "Importando certificado al truststore..." -ForegroundColor Yellow

# Eliminar alias si ya existe
keytool -delete -alias "$Alias" -keystore "$TruststorePath" -storepass "$TruststorePassword" 2>$null

# Importar certificado
$importCmd = "keytool -import -trustcacerts " +
    "-alias `"$Alias`" " +
    "-file `"$certFile`" " +
    "-keystore `"$TruststorePath`" " +
    "-storepass `"$TruststorePassword`" " +
    "-noprompt"

Invoke-Expression $importCmd

if ($LASTEXITCODE -eq 0) {
    Write-Host ""
    Write-Host "✓ Certificado importado exitosamente!" -ForegroundColor Green
    Write-Host ""
    Write-Host "Certificados en truststore:" -ForegroundColor Cyan
    keytool -list -keystore "$TruststorePath" -storepass "$TruststorePassword"
    
    Write-Host ""
    Write-Host "=== Siguiente paso ===" -ForegroundColor Green
    Write-Host "Actualizar application.yml con:" -ForegroundColor White
    Write-Host "  server:" -ForegroundColor Gray
    Write-Host "    ssl:" -ForegroundColor Gray
    Write-Host "      trust-store: $TruststorePath" -ForegroundColor Gray
    Write-Host "      trust-store-password: $TruststorePassword" -ForegroundColor Gray
    
    # Limpiar archivo temporal
    Remove-Item $certFile -Force -ErrorAction SilentlyContinue
} else {
    Write-Host ""
    Write-Host "✗ Error al importar certificado" -ForegroundColor Red
    exit 1
}
```

**Uso:**
```powershell
# Para ambiente de testing
.\scripts\import-sifen-cert.ps1

# Para ambiente de producción
.\scripts\import-sifen-cert.ps1 `
    -SifenUrl "sifen.set.gov.py" `
    -Alias "sifen-prod"
```

---

## test-certificate.ps1
**Verifica configuración de certificados**

```powershell
# test-certificate.ps1
# Script para verificar que los certificados están configurados correctamente

param(
    [Parameter(Mandatory=$false)]
    [string]$KeystorePath = "keystore/certificado.jks",
    
    [Parameter(Mandatory=$false)]
    [string]$KeystorePassword = "changeit",
    
    [Parameter(Mandatory=$false)]
    [string]$KeystoreType = "JKS"
)

Write-Host "=== Verificación de Certificados SIFEN ===" -ForegroundColor Green
Write-Host ""

# Verificar keytool
try {
    $null = Get-Command keytool -ErrorAction Stop
    Write-Host "✓ keytool disponible" -ForegroundColor Green
} catch {
    Write-Host "✗ keytool no encontrado" -ForegroundColor Red
    exit 1
}

Write-Host ""

# Verificar existencia de keystore
Write-Host "Verificando keystore..." -ForegroundColor Yellow
Write-Host "Ruta: $KeystorePath" -ForegroundColor Cyan

if (-Not (Test-Path $KeystorePath)) {
    Write-Host "✗ Keystore no encontrado: $KeystorePath" -ForegroundColor Red
    Write-Host ""
    Write-Host "Ejecute uno de estos comandos para crear el keystore:" -ForegroundColor Yellow
    Write-Host "  .\scripts\convert-pfx-to-jks.ps1 -PfxPath certificado.pfx -PfxPassword password" -ForegroundColor Gray
    exit 1
}

Write-Host "✓ Keystore encontrado" -ForegroundColor Green
Write-Host ""

# Listar certificados en keystore
Write-Host "Contenido del keystore:" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Gray

keytool -list -v -keystore "$KeystorePath" -storepass "$KeystorePassword" -storetype $KeystoreType

if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "✗ Error al leer keystore. Verifique la contraseña." -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Gray
Write-Host ""

# Obtener alias del certificado
$aliasOutput = keytool -list -keystore "$KeystorePath" -storepass "$KeystorePassword" -storetype $KeystoreType | Select-String -Pattern "^[a-zA-Z0-9]+"

if ($aliasOutput) {
    $alias = ($aliasOutput[0] -split ",")[0]
    Write-Host "✓ Alias del certificado: $alias" -ForegroundColor Green
} else {
    Write-Host "WARNING: No se pudo determinar el alias" -ForegroundColor Yellow
}

Write-Host ""

# Verificar fechas de validez
Write-Host "Verificando validez del certificado..." -ForegroundColor Yellow

$certInfo = keytool -list -v -keystore "$KeystorePath" -storepass "$KeystorePassword" -storetype $KeystoreType | Out-String

if ($certInfo -match "Válido desde:.*hasta:") {
    Write-Host "✓ Certificado válido" -ForegroundColor Green
} else {
    Write-Host "WARNING: No se pudo verificar validez del certificado" -ForegroundColor Yellow
}

Write-Host ""

# Resumen
Write-Host "=== Resumen ===" -ForegroundColor Green
Write-Host "Keystore: $KeystorePath" -ForegroundColor White
Write-Host "Tipo: $KeystoreType" -ForegroundColor White
Write-Host "Estado: OK" -ForegroundColor Green
Write-Host ""
Write-Host "El certificado está listo para usarse con SIFEN" -ForegroundColor Green
```

**Uso:**
```powershell
.\scripts\test-certificate.ps1 `
    -KeystorePath "keystore/certificado.jks" `
    -KeystorePassword "changeit"
```

---

## .gitignore para keystore
**Agregar a `.gitignore` del proyecto:**

```gitignore
# SIFEN Certificates - NEVER commit these
sifen-microservice/keystore/*.pfx
sifen-microservice/keystore/*.p12
sifen-microservice/keystore/*.jks
sifen-microservice/keystore/*.pem
sifen-microservice/keystore/*.key
sifen-microservice/keystore/*.crt

# Keep directory structure
!sifen-microservice/keystore/.gitkeep
```

**Crear archivo `.gitkeep`:**
```powershell
New-Item -Path "sifen-microservice\keystore\.gitkeep" -ItemType File -Force
```
