# Integración SIFEN e-Kuatia con Laravel y rshk-jsifenlib

## 📋 Tabla de Contenidos
- [Arquitectura](#arquitectura)
- [Requisitos Previos](#requisitos-previos)
- [Estructura del Proyecto](#estructura-del-proyecto)
- [Instalación Paso a Paso](#instalación-paso-a-paso)
- [Configuración de Certificados](#configuración-de-certificados)
- [Variables de Entorno](#variables-de-entorno)
- [Uso de la API](#uso-de-la-api)
- [Testing y Troubleshooting](#testing-y-troubleshooting)
- [Seguridad y Despliegue](#seguridad-y-despliegue)

---

## 🏗️ Arquitectura

### Diagrama de Flujo

```
┌──────────┐         ┌─────────────┐         ┌──────────────────┐         ┌──────────┐
│          │  HTTP   │             │  HTTP   │                  │  HTTPS  │          │
│ Postman  ├────────►│  Laravel    ├────────►│  Microservicio   ├────────►│  SIFEN   │
│ / Client │         │  API        │         │  Java Spring     │         │  Testing │
│          │◄────────┤  (8000)     │◄────────┤  Boot (8080)     │◄────────┤          │
└──────────┘   JSON  └─────────────┘   JSON  └──────────────────┘   XML   └──────────┘
                            │                         │
                            │                         │
                            ▼                         ▼
                     ┌─────────────┐         ┌──────────────────┐
                     │   .env      │         │  KeyStore (.jks) │
                     │   Config    │         │  Certificado PFX │
                     └─────────────┘         └──────────────────┘
```

### Flujo de Datos

1. **Cliente (Postman)** envía JSON con datos del Documento Electrónico → `POST http://localhost:8000/api/sifen/enviar`
2. **Laravel API** valida el request y reenvía al microservicio Java → `POST http://localhost:8080/api/sifen/documento`
3. **Microservicio Java** usando `rshk-jsifenlib`:
   - Convierte JSON → Objeto DocumentoElectronico
   - Genera XML del DE
   - Firma digitalmente con certificado
   - Envía a SIFEN (ambiente testing)
4. **SIFEN** procesa y responde con CDC, estado y XML firmado
5. **Respuesta** se propaga de regreso: Java → Laravel → Cliente

---

## ⚙️ Requisitos Previos

### Software Necesario

| Software | Versión Mínima | Propósito |
|----------|---------------|-----------|
| PHP | 8.1+ | Ejecutar Laravel |
| Composer | 2.x | Gestión de dependencias PHP |
| Java JDK | 8+ (recomendado 11 o 17) | Ejecutar Spring Boot y rshk-jsifenlib |
| Maven | 3.6+ | Build del microservicio Java |
| OpenSSL | 1.1+ | Manejo de certificados |
| Git | 2.x | Control de versiones |

### Certificados y Credenciales

- **Certificado Digital** (.pfx) emitido por una CA reconocida por SIFEN
- **Contraseña del certificado**
- **CSC (Código de Seguridad del Contribuyente)** y su ID
- **RUC** del contribuyente

> ⚠️ **IMPORTANTE**: Para ambiente de testing, SIFEN proporciona certificados de prueba. Consulte la documentación oficial en https://www.dnit.gov.py/web/e-kuatia/documentacion-tecnica

---

## 📁 Estructura del Proyecto

```
roshkafac/
│
├── README.md (este archivo)
├── SIFEN_INTEGRATION_README.md
├── .env (Laravel config)
│
├── app/
│   ├── Http/
│   │   ├── Controllers/
│   │   │   └── SifenController.php          # ✅ Endpoint Laravel
│   │   └── Requests/
│   │       └── EnviarDocumentoRequest.php   # ✅ Validación
│   └── Services/
│       └── SifenClientService.php           # ✅ Cliente HTTP
│
├── routes/
│   └── api.php                              # ✅ Rutas API
│
├── sifen-microservice/                      # ✅ Microservicio Java
│   ├── pom.xml                              # Maven dependencies
│   ├── src/
│   │   └── main/
│   │       ├── java/com/roshka/sifen/
│   │       │   ├── SifenMicroserviceApplication.java
│   │       │   ├── controller/
│   │       │   │   └── SifenController.java
│   │       │   ├── service/
│   │       │   │   └── SifenDocumentoService.java
│   │       │   ├── dto/
│   │       │   │   ├── DocumentoElectronicoDTO.java
│   │       │   │   └── SifenResponseDTO.java
│   │       │   └── mapper/
│   │       │       └── DocumentoElectronicoMapper.java
│   │       └── resources/
│   │           └── application.yml
│   └── keystore/
│       ├── certificado.pfx                  # ⚠️ NO COMMITEAR
│       └── sifen-truststore.jks             # Certificados SIFEN
│
├── scripts/
│   ├── convert-pfx-to-jks.sh               # Conversión certificado
│   ├── import-sifen-cert.sh                # Importar CA SIFEN
│   └── test-certificate.sh                  # Verificar certificado
│
├── postman/
│   └── SIFEN_Integration.postman_collection.json
│
└── docs/
    ├── TROUBLESHOOTING.md
    ├── ENDPOINTS_SIFEN_TESTING.md
    └── TESTING_GUIDE.md
```

---

## 🚀 Instalación Paso a Paso

### 1. Configurar Proyecto Laravel

```powershell
# Navegar al directorio del proyecto
cd c:\laragon\www\roshkafac

# Instalar/actualizar dependencias
composer install

# Instalar Guzzle para llamadas HTTP
composer require guzzlehttp/guzzle

# Publicar configuración si es necesario
php artisan config:clear
php artisan cache:clear
```

### 2. Crear Estructura de Directorios para Java

```powershell
# Crear estructura del microservicio
New-Item -Path "sifen-microservice\src\main\java\com\roshka\sifen\controller" -ItemType Directory -Force
New-Item -Path "sifen-microservice\src\main\java\com\roshka\sifen\service" -ItemType Directory -Force
New-Item -Path "sifen-microservice\src\main\java\com\roshka\sifen\dto" -ItemType Directory -Force
New-Item -Path "sifen-microservice\src\main\java\com\roshka\sifen\mapper" -ItemType Directory -Force
New-Item -Path "sifen-microservice\src\main\resources" -ItemType Directory -Force
New-Item -Path "sifen-microservice\keystore" -ItemType Directory -Force
New-Item -Path "scripts" -ItemType Directory -Force
New-Item -Path "postman" -ItemType Directory -Force
New-Item -Path "docs" -ItemType Directory -Force
```

### 3. Instalar Java y Maven

```powershell
# Verificar instalación de Java
java -version
# Debe mostrar: java version "11.0.x" o superior

# Verificar Maven
mvn -version
# Debe mostrar: Apache Maven 3.6.x o superior

# Si no están instalados, descargar desde:
# Java: https://adoptium.net/
# Maven: https://maven.apache.org/download.cgi
```

### 4. Configurar Dependencias Maven (rshk-jsifenlib)

El archivo `pom.xml` ya está configurado (ver sección de archivos). Ejecutar:

```powershell
cd sifen-microservice
mvn clean install
```

### 5. Configurar Certificados

Ver sección [Configuración de Certificados](#configuración-de-certificados) más abajo.

---

## 🔐 Configuración de Certificados

### Paso 1: Obtener Certificado de Testing SIFEN

1. Solicitar certificado de prueba en: https://www.dnit.gov.py/
2. Descargar el archivo `.pfx` (ejemplo: `certificado_test.pfx`)
3. Guardar en `sifen-microservice/keystore/certificado.pfx`

### Paso 2: Convertir PFX a JKS (Java KeyStore)

#### Opción A: Usando keytool (recomendado)

```powershell
# Navegar al directorio de keystores
cd sifen-microservice\keystore

# Convertir PFX a JKS
keytool -importkeystore `
  -srckeystore certificado.pfx `
  -srcstoretype PKCS12 `
  -srcstorepass TU_PASSWORD_PFX `
  -destkeystore certificado.jks `
  -deststoretype JKS `
  -deststorepass TU_PASSWORD_JKS `
  -destkeypass TU_PASSWORD_JKS
```

#### Opción B: Usar el certificado PFX directamente

```powershell
# rshk-jsifenlib soporta PFX directamente, configurar en application.yml:
sifen:
  certificado_cliente:
    tipo: PFX
    archivo: keystore/certificado.pfx
    contrasena: TU_PASSWORD_PFX
```

### Paso 3: Importar Certificado de SIFEN (CA)

Si SIFEN requiere confiar en su certificado SSL:

```powershell
# Descargar certificado de SIFEN testing
# URL de ejemplo (verificar en documentación oficial):
# https://sifen-test.set.gov.py/

# Importar al truststore de Java
keytool -import `
  -alias sifen-test `
  -file sifen-test.crt `
  -keystore sifen-truststore.jks `
  -storepass changeit

# Verificar importación
keytool -list -keystore sifen-truststore.jks -storepass changeit
```

### Paso 4: Verificar Certificado

```powershell
# Ver información del certificado
keytool -list -v -keystore certificado.jks -storepass TU_PASSWORD

# Ver alias del certificado
keytool -list -keystore certificado.jks -storepass TU_PASSWORD
```

### ⚠️ Notas de Seguridad para Certificados

1. **NUNCA** commitear archivos `.pfx` o `.jks` al repositorio
2. Agregar a `.gitignore`:
   ```gitignore
   sifen-microservice/keystore/*.pfx
   sifen-microservice/keystore/*.jks
   sifen-microservice/keystore/*.p12
   ```
3. Usar variables de entorno para contraseñas
4. Rotar certificados regularmente según política de SIFEN
5. Usar certificados diferentes para testing/producción

---

## 🔧 Variables de Entorno

### Laravel (.env)

Agregar al archivo `.env` de Laravel:

```env
# SIFEN Configuration
SIFEN_MICROSERVICE_URL=http://localhost:8080/api/sifen
SIFEN_MICROSERVICE_TIMEOUT=60
SIFEN_ENABLED=true
```

### Spring Boot (application.yml)

Crear archivo `sifen-microservice/src/main/resources/application.yml`:

```yaml
server:
  port: 8080

spring:
  application:
    name: sifen-microservice

# Configuración SIFEN
sifen:
  ambiente: DEV  # DEV para testing, PROD para producción
  
  # URLs de SIFEN Testing (Verificar en documentación oficial)
  url_base: https://sifen-test.set.gov.py/de/ws/sync/recepcion
  url_consulta: https://sifen-test.set.gov.py/de/ws/consultas/consulta-ruc
  url_consulta_de: https://sifen-test.set.gov.py/de/ws/consultas/consulta-de
  
  # Certificado Cliente
  certificado_cliente:
    usar: true
    tipo: PFX  # PFX o JKS
    archivo: ${SIFEN_CERT_PATH:keystore/certificado.pfx}
    contrasena: ${SIFEN_CERT_PASSWORD:changeit}
  
  # Código de Seguridad del Contribuyente
  csc: ${SIFEN_CSC:ABCD0000000000000000000000000000}
  csc_id: ${SIFEN_CSC_ID:0001}
  
  # Timeouts (en segundos)
  timeout_conexion: 30
  timeout_lectura: 60
  
  # Habilitar Notas Técnicas
  habilitar_nota_tecnica_13: true

# Logging
logging:
  level:
    com.roshka.sifen: DEBUG
    org.springframework.web: INFO
  pattern:
    console: "%d{yyyy-MM-dd HH:mm:ss} - %msg%n"
```

### Variables de Sistema (Windows)

```powershell
# Establecer variables de entorno del sistema
[System.Environment]::SetEnvironmentVariable("SIFEN_CERT_PASSWORD", "tu_password", "User")
[System.Environment]::SetEnvironmentVariable("SIFEN_CSC", "tu_csc", "User")
[System.Environment]::SetEnvironmentVariable("SIFEN_CSC_ID", "0001", "User")
```

---

## 📡 URLs y Endpoints de SIFEN Testing

### Ambiente de Pruebas (DEV)

| Servicio | URL Testing | Descripción |
|----------|-------------|-------------|
| Recepción DE (Síncrono) | `https://sifen-test.set.gov.py/de/ws/sync/recepcion` | Envío individual de DE |
| Recepción Lote (Asíncrono) | `https://sifen-test.set.gov.py/de/ws/async/recibe-lote` | Envío por lotes |
| Consulta RUC | `https://sifen-test.set.gov.py/de/ws/consultas/consulta-ruc` | Validar RUC |
| Consulta DE | `https://sifen-test.set.gov.py/de/ws/consultas/consulta` | Consultar DE por CDC |
| Consulta Lote | `https://sifen-test.set.gov.py/de/ws/consultas/consulta-lote` | Consultar estado de lote |
| Recepción Eventos | `https://sifen-test.set.gov.py/de/ws/eventos/recepcion` | Eventos (cancelación, etc.) |

### Consulta de CDC

El CDC (Código de Control) se genera automáticamente según:

```
CDC = [RUC][DV][Establecimiento][PuntoExpedición][TipoDE][Número][CodigoSeguridadAleatorio]

Ejemplo: 80089752-3-001-002-01-0000007-2021040613265708133
```

---

## 📝 Uso de la API

### Ejemplo de Request Completo

#### JSON de entrada (Factura Electrónica)

```json
{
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
    "nombreFantasia": "EMPRESA PRUEBA",
    "actividadEconomica": [
      {
        "codigo": "47190",
        "descripcion": "Venta al por menor"
      }
    ],
    "direccion": "Av. Mariscal López 123",
    "numeroCasa": "123",
    "departamento": 11,
    "distrito": 1,
    "ciudad": 1,
    "pais": "PRY",
    "telefono": "021123456",
    "email": "contacto@empresa.com.py"
  },
  "receptor": {
    "tipoContribuyente": 2,
    "tipoDocumento": 1,
    "numeroDocumento": "4579993",
    "razonSocial": "Juan Pérez",
    "direccion": "Av. España 456",
    "numeroCasa": "456",
    "departamento": 11,
    "distrito": 1,
    "ciudad": 1,
    "pais": "PRY",
    "telefono": "0981123456",
    "email": "juan.perez@email.com"
  },
  "items": [
    {
      "codigo": "001",
      "descripcion": "Servicio de Consultoría",
      "cantidad": 1,
      "unidadMedida": "UNI",
      "precioUnitario": 1200000,
      "descuento": 0,
      "tasaIVA": 10,
      "baseGravada": 1090909,
      "liquidacionIVA": 109091
    },
    {
      "codigo": "002",
      "descripcion": "Servicio de Soporte Técnico",
      "cantidad": 2,
      "unidadMedida": "UNI",
      "precioUnitario": 500000,
      "descuento": 50000,
      "tasaIVA": 10,
      "baseGravada": 863636,
      "liquidacionIVA": 86364
    }
  ],
  "totales": {
    "subtotal": 2150000,
    "descuento": 50000,
    "totalOperacion": 2100000,
    "totalIVA": 195455,
    "totalGeneral": 2100000
  },
  "condicionPago": {
    "tipo": 1,
    "descripcion": "Contado",
    "plazo": "Inmediato"
  },
  "timbrado": {
    "numero": 12557662,
    "fechaInicio": "2021-01-01",
    "fechaFin": "2025-12-31"
  }
}
```

### cURL Example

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
    "emisor": {
      "ruc": "80089752",
      "razonSocial": "EMPRESA DE PRUEBA S.A."
    },
    "receptor": {
      "tipoDocumento": 1,
      "numeroDocumento": "4579993",
      "razonSocial": "Juan Pérez"
    },
    "items": [{
      "codigo": "001",
      "descripcion": "Servicio de Consultoría",
      "cantidad": 1,
      "precioUnitario": 1200000
    }],
    "totales": {
      "totalGeneral": 1200000
    }
  }'
```

### Respuesta Esperada (Éxito)

```json
{
  "success": true,
  "cdc": "80089752300100200100000012021040613265708133",
  "estado": "Aprobado",
  "mensaje": "Documento electrónico aprobado correctamente",
  "numeroProtocolo": "2021040613265708133",
  "fechaRecepcion": "2025-10-26T10:30:15",
  "xmlFirmado": "PD94bWwgdmVyc2lvbj0iMS4wIiBlbmNvZGluZz0iVVRGLTgiPz4KPHJERSB4bWxucz0iaHR0...",
  "qrCode": "https://ekuatia.set.gov.py/consultas/qr?nVersion=150&Id=..."
}
```

### Respuesta de Error

```json
{
  "success": false,
  "error": {
    "codigo": "422",
    "mensaje": "Error de validación en el documento electrónico",
    "detalles": [
      {
        "campo": "gEmis.dRucEm",
        "error": "RUC inválido"
      }
    ]
  },
  "timestamp": "2025-10-26T10:30:15Z"
}
```

---

## 🧪 Testing y Troubleshooting

### Errores Comunes

#### 1. Error de Firma Digital

**Síntoma**: `Error al firmar documento: java.security.UnrecoverableKeyException`

**Causa**: Contraseña del certificado incorrecta o archivo corrupto

**Solución**:
```powershell
# Verificar certificado
keytool -list -v -keystore certificado.jks -storepass TU_PASSWORD

# Revisar application.yml
sifen:
  certificado_cliente:
    contrasena: ${SIFEN_CERT_PASSWORD}
```

#### 2. Error de Validación SIFEN (422)

**Síntoma**: `"codigo": "422", "mensaje": "Error de validación"`

**Causa**: Datos del DE no cumplen con el esquema XSD

**Solución**:
```powershell
# Verificar XML generado contra XSD
# Descargar XSD desde: https://www.dnit.gov.py/documents/...
# Validar con herramienta online o local

# Revisar logs del microservicio
cd sifen-microservice
tail -f logs/spring.log
```

#### 3. Timeout de Conexión

**Síntoma**: `ConnectException: Connection timed out`

**Causa**: No se puede conectar a SIFEN testing

**Solución**:
```powershell
# Verificar conectividad
Test-NetConnection -ComputerName sifen-test.set.gov.py -Port 443

# Verificar certificados SSL
openssl s_client -connect sifen-test.set.gov.py:443 -showcerts

# Importar certificado si es necesario
keytool -import -alias sifen-test -file sifen-cert.pem `
  -keystore sifen-truststore.jks -storepass changeit
```

#### 4. Error de Certificado No Confiable

**Síntoma**: `PKIX path building failed: unable to find valid certification path`

**Causa**: Java no confía en el certificado de SIFEN

**Solución**:
```powershell
# Opción 1: Importar CA de SIFEN al truststore
keytool -import -trustcacerts -alias sifen-ca `
  -file sifen-ca.crt `
  -keystore $JAVA_HOME\lib\security\cacerts `
  -storepass changeit

# Opción 2: Especificar truststore en application.yml
server:
  ssl:
    trust-store: keystore/sifen-truststore.jks
    trust-store-password: changeit
```

### Logs y Debugging

#### Habilitar Logs Detallados (Laravel)

```php
// config/logging.php
'channels' => [
    'sifen' => [
        'driver' => 'daily',
        'path' => storage_path('logs/sifen.log'),
        'level' => 'debug',
        'days' => 14,
    ],
],
```

#### Ver Logs de Spring Boot

```powershell
# En desarrollo
cd sifen-microservice
mvn spring-boot:run

# Ver logs en tiempo real
tail -f logs/spring.log | Select-String "SIFEN"
```

### Validación de XML contra XSD

```powershell
# Descargar XSD oficial desde DNIT
Invoke-WebRequest -Uri "https://www.dnit.gov.py/documents/.../siRecepDE_v150.xsd" `
  -OutFile "siRecepDE_v150.xsd"

# Validar XML generado (requiere herramienta como xmllint)
xmllint --noout --schema siRecepDE_v150.xsd documento_generado.xml
```

---

## 🔒 Seguridad y Despliegue

### Checklist de Seguridad

- [ ] Certificados NO commiteados al repositorio (`.gitignore`)
- [ ] Contraseñas en variables de entorno, NO en código
- [ ] HTTPS/TLS entre Laravel y microservicio en producción
- [ ] Rate limiting configurado en Laravel
- [ ] Validación exhaustiva de inputs
- [ ] Logs sin información sensible (passwords, CSC)
- [ ] Firewall configurado para permitir solo IPs de SIFEN
- [ ] Backup regular de certificados y configuraciones

### Configuración de TLS entre Laravel y Java

#### Generar Certificado para Microservicio

```powershell
# Generar certificado autofirmado para desarrollo
keytool -genkeypair -alias microservicio `
  -keyalg RSA -keysize 2048 `
  -keystore microservicio-ssl.jks `
  -validity 365 `
  -storepass changeit `
  -dname "CN=localhost, OU=Development, O=Roshka, L=Asuncion, ST=Central, C=PY"

# Exportar certificado público
keytool -export -alias microservicio `
  -keystore microservicio-ssl.jks `
  -file microservicio.crt `
  -storepass changeit
```

#### Configurar Spring Boot con HTTPS

```yaml
# application.yml
server:
  port: 8443
  ssl:
    enabled: true
    key-store: keystore/microservicio-ssl.jks
    key-store-password: ${SSL_KEYSTORE_PASSWORD:changeit}
    key-store-type: JKS
    key-alias: microservicio
```

#### Configurar Laravel para Confiar en Certificado

```php
// app/Services/SifenClientService.php
$client = new \GuzzleHttp\Client([
    'verify' => storage_path('certificates/microservicio.crt'), // En producción
    // 'verify' => false, // Solo desarrollo, NUNCA en producción
]);
```

### Límites y Retries

#### Laravel

```php
// config/services.php
'sifen_microservice' => [
    'url' => env('SIFEN_MICROSERVICE_URL'),
    'timeout' => env('SIFEN_MICROSERVICE_TIMEOUT', 60),
    'retry_times' => 3,
    'retry_sleep' => 1000, // milliseconds
],
```

#### Implementar Retry Logic

```php
// app/Services/SifenClientService.php
use Illuminate\Support\Facades\Http;

public function enviarDocumento($data)
{
    return Http::retry(3, 1000)
        ->timeout(60)
        ->post($this->microserviceUrl . '/documento', $data)
        ->throw()
        ->json();
}
```

### Monitoreo y Alertas

#### Laravel (Logging)

```php
// Ejemplo en SifenController
Log::channel('sifen')->info('Enviando DE', [
    'cdc' => $cdc,
    'ruc_emisor' => $data['emisor']['ruc'],
]);
```

#### Métricas de Spring Boot

```yaml
# application.yml
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  metrics:
    export:
      prometheus:
        enabled: true
```

### Despliegue en Producción

#### Checklist

1. **Cambiar ambiente a PROD**:
   ```yaml
   sifen:
     ambiente: PROD
     url_base: https://sifen.set.gov.py/de/ws/sync/recepcion
   ```

2. **Certificado válido de producción**

3. **Variables de entorno seguras**

4. **Reverse proxy (Nginx)**:
   ```nginx
   server {
       listen 443 ssl;
       server_name api.tudominio.com;
       
       ssl_certificate /path/to/cert.pem;
       ssl_certificate_key /path/to/key.pem;
       
       location /api/sifen {
           proxy_pass http://localhost:8000;
           proxy_set_header Host $host;
           proxy_set_header X-Real-IP $remote_addr;
       }
   }
   ```

5. **Firewall rules** (permitir solo IPs de SIFEN)

---

## 📚 Referencias

- **Repositorio rshk-jsifenlib**: https://github.com/roshkadev/rshk-jsifenlib
- **Documentación SIFEN**: https://www.dnit.gov.py/web/e-kuatia/documentacion-tecnica
- **Manual Técnico V150**: https://www.dnit.gov.py/documents/.../Manual+Técnico+Versión+150.pdf
- **Maven Central rshk-jsifenlib**: https://central.sonatype.com/artifact/com.roshka.sifen/rshk-jsifenlib

---

## 📞 Soporte

Para problemas con:
- **rshk-jsifenlib**: Crear issue en https://github.com/roshkadev/rshk-jsifenlib/issues
- **SIFEN**: Contactar soporte DNIT: https://www.dnit.gov.py/
- **Esta implementación**: Consultar documentación en `docs/`

---

**Autor**: GitHub Copilot  
**Fecha**: Octubre 2025  
**Versión**: 1.0  
**Licencia**: MIT
