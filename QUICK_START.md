# Guía de Inicio Rápido - SIFEN Integration

Esta guía te llevará paso a paso desde cero hasta enviar tu primer documento electrónico a SIFEN.

## 📋 Prerequisitos Verificados

Antes de comenzar, ejecuta estos comandos para verificar que tienes todo instalado:

```powershell
# 1. PHP
php --version
# Debe mostrar: PHP 8.1 o superior

# 2. Composer
composer --version

# 3. Java
java -version
# Debe mostrar: Java 11 o superior

# 4. Maven
mvn -version

# 5. Git
git --version
```

Si falta alguno, consulta [SIFEN_INTEGRATION_README.md](SIFEN_INTEGRATION_README.md#requisitos-previos).

---

## 🚀 Setup Rápido (10 minutos)

### Paso 1: Configurar Laravel (2 min)

```powershell
# Navegar al proyecto
cd c:\laragon\www\roshkafac

# Instalar dependencias
composer install

# Si Guzzle no está instalado
composer require guzzlehttp/guzzle

# Agregar variables de entorno al .env
Add-Content .env @"

# SIFEN Configuration
SIFEN_MICROSERVICE_URL=http://localhost:8080/api/sifen
SIFEN_MICROSERVICE_TIMEOUT=60
SIFEN_ENABLED=true
"@

# Limpiar cache
php artisan config:clear
php artisan cache:clear
```

### Paso 2: Compilar Microservicio Java (3 min)

```powershell
# Navegar al microservicio
cd sifen-microservice

# Compilar (primera vez puede tardar descargando dependencias)
mvn clean install

# Verificar que compiló exitosamente
# Debe mostrar: BUILD SUCCESS
```

### Paso 3: Configurar Certificado (3 min)

```powershell
# Copiar tu certificado PFX al directorio keystore
Copy-Item "C:\ruta\a\tu\certificado.pfx" "keystore\certificado.pfx"

# Convertir a JKS (opcional, PFX funciona directamente)
..\scripts\convert-pfx-to-jks.ps1 `
    -PfxPath "keystore\certificado.pfx" `
    -PfxPassword "TU_PASSWORD"

# Configurar variables de entorno
[System.Environment]::SetEnvironmentVariable("SIFEN_CERT_PASSWORD", "TU_PASSWORD", "User")
[System.Environment]::SetEnvironmentVariable("SIFEN_CSC", "TU_CSC_32_CARACTERES", "User")
[System.Environment]::SetEnvironmentVariable("SIFEN_CSC_ID", "0001", "User")

# Reiniciar PowerShell para que tome las variables
```

### Paso 4: Iniciar Servicios (2 min)

**Terminal 1 - Laravel:**
```powershell
cd c:\laragon\www\roshkafac
php artisan serve
# Debe mostrar: Server running on [http://localhost:8000]
```

**Terminal 2 - Java Microservice:**
```powershell
cd c:\laragon\www\roshkafac\sifen-microservice
mvn spring-boot:run
# Esperar mensaje: Started SifenMicroserviceApplication in X seconds
```

### Paso 5: Verificar Setup ✓

```powershell
# Test Laravel
Invoke-RestMethod -Uri "http://localhost:8000/api/sifen/test"

# Test Java
Invoke-RestMethod -Uri "http://localhost:8080/api/sifen/health"

# Ambos deben responder 200 OK
```

---

## 📤 Enviar Tu Primer Documento

### Usando cURL (PowerShell)

```powershell
$headers = @{
    "Content-Type" = "application/json"
    "Accept" = "application/json"
}

$body = @"
{
  "tipoDocumento": 1,
  "establecimiento": "001",
  "puntoExpedicion": "002",
  "numeroDocumento": "0000001",
  "fechaEmision": "$(Get-Date -Format 'yyyy-MM-ddTHH:mm:ss')",
  "tipoEmision": 1,
  "tipoTransaccion": 1,
  "tipoImpuesto": 1,
  "moneda": "PYG",
  "condicionOperacion": 1,
  "emisor": {
    "ruc": "80089752",
    "razonSocial": "EMPRESA DE PRUEBA S.A.",
    "actividadEconomica": [
      {
        "codigo": "47190",
        "descripcion": "Comercio"
      }
    ],
    "direccion": "Asunción",
    "departamento": 11,
    "distrito": 1,
    "ciudad": 1,
    "pais": "PRY"
  },
  "receptor": {
    "tipoContribuyente": 2,
    "tipoDocumento": 1,
    "numeroDocumento": "1234567",
    "razonSocial": "Cliente Test",
    "pais": "PRY"
  },
  "items": [
    {
      "codigo": "PROD001",
      "descripcion": "Producto de prueba",
      "cantidad": 1,
      "unidadMedida": "UNI",
      "precioUnitario": 100000,
      "tasaIVA": 10,
      "baseGravada": 90909,
      "liquidacionIVA": 9091
    }
  ],
  "totales": {
    "totalOperacion": 100000,
    "totalIVA": 9091,
    "totalGeneral": 100000
  },
  "timbrado": {
    "numero": 12557662,
    "fechaInicio": "2021-01-01",
    "fechaFin": "2025-12-31"
  }
}
"@

# Enviar documento
$response = Invoke-RestMethod `
    -Uri "http://localhost:8000/api/sifen/enviar" `
    -Method Post `
    -Headers $headers `
    -Body $body

# Ver respuesta
$response | ConvertTo-Json -Depth 10
```

### Usando cURL (Bash/Git Bash)

```bash
curl -X POST http://localhost:8000/api/sifen/enviar \
  -H "Content-Type: application/json" \
  -H "Accept: application/json" \
  -d '{
    "tipoDocumento": 1,
    "establecimiento": "001",
    "puntoExpedicion": "002",
    "numeroDocumento": "0000001",
    "fechaEmision": "2025-10-26T10:30:00",
    "tipoEmision": 1,
    "tipoTransaccion": 1,
    "tipoImpuesto": 1,
    "moneda": "PYG",
    "condicionOperacion": 1,
    "emisor": {
      "ruc": "80089752",
      "razonSocial": "EMPRESA DE PRUEBA S.A.",
      "actividadEconomica": [{"codigo": "47190", "descripcion": "Comercio"}],
      "direccion": "Asunción",
      "departamento": 11,
      "distrito": 1,
      "ciudad": 1,
      "pais": "PRY"
    },
    "receptor": {
      "tipoContribuyente": 2,
      "tipoDocumento": 1,
      "numeroDocumento": "1234567",
      "razonSocial": "Cliente Test",
      "pais": "PRY"
    },
    "items": [{
      "codigo": "PROD001",
      "descripcion": "Producto de prueba",
      "cantidad": 1,
      "unidadMedida": "UNI",
      "precioUnitario": 100000,
      "tasaIVA": 10,
      "baseGravada": 90909,
      "liquidacionIVA": 9091
    }],
    "totales": {
      "totalOperacion": 100000,
      "totalIVA": 9091,
      "totalGeneral": 100000
    },
    "timbrado": {
      "numero": 12557662,
      "fechaInicio": "2021-01-01",
      "fechaFin": "2025-12-31"
    }
  }'
```

### Respuesta Esperada (Éxito)

```json
{
  "success": true,
  "cdc": "80089752300100200100000012025102610265708133",
  "estado": "Aprobado",
  "mensaje": "Documento electrónico aprobado correctamente",
  "numeroProtocolo": "2025102610265708133",
  "fechaRecepcion": "2025-10-26T10:30:15",
  "xmlFirmado": "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4K...",
  "qrCode": "https://ekuatia.set.gov.py/consultas/qr?nVersion=150&Id=...",
  "timestamp": "2025-10-26T10:30:15Z"
}
```

### Consultar Documento Enviado

```powershell
# Usando el CDC de la respuesta anterior
$cdc = "80089752300100200100000012025102610265708133"

Invoke-RestMethod -Uri "http://localhost:8000/api/sifen/consultar/$cdc"
```

---

## 🔍 Verificar que Todo Funciona

### Checklist Completo

```powershell
# Script de verificación automatizado
function Test-SifenIntegration {
    Write-Host "=== Verificación Completa de Integración SIFEN ===" -ForegroundColor Green
    Write-Host ""
    
    $allOk = $true
    
    # 1. Laravel API
    Write-Host "1. Verificando Laravel API..." -ForegroundColor Cyan
    try {
        $response = Invoke-RestMethod -Uri "http://localhost:8000/api/sifen/test"
        if ($response.success -eq $true) {
            Write-Host "   ✓ Laravel API funcionando" -ForegroundColor Green
        } else {
            Write-Host "   ✗ Laravel API responde pero con error" -ForegroundColor Red
            $allOk = $false
        }
    } catch {
        Write-Host "   ✗ Laravel API no responde" -ForegroundColor Red
        Write-Host "   Asegúrese de que Laravel esté corriendo en http://localhost:8000" -ForegroundColor Yellow
        $allOk = $false
    }
    
    # 2. Microservicio Java
    Write-Host "`n2. Verificando Microservicio Java..." -ForegroundColor Cyan
    try {
        $response = Invoke-RestMethod -Uri "http://localhost:8080/api/sifen/health"
        if ($response.status -eq "UP") {
            Write-Host "   ✓ Microservicio Java funcionando" -ForegroundColor Green
        } else {
            Write-Host "   ✗ Microservicio Java en estado: $($response.status)" -ForegroundColor Red
            $allOk = $false
        }
    } catch {
        Write-Host "   ✗ Microservicio Java no responde" -ForegroundColor Red
        Write-Host "   Ejecute: cd sifen-microservice; mvn spring-boot:run" -ForegroundColor Yellow
        $allOk = $false
    }
    
    # 3. Certificado
    Write-Host "`n3. Verificando Certificado..." -ForegroundColor Cyan
    if (Test-Path "sifen-microservice\keystore\certificado.pfx") {
        Write-Host "   ✓ Certificado PFX encontrado" -ForegroundColor Green
    } elseif (Test-Path "sifen-microservice\keystore\certificado.jks") {
        Write-Host "   ✓ Certificado JKS encontrado" -ForegroundColor Green
    } else {
        Write-Host "   ✗ No se encontró certificado" -ForegroundColor Red
        Write-Host "   Copie su certificado a: sifen-microservice\keystore\" -ForegroundColor Yellow
        $allOk = $false
    }
    
    # 4. Conectividad SIFEN
    Write-Host "`n4. Verificando Conectividad con SIFEN..." -ForegroundColor Cyan
    try {
        $conn = Test-NetConnection -ComputerName sifen-test.set.gov.py -Port 443 -WarningAction SilentlyContinue -ErrorAction Stop
        if ($conn.TcpTestSucceeded) {
            Write-Host "   ✓ Conectividad con SIFEN OK" -ForegroundColor Green
        } else {
            Write-Host "   ✗ No se puede conectar a SIFEN" -ForegroundColor Red
            $allOk = $false
        }
    } catch {
        Write-Host "   ⚠ No se pudo verificar conectividad" -ForegroundColor Yellow
    }
    
    # 5. Variables de entorno
    Write-Host "`n5. Verificando Variables de Entorno..." -ForegroundColor Cyan
    $hasPassword = [Environment]::GetEnvironmentVariable("SIFEN_CERT_PASSWORD", "User") -ne $null
    $hasCSC = [Environment]::GetEnvironmentVariable("SIFEN_CSC", "User") -ne $null
    
    if ($hasPassword -and $hasCSC) {
        Write-Host "   ✓ Variables de entorno configuradas" -ForegroundColor Green
    } else {
        Write-Host "   ⚠ Faltan variables de entorno" -ForegroundColor Yellow
        if (-not $hasPassword) { Write-Host "     - SIFEN_CERT_PASSWORD no configurada" -ForegroundColor Gray }
        if (-not $hasCSC) { Write-Host "     - SIFEN_CSC no configurada" -ForegroundColor Gray }
    }
    
    # Resumen
    Write-Host "`n============================================" -ForegroundColor Gray
    if ($allOk) {
        Write-Host "✓ SISTEMA LISTO PARA ENVIAR DOCUMENTOS" -ForegroundColor Green
        Write-Host "`nPróximo paso:" -ForegroundColor Cyan
        Write-Host "  Importar colección Postman desde: postman\SIFEN_Integration.postman_collection.json" -ForegroundColor White
    } else {
        Write-Host "✗ HAY PROBLEMAS QUE RESOLVER" -ForegroundColor Red
        Write-Host "`nConsulte la documentación:" -ForegroundColor Cyan
        Write-Host "  docs\TROUBLESHOOTING.md" -ForegroundColor White
    }
    Write-Host "============================================" -ForegroundColor Gray
}

# Ejecutar verificación
Test-SifenIntegration
```

---

## 📚 Próximos Pasos

### 1. Importar Colección Postman
- Abrir Postman
- File → Import
- Seleccionar: `postman\SIFEN_Integration.postman_collection.json`
- Configurar variables de entorno en Postman:
  - `laravel_url`: `http://localhost:8000`
  - `java_url`: `http://localhost:8080`

### 2. Probar Diferentes Tipos de Documentos
- Factura Electrónica (tipo 1)
- Nota de Crédito (tipo 5)
- Nota de Débito (tipo 6)
- Nota de Remisión (tipo 7)

### 3. Implementar en Producción
Consultar: [SIFEN_INTEGRATION_README.md#seguridad-y-despliegue](SIFEN_INTEGRATION_README.md#seguridad-y-despliegue)

---

## 🆘 ¿Algo No Funciona?

### Errores Comunes

**1. "Connection refused" (Java no responde)**
```powershell
cd sifen-microservice
mvn spring-boot:run
```

**2. "Certificado no encontrado"**
```powershell
# Verificar ruta del certificado
Test-Path "sifen-microservice\keystore\certificado.pfx"

# Si no existe, copiarlo
Copy-Item "ruta\original\certificado.pfx" "sifen-microservice\keystore\"
```

**3. "Error 422: Validación"**
- Verificar que todos los campos requeridos estén presentes
- Consultar: `docs\TROUBLESHOOTING.md`

**4. "PKIX path building failed"**
```powershell
# Importar certificado de SIFEN
.\scripts\import-sifen-cert.ps1
```

### Obtener Ayuda

1. **Logs Laravel**: `tail -f storage\logs\sifen.log`
2. **Logs Java**: `tail -f sifen-microservice\logs\sifen-microservice.log`
3. **Documentación**: `docs\TROUBLESHOOTING.md`
4. **Issues rshk-jsifenlib**: https://github.com/roshkadev/rshk-jsifenlib/issues

---

## 📖 Documentación Completa

| Documento | Descripción |
|-----------|-------------|
| [SIFEN_INTEGRATION_README.md](SIFEN_INTEGRATION_README.md) | Guía completa de instalación y arquitectura |
| [JAVA_MICROSERVICE_CODE.md](docs\JAVA_MICROSERVICE_CODE.md) | Código completo del microservicio Java |
| [TROUBLESHOOTING.md](docs\TROUBLESHOOTING.md) | Guía de errores y soluciones |
| [README_SCRIPTS.md](scripts\README_SCRIPTS.md) | Scripts de certificados |

---

**¡Listo! Ya puedes empezar a facturar electrónicamente con SIFEN** 🎉

Para soporte adicional, consulta:
- Manual Técnico SIFEN v150: https://www.dnit.gov.py/
- Repositorio rshk-jsifenlib: https://github.com/roshkadev/rshk-jsifenlib
