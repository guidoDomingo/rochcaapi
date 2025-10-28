# Configuración de Certificado y CSC - SIFEN

## 📋 Información del Contribuyente

- **Nombre:** GALEANO RAMON ANTONIO
- **RUC:** 3518733-6
- **Estado:** Facturador Electrónico Habilitado

## 🔐 Certificados Disponibles

Tienes dos archivos descargados:
1. **FIT_58952** - Intercambio de información personal
2. **firma_certificate** - Certificado de seguridad (Este es el que necesitas)

## 📝 Paso a Paso para Configurar

### 1. Copiar Certificado

**Opción A - Manual (Recomendado):**
1. Abre el Explorador de Windows
2. Busca el archivo `firma_certificate` en tus descargas
3. Cópialo a: `c:\laragon\www\roshkafac\sifen-microservice\keystore\`
4. Renómbralo a: `certificado.pfx`

**Opción B - PowerShell:**
```powershell
# Reemplaza la ruta con donde tienes el archivo descargado
Copy-Item "C:\Users\TU_USUARIO\Downloads\firma_certificate" -Destination "c:\laragon\www\roshkafac\sifen-microservice\keystore\certificado.pfx"
```

### 2. Configurar Variables de Entorno

Edita el archivo `config-env.ps1` y reemplaza `TU_CONTRASEÑA_AQUI` con la contraseña que usaste al descargar el certificado desde el portal de SET.

```powershell
# Abrir con VSCode o Notepad
notepad config-env.ps1
```

Cambia esta línea:
```powershell
$env:SIFEN_CERT_PASSWORD="TU_CONTRASEÑA_AQUI"
```

Por tu contraseña real:
```powershell
$env:SIFEN_CERT_PASSWORD="tu_contraseña_real"
```

### 3. Cargar Variables de Entorno

```powershell
cd c:\laragon\www\roshkafac\sifen-microservice
.\config-env.ps1
```

### 4. Configurar JAVA_HOME

```powershell
$env:JAVA_HOME="C:\Program Files\Microsoft\jdk-11.0.16.101-hotspot"
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
```

### 5. Ejecutar el Microservicio

```powershell
java -jar target\sifen-microservice-1.0.0.jar --server.port=8081
```

## 🧪 Ambiente de Testing (Actual)

**CSC Genéricos para Pruebas:**
- **ID CSC 1:** ABCD0000000000000000000000000000
- **ID CSC 2:** EFGH0000000000000000000000000000

Estos CSC genéricos te permiten realizar pruebas en el ambiente de testing de SIFEN sin consumir tu timbrado de producción.

## 🚀 Ambiente de Producción (Cuando actives)

**Datos de Producción:**
- **Timbrado:** 18376695
- **CSC:** 91C17AB3bD8A1db74537eB519B51DCf7

Para activar producción, edita `config-env.ps1`:
```powershell
$env:SIFEN_AMBIENTE="PROD"
$env:SIFEN_CSC="91C17AB3bD8A1db74537eB519B51DCf7"
```

## ⚠️ Importante

1. **Nunca subas el certificado a Git** - Está en `.gitignore`
2. **Nunca subas las contraseñas** - Usa variables de entorno
3. **Guarda tu CSC de producción** - Es único e irrecuperable
4. **Prueba primero en Testing** - Verifica todo funciona antes de producción

## 📞 Soporte SIFEN

- **Portal:** https://ekuatia.set.gov.py
- **Testing:** https://sifen-test.set.gov.py
- **Documentación:** https://www.dnit.gov.py/web/e-kuatia/documentacion-tecnica

## ✅ Verificación

Para verificar que todo está configurado:

```powershell
# 1. Verificar que el certificado existe
Test-Path "keystore\certificado.pfx"
# Debe retornar: True

# 2. Verificar variables de entorno
echo $env:SIFEN_CSC
echo $env:SIFEN_CERT_PASSWORD

# 3. Verificar que el microservicio arranca
java -jar target\sifen-microservice-1.0.0.jar --server.port=8081
```

Si el microservicio arranca sin errores y ves en los logs:
```
=== Configuración de SIFEN inicializada correctamente ===
```

¡Estás listo para enviar documentos a SIFEN Testing! 🎉
