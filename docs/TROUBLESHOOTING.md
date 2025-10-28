# Troubleshooting y Guía de Errores - Integración SIFEN

Esta guía detalla errores comunes, su diagnóstico y soluciones al integrar SIFEN con Laravel y rshk-jsifenlib.

## Tabla de Contenidos
- [Errores de Certificados](#errores-de-certificados)
- [Errores de Validación SIFEN](#errores-de-validación-sifen)
- [Errores de Conexión](#errores-de-conexión)
- [Errores de Configuración](#errores-de-configuración)
- [Validación de XML](#validación-de-xml)
- [Logs y Debugging](#logs-y-debugging)
- [Testing](#testing)

---

## Errores de Certificados

### 1. `UnrecoverableKeyException: Cannot recover key`

**Síntoma:**
```
java.security.UnrecoverableKeyException: Cannot recover key
```

**Causas:**
- Contraseña del certificado incorrecta
- Certificado corrupto
- Formato de certificado incorrecto

**Diagnóstico:**
```powershell
# Verificar certificado
keytool -list -v -keystore certificado.jks -storepass TU_PASSWORD

# Ver alias
keytool -list -keystore certificado.jks -storepass TU_PASSWORD
```

**Solución:**
```powershell
# 1. Verificar que el archivo PFX sea válido
openssl pkcs12 -info -in certificado.pfx -noout

# 2. Reconvertir PFX a JKS
.\scripts\convert-pfx-to-jks.ps1 `
    -PfxPath "certificado.pfx" `
    -PfxPassword "PASSWORD_CORRECTO" `
    -JksPath "keystore/certificado.jks"

# 3. Actualizar application.yml con contraseña correcta
```

---

### 2. `PKIX path building failed`

**Síntoma:**
```
javax.net.ssl.SSLHandshakeException: PKIX path building failed: 
unable to find valid certification path to requested target
```

**Causa:** Java no confía en el certificado SSL de SIFEN

**Solución:**

**Opción A: Importar certificado de SIFEN**
```powershell
# Descargar certificado de SIFEN
.\scripts\import-sifen-cert.ps1 -SifenUrl "sifen-test.set.gov.py"
```

**Opción B: Agregar al cacerts de Java**
```powershell
# Ubicar cacerts de Java
$JAVA_HOME\lib\security\cacerts

# Importar certificado
keytool -import -trustcacerts `
    -alias sifen-test `
    -file sifen-cert.crt `
    -keystore "$env:JAVA_HOME\lib\security\cacerts" `
    -storepass changeit
```

**Opción C: Deshabilitar validación SSL (SOLO para desarrollo)**
```yaml
# application.yml - NO usar en producción
server:
  ssl:
    enabled: false
```

---

### 3. `FileNotFoundException: certificado.pfx`

**Síntoma:**
```
java.io.FileNotFoundException: keystore\certificado.pfx (No se puede encontrar el archivo especificado)
```

**Causa:** Ruta del certificado incorrecta en `application.yml`

**Solución:**
```yaml
# application.yml - Usar ruta absoluta o relativa correcta

# Opción 1: Ruta relativa (desde raíz del proyecto)
sifen:
  certificado_cliente:
    archivo: keystore/certificado.pfx

# Opción 2: Ruta absoluta (Windows)
sifen:
  certificado_cliente:
    archivo: C:/ruta/completa/certificado.pfx

# Opción 3: Variable de entorno
sifen:
  certificado_cliente:
    archivo: ${SIFEN_CERT_PATH:keystore/certificado.pfx}
```

Verificar:
```powershell
# Desde directorio del microservicio
Test-Path "keystore\certificado.pfx"
# Debe devolver: True
```

---

## Errores de Validación SIFEN

### 4. Error 422: Datos inválidos

**Síntoma:**
```json
{
  "codigo": "422",
  "mensaje": "Error de validación en el documento electrónico",
  "detalles": [...]
}
```

**Errores comunes:**

#### 4.1. RUC Inválido
```json
{
  "campo": "gEmis.dRucEm",
  "error": "RUC del emisor no válido"
}
```

**Solución:**
- Verificar que el RUC tenga exactamente 8 dígitos (sin guiones ni DV)
- Validar con algoritmo módulo 11
- Para testing, usar RUCs de prueba: `80089752`, `80016875`

```php
// Laravel - Validar RUC
function validarRUC($ruc) {
    // Implementar algoritmo módulo 11
    // Ver EnviarDocumentoRequest.php
}
```

#### 4.2. Fecha Inválida
```json
{
  "campo": "dFecFirma",
  "error": "Formato de fecha incorrecto"
}
```

**Solución:**
```json
{
  "fechaEmision": "2025-10-26T10:30:00"
}
```

Formato: `YYYY-MM-DDTHH:mm:ss` (ISO 8601)

#### 4.3. Timbrado Vencido
```json
{
  "campo": "gTimb",
  "error": "Timbrado no vigente"
}
```

**Solución:**
```json
{
  "timbrado": {
    "numero": 12557662,
    "fechaInicio": "2021-01-01",
    "fechaFin": "2026-12-31"  // Asegurar que esté vigente
  }
}
```

Verificar:
```php
// Laravel
$fechaInicio = Carbon::parse($timbrado['fechaInicio']);
$fechaFin = Carbon::parse($timbrado['fechaFin']);
$hoy = Carbon::now();

if ($hoy->lt($fechaInicio) || $hoy->gt($fechaFin)) {
    throw new Exception('Timbrado no vigente');
}
```

#### 4.4. Totales no Coinciden
```json
{
  "campo": "dTotGralOpe",
  "error": "Total general no coincide con suma de ítems"
}
```

**Solución:**
```javascript
// Calcular totales correctamente
const calcularTotales = (items) => {
  const subtotal = items.reduce((sum, item) => 
    sum + (item.cantidad * item.precioUnitario), 0);
  
  const descuentos = items.reduce((sum, item) => 
    sum + (item.descuento || 0), 0);
  
  const totalOperacion = subtotal - descuentos;
  
  const totalIVA = items.reduce((sum, item) => 
    sum + item.liquidacionIVA, 0);
  
  return {
    subtotal,
    descuento: descuentos,
    totalOperacion,
    totalIVA,
    totalGeneral: totalOperacion
  };
};
```

---

### 5. Validación contra XSD

**Descargar XSD oficial:**
```powershell
# Desde DNIT
Invoke-WebRequest `
    -Uri "https://www.dnit.gov.py/documents/20123/420592/siRecepDE_v150.xsd" `
    -OutFile "docs/siRecepDE_v150.xsd"
```

**Validar XML generado:**
```powershell
# Opción 1: Usando xmllint (Linux/Mac o Git Bash en Windows)
xmllint --noout --schema docs/siRecepDE_v150.xsd documento.xml

# Opción 2: Herramienta online
# https://www.freeformatter.com/xml-validator-xsd.html
```

**Validar en Java:**
```java
// Método de validación XSD
public boolean validarContraXSD(String xml, String xsdPath) {
    try {
        SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        Schema schema = factory.newSchema(new File(xsdPath));
        Validator validator = schema.newValidator();
        validator.validate(new StreamSource(new StringReader(xml)));
        return true;
    } catch (SAXException | IOException e) {
        log.error("Error de validación XSD: {}", e.getMessage());
        return false;
    }
}
```

---

## Errores de Conexión

### 6. `Connection refused: connect`

**Síntoma:**
```
java.net.ConnectException: Connection refused: connect
```

**Causa:** Microservicio Java no está ejecutándose

**Diagnóstico:**
```powershell
# Verificar si Java está corriendo en puerto 8080
Test-NetConnection -ComputerName localhost -Port 8080

# Ver procesos Java
Get-Process -Name java -ErrorAction SilentlyContinue
```

**Solución:**
```powershell
# Iniciar microservicio
cd sifen-microservice
mvn spring-boot:run

# Verificar logs
tail -f logs/sifen-microservice.log
```

---

### 7. `Connection timeout`

**Síntoma:**
```
java.net.SocketTimeoutException: connect timed out
```

**Causa:** SIFEN no responde en el tiempo configurado

**Solución:**
```yaml
# application.yml - Aumentar timeouts
app:
  sifen:
    timeout_conexion: 60  # Aumentar de 30 a 60 segundos
    timeout_lectura: 120   # Aumentar de 60 a 120 segundos
```

```php
// Laravel - config/services.php
'sifen_microservice' => [
    'timeout' => env('SIFEN_MICROSERVICE_TIMEOUT', 120),
],
```

**Verificar conectividad con SIFEN:**
```powershell
# Testing
Test-NetConnection -ComputerName sifen-test.set.gov.py -Port 443

# Producción
Test-NetConnection -ComputerName sifen.set.gov.py -Port 443
```

---

## Errores de Configuración

### 8. `SifenConfig not initialized`

**Síntoma:**
```
com.roshka.sifen.core.exceptions.SifenException: 
La configuración de Sifen no fue establecida
```

**Causa:** No se llamó a `Sifen.setSifenConfig()` antes de usar la librería

**Solución:**
```java
// SifenDocumentoService.java
@PostConstruct
public void inicializarSifen() {
    SifenConfig config = new SifenConfig(
        SifenConfig.TipoAmbiente.DEV,
        cscId,
        csc,
        SifenConfig.TipoCertificadoCliente.PFX,
        archivoCertificado,
        contrasenaCertificado
    );
    
    Sifen.setSifenConfig(config);
    log.info("SIFEN configurado correctamente");
}
```

---

### 9. Variables de Entorno No Cargadas

**Síntoma:** Application.yml usa valores por defecto en lugar de variables de entorno

**Diagnóstico:**
```powershell
# Ver variables de entorno
Get-ChildItem Env: | Where-Object {$_.Name -like "SIFEN*"}
```

**Solución:**
```powershell
# Establecer variables de entorno (Windows)
[System.Environment]::SetEnvironmentVariable("SIFEN_CERT_PASSWORD", "mi_password", "User")
[System.Environment]::SetEnvironmentVariable("SIFEN_CSC", "mi_csc", "User")

# Reiniciar terminal/IDE para que tome los cambios

# Verificar en Spring Boot
java -jar sifen-microservice.jar --spring.config.location=application.yml
```

**Alternativa: Archivo .env para Spring Boot**
```properties
# sifen-microservice/.env
SIFEN_CERT_PASSWORD=mi_password
SIFEN_CSC=ABCD0000000000000000000000000000
SIFEN_CSC_ID=0001
```

Cargar con:
```powershell
# Usar dotenv-java o Spring Boot DevTools
mvn spring-boot:run
```

---

## Logs y Debugging

### Ver Logs en Tiempo Real

**Laravel:**
```powershell
# Log general
tail -f storage\logs\laravel.log

# Log de SIFEN
tail -f storage\logs\sifen.log

# Filtrar por palabra clave
Get-Content storage\logs\sifen.log -Tail 50 | Select-String "ERROR"
```

**Spring Boot:**
```powershell
# Log del microservicio
tail -f sifen-microservice\logs\sifen-microservice.log

# Ver solo errores
Get-Content sifen-microservice\logs\sifen-microservice.log | Select-String "ERROR"
```

### Habilitar Debug Mode

**Laravel (.env):**
```env
APP_DEBUG=true
LOG_LEVEL=debug
```

**Spring Boot (application.yml):**
```yaml
logging:
  level:
    root: DEBUG
    com.roshka.sifen: TRACE
```

### Inspeccionar XML Generado

```java
// En SifenDocumentoService.java - agregar antes de enviar
String xmlFirmado = de.generarXml();
log.debug("XML generado:\n{}", xmlFirmado);

// Guardar a archivo para inspección
Files.writeString(Paths.get("debug_de.xml"), xmlFirmado);
```

---

## Testing

### Tests Unitarios - Laravel

```php
// tests/Feature/SifenIntegrationTest.php
public function test_enviar_documento_valido()
{
    $data = [
        'tipoDocumento' => 1,
        'establecimiento' => '001',
        // ... datos completos
    ];

    $response = $this->postJson('/api/sifen/enviar', $data);

    $response->assertStatus(200)
             ->assertJsonStructure([
                 'success',
                 'cdc',
                 'estado',
                 'xmlFirmado'
             ]);
}
```

### Tests Unitarios - Java

```java
// src/test/java/com/roshka/sifen/SifenDocumentoServiceTest.java
@SpringBootTest
public class SifenDocumentoServiceTest {

    @Autowired
    private SifenDocumentoService service;

    @Test
    public void testProcesarDocumento() throws Exception {
        DocumentoElectronicoDTO dto = crearDTOPrueba();
        SifenResponseDTO response = service.procesarYEnviarDocumento(dto);
        
        assertNotNull(response.getCdc());
        assertEquals("Aprobado", response.getEstado());
    }
}
```

### Mock de SIFEN para Testing

```java
// Usar WireMock para simular respuestas de SIFEN
@SpringBootTest
@AutoConfigureWireMock(port = 0)
public class SifenMockTest {

    @Test
    public void testConMockSifen() {
        // Configurar mock
        stubFor(post(urlEqualTo("/de/ws/sync/recepcion"))
            .willReturn(aResponse()
                .withStatus(200)
                .withBody(xmlRespuestaSimulada)));
        
        // Ejecutar test
        // ...
    }
}
```

---

## Comandos Útiles

### Verificar Configuración Completa

```powershell
# Script de verificación rápida
function Test-SifenSetup {
    Write-Host "=== Verificación de Setup SIFEN ===" -ForegroundColor Green
    
    # 1. Laravel
    Write-Host "`n1. Laravel API..." -ForegroundColor Cyan
    $response = Invoke-WebRequest -Uri "http://localhost:8000/api/sifen/test" -UseBasicParsing
    Write-Host "  Status: $($response.StatusCode)" -ForegroundColor $(if($response.StatusCode -eq 200){"Green"}else{"Red"})
    
    # 2. Java Microservice
    Write-Host "`n2. Microservicio Java..." -ForegroundColor Cyan
    $response = Invoke-WebRequest -Uri "http://localhost:8080/api/sifen/health" -UseBasicParsing
    Write-Host "  Status: $($response.StatusCode)" -ForegroundColor $(if($response.StatusCode -eq 200){"Green"}else{"Red"})
    
    # 3. Certificado
    Write-Host "`n3. Certificado..." -ForegroundColor Cyan
    if (Test-Path "sifen-microservice\keystore\certificado.jks") {
        Write-Host "  ✓ Certificado encontrado" -ForegroundColor Green
    } else {
        Write-Host "  ✗ Certificado no encontrado" -ForegroundColor Red
    }
    
    # 4. Conectividad SIFEN
    Write-Host "`n4. Conectividad SIFEN..." -ForegroundColor Cyan
    $conn = Test-NetConnection -ComputerName sifen-test.set.gov.py -Port 443 -WarningAction SilentlyContinue
    Write-Host "  Conectividad: $($conn.TcpTestSucceeded)" -ForegroundColor $(if($conn.TcpTestSucceeded){"Green"}else{"Red"})
}

Test-SifenSetup
```

---

## Recursos Adicionales

- **Manual Técnico SIFEN v150**: https://www.dnit.gov.py/documents/20123/420592/Manual+T%C3%A9cnico+Versi%C3%B3n+150.pdf
- **Repositorio rshk-jsifenlib**: https://github.com/roshkadev/rshk-jsifenlib
- **Issues rshk-jsifenlib**: https://github.com/roshkadev/rshk-jsifenlib/issues
- **Portal DNIT**: https://www.dnit.gov.py/

---

**Última actualización**: Octubre 2025  
**Mantenedor**: GitHub Copilot
