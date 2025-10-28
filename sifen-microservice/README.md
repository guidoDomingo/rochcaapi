# SIFEN Microservice - Java Spring Boot

Microservicio Java para integración con SIFEN (Sistema de Facturación Electrónica Nacional de Paraguay) usando `rshk-jsifenlib`.

## 📋 Estado Actual

✅ **Compilación exitosa** - El proyecto compila correctamente con Java 11
✅ **Spring Boot ejecutándose** - Puerto 8081
✅ **Estructura completa** - Controller, Service, DTOs, Mapper creados
⚠️ **Modo simulación** - La integración completa con SIFEN requiere:
  - Certificado digital (.pfx o .jks)
  - CSC y CSC_ID de SIFEN
  - Mapeo completo de campos según Manual Técnico v150

## 🚀 Inicio Rápido

### 1. Configurar JAVA_HOME (PowerShell)

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-11.0.16.101-hotspot"
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
```

### 2. Compilar

```powershell
cd c:\laragon\www\roshkafac\sifen-microservice
mvn clean install
```

### 3. Ejecutar

```powershell
java -jar target\sifen-microservice-1.0.0.jar --server.port=8081
```

## 📡 Endpoints Disponibles

### Health Check
```http
GET http://localhost:8081/api/sifen/health
```

**Respuesta:**
```json
{
  "status": "UP",
  "servicio": "SIFEN Microservice",
  "timestamp": "2025-10-26T23:24:16",
  "version": "1.0.0"
}
```

### Enviar Documento (Simulado)
```http
POST http://localhost:8081/api/sifen/documento
Content-Type: application/json

{
  "tipoDocumento": 1,
  "establecimiento": "001",
  "puntoExpedicion": "001",
  "numeroDocumento": "0000001",
  "fechaEmision": "2024-10-26T10:00:00",
  "tipoEmision": 1,
  "tipoTransaccion": 1,
  "tipoImpuesto": 1,
  "moneda": "PYG",
  "condicionOperacion": 1,
  "emisor": {
    "ruc": "80069563",
    "razonSocial": "EMPRESA DEMO SA",
    "nombreFantasia": "Demo",
    "actividadEconomica": [
      {"codigo": "12345", "descripcion": "Venta de productos"}
    ],
    "direccion": "Calle Principal",
    "numeroCasa": "123",
    "departamento": 11,
    "distrito": 143,
    "ciudad": 3344,
    "pais": "PRY",
    "telefono": "021123456",
    "email": "contacto@demo.com"
  },
  "receptor": {
    "tipoContribuyente": 1,
    "tipoDocumento": 1,
    "numeroDocumento": "12345678",
    "razonSocial": "CLIENTE SA",
    "direccion": "Av. Ejemplo",
    "numeroCasa": "456",
    "departamento": 11,
    "distrito": 143,
    "ciudad": 3344,
    "pais": "PRY",
    "telefono": "021654321",
    "email": "cliente@ejemplo.com"
  },
  "items": [
    {
      "codigo": "PROD001",
      "descripcion": "Producto Demo",
      "cantidad": 1.0,
      "unidadMedida": "UNI",
      "precioUnitario": 100000.0,
      "descuento": 0.0,
      "tasaIVA": 10,
      "baseGravada": 90909.09,
      "liquidacionIVA": 9090.91
    }
  ],
  "totales": {
    "subtotal": 100000.0,
    "descuento": 0.0,
    "totalOperacion": 100000.0,
    "totalIVA": 9090.91,
    "totalGeneral": 100000.0
  },
  "timbrado": {
    "numero": 12345678,
    "fechaInicio": "2024-01-01",
    "fechaFin": "2024-12-31"
  }
}
```

**Respuesta Simulada:**
```json
{
  "success": true,
  "cdc": "01800695631001001000000012024102600000000011234567890",
  "estado": "Aprobado (Simulado)",
  "mensaje": "Documento procesado correctamente en modo simulación",
  "numeroProtocolo": "PROTO-1730074456789",
  "fechaRecepcion": "2025-10-26T23:24:16",
  "xmlFirmado": "",
  "qrCode": "https://ekuatia.set.gov.py/consultas/qr?nro=01800695631001001000000012024102600000000011234567890",
  "timestamp": "2025-10-26T23:24:16"
}
```

### Consultar Documento
```http
GET http://localhost:8081/api/sifen/consulta/{cdc}
```

### Actuator
```http
GET http://localhost:8081/actuator/health
GET http://localhost:8081/actuator/info
GET http://localhost:8081/actuator/metrics
```

## 📁 Estructura del Proyecto

```
sifen-microservice/
├── src/main/java/com/roshka/sifen/
│   ├── SifenMicroserviceApplication.java   # Main class
│   ├── controller/
│   │   └── SifenController.java            # REST endpoints
│   ├── service/
│   │   └── SifenDocumentoService.java      # Lógica de negocio
│   ├── dto/
│   │   ├── DocumentoElectronicoDTO.java    # Request DTO
│   │   └── SifenResponseDTO.java           # Response DTO
│   └── mapper/
│       └── DocumentoElectronicoMapper.java # Conversión DTO a rshk-jsifenlib
├── src/main/resources/
│   └── application.yml                     # Configuración
├── pom.xml                                 # Maven dependencies
└── target/
    └── sifen-microservice-1.0.0.jar        # JAR ejecutable
```

## 🔧 Configuración

Editar `src/main/resources/application.yml`:

```yaml
sifen:
  ambiente: DEV  # DEV o PROD
  certificado_cliente:
    tipo: PFX  # PFX o JKS
    archivo: keystore/certificado.pfx
    contrasena: ${SIFEN_CERT_PASSWORD:changeit}
  csc: ${SIFEN_CSC:ABCD0000000000000000000000000000}
  csc_id: ${SIFEN_CSC_ID:0001}
```

### Variables de Entorno

```powershell
$env:SIFEN_CERT_PASSWORD="tu_password"
$env:SIFEN_CSC="tu_csc_de_sifen"
$env:SIFEN_CSC_ID="0001"
```

## 📝 Próximos Pasos para Integración Real

### 1. Implementar Mapper Completo

El archivo `DocumentoElectronicoMapper.java` está simplificado. Necesitas:

- Mapear todos los campos según Manual Técnico SIFEN v150
- Configurar grupos A-F del Documento Electrónico
- Implementar validaciones de negocio

**Referencia:** https://github.com/roshkadev/rshk-jsifenlib

### 2. Configurar Certificado Digital

```powershell
# Copiar certificado a la carpeta keystore
New-Item -Path "keystore" -ItemType Directory -Force
Copy-Item "C:\ruta\al\certificado.pfx" -Destination "keystore\certificado.pfx"

# Actualizar application.yml con la contraseña correcta
```

### 3. Obtener CSC de SIFEN

1. Acceder al portal de SIFEN Testing: https://ekuatia.set.gov.py
2. Solicitar CSC y CSC_ID para ambiente de testing
3. Configurar en variables de entorno

### 4. Descomentar Código de Producción

En `SifenDocumentoService.java`:

```java
@PostConstruct
public void inicializarSifen() {
    // Descomentar el bloque de inicialización real
    SifenConfig config = new SifenConfig(...);
    Sifen.setSifenConfig(config);
}
```

### 5. Probar con SIFEN Testing

Una vez configurado todo:

```powershell
# Ejecutar con perfil de testing
java -jar target\sifen-microservice-1.0.0.jar --spring.profiles.active=test
```

## 🐛 Troubleshooting

### Error: No compiler is provided

**Solución:** Configurar JAVA_HOME correctamente

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-11.0.16.101-hotspot"
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
```

### Puerto 8080 en uso

**Solución:** Usar otro puerto

```powershell
java -jar target\sifen-microservice-1.0.0.jar --server.port=8081
```

### Certificado no encontrado

**Solución:** Verificar ruta en application.yml

```yaml
sifen:
  certificado_cliente:
    archivo: keystore/certificado.pfx  # Ruta relativa desde raíz del proyecto
```

## 📚 Documentación

- **Manual Técnico SIFEN v150:** https://www.dnit.gov.py/web/e-kuatia/documentacion-tecnica
- **rshk-jsifenlib:** https://github.com/roshkadev/rshk-jsifenlib
- **SIFEN Testing:** https://sifen-test.set.gov.py
- **Spring Boot 2.7:** https://docs.spring.io/spring-boot/docs/2.7.18/reference/html/

## 📄 Licencia

Este proyecto es parte de la integración con SIFEN Paraguay.
