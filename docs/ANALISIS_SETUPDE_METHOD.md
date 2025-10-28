# Análisis del Método `setupDE()` - DocumentoElectronico.java

## Ubicación del Archivo Fuente
**Archivo:** `com/roshka/sifen/core/beans/DocumentoElectronico.java`  
**Librería:** `rshk-jsifenlib-0.2.4-sources.jar`  
**Path completo:** `C:\Users\Guido\.m2\repository\com\roshka\sifen\rshk-jsifenlib\0.2.4\`

---

## 1. CÓDIGO COMPLETO DEL MÉTODO `setupDE()`

### Variante 1: Con CDC recibido (líneas 270-327)
```java
public void setupDE(GenerationCtx generationCtx, SOAPElement parentNode, 
                    SifenConfig sifenConfig, String receivedCDC) 
                    throws SOAPException, SifenException {
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    // Crea el elemento raíz rDE con namespace
    SOAPElement rDE = parentNode.addChildElement(new QName(Constants.SIFEN_NS_URI, "rDE"));
    
    rDE.addNamespaceDeclaration("xsi", "http://www.w3.org/2001/XMLSchema-instance");
    rDE.setAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "xsi:schemaLocation", 
                       Constants.SIFEN_NS_URI_RECEP_DE);
    rDE.addChildElement("dVerFor").setTextContent(SIFEN_CURRENT_VERSION);

    // Obtiene o establece el CDC
    this.obtenerCDC(receivedCDC);

    // Crea el elemento DE con atributo Id
    SOAPElement DE = rDE.addChildElement("DE");
    DE.setAttribute("Id", this.getId());
    
    // **LÍNEA 285: OPERACIÓN CRÍTICA setIdAttributeNode**
    Attr idAttribute = DE.getAttributeNode("Id");
    DE.setIdAttributeNode(idAttribute, true);
    
    // Agrega campos básicos del DE
    DE.addChildElement("dDVId").setTextContent(this.getdDVId());
    DE.addChildElement("dFecFirma").setTextContent(this.getdFecFirma().format(formatter));
    DE.addChildElement("dSisFact").setTextContent(String.valueOf(this.getdSisFact()));

    // Prepara el cuerpo del documento electrónico
    TTiDE iTiDE = this.gTimb.getiTiDE();

    // Llama a setupSOAPElements de todos los grupos obligatorios
    this.gOpeDE.setupSOAPElements(DE, iTiDE);
    this.gTimb.setupSOAPElements(DE);
    this.gDatGralOpe.setupSOAPElements(DE, iTiDE);
    this.gDtipDE.setupSOAPElements(generationCtx, DE, iTiDE, this.gDatGralOpe);

    // gTotSub: solo si NO es iTiDE=7 (Nota de Remisión)
    if (iTiDE.getVal() != 7)
        this.gTotSub.setupSOAPElements(DE, iTiDE, this.getgDtipDE(), 
                                       this.gDatGralOpe.getgOpeCom());

    // gCamGen: solo si existe (campos generales opcionales)
    if (this.gCamGen != null)
        this.gCamGen.setupSOAPElements(DE, iTiDE);

    // gCamDEAsoc: Documentos asociados (según tipo de documento)
    if (iTiDE.getVal() == 4 || iTiDE.getVal() == 5 || iTiDE.getVal() == 6 || 
        ((iTiDE.getVal() == 1 || iTiDE.getVal() == 7 || iTiDE.getVal() == 8) && 
         this.gCamDEAsocList != null)) {
        
        boolean withholdingExists = false; // Retención
        if ((iTiDE.getVal() == 1 || iTiDE.getVal() == 4) && 
            this.gDtipDE.getgCamCond().getgPaConEIniList() != null) {
            for (TgPaConEIni gPaConEIni : this.gDtipDE.getgCamCond().getgPaConEIniList()) {
                if (gPaConEIni.getiTiPago().getVal() == 10) {
                    withholdingExists = true;
                    break;
                }
            }
        }

        // **LÍNEA 317: Llama recursivamente a setupSOAPElements de cada documento asociado**
        for (TgCamDEAsoc gCamDEAsoc : this.gCamDEAsocList) {
            gCamDEAsoc.setupSOAPElements(DE, 
                this.gDatGralOpe.getgOpeCom() != null ? 
                    this.gDatGralOpe.getgOpeCom().getiTipTra() : null, 
                withholdingExists);
        }
    }

    // Firma Digital del XML
    SignedInfo signedInfo = SignatureHelper.signDocument(sifenConfig, rDE, this.getId());

    // Preparación de la URL del QR
    this.enlaceQR = this.generateQRLink(signedInfo, sifenConfig);
    SOAPElement gCamFuFD = rDE.addChildElement("gCamFuFD");
    gCamFuFD.addChildElement("dCarQR").setTextContent(this.enlaceQR);
}
```

### Variante 2: Sin CDC (línea 331-333) - LLAMADA RECURSIVA
```java
// **LÍNEA 332: LLAMADA RECURSIVA**
public void setupDE(GenerationCtx generationCtx, SOAPElement parentNode, 
                    SifenConfig sifenConfig) 
                    throws SOAPException, SifenException {
    this.setupDE(generationCtx, parentNode, sifenConfig, this.obtenerCDC());
}
```

---

## 2. LÍNEA 285: ¿Qué operación hace? ¿Qué nodo DOM manipula?

### Código de la línea 285:
```java
Attr idAttribute = DE.getAttributeNode("Id");
DE.setIdAttributeNode(idAttribute, true);
```

### Operación:
Esta línea **marca el atributo "Id" como un ID de tipo XML** en el DOM. Esto es necesario para:

1. **Firma Digital XML (XMLDSig)**: Permite que el mecanismo de firma digital pueda **referenciar este elemento** usando su atributo Id en el elemento `<Reference URI="#01035187339001002000000112025102713960273350">`.

2. **Validación de integridad**: El proceso de firma necesita:
   - Obtener el elemento por su Id
   - Calcular su digest (hash SHA-256)
   - Incluirlo en la firma digital

### Nodo DOM manipulado:
- **Elemento:** `<DE>` (Documento Electrónico)
- **Atributo:** `Id` con el valor del CDC completo
- **Efecto:** Marca `Id` como atributo de tipo ID en el esquema XML (similar a `xml:id`)

### ¿Por qué falla?
El error `NOT_FOUND_ERR` ocurre porque:
```
org.w3c.dom.DOMException: NOT_FOUND_ERR: Se ha realizado un intento de hacer 
referencia a un nodo en un contexto en el que no existe.
```

**Causa:** El atributo `Id` NO EXISTE en el nodo `DE` cuando se intenta llamar `setIdAttributeNode()`.

**Línea previa (283-284):**
```java
SOAPElement DE = rDE.addChildElement("DE");
DE.setAttribute("Id", this.getId());
```

**Problema:** `this.getId()` está retornando `null` o el atributo no se está creando correctamente en el DOM de SOAP.

---

## 3. LÍNEA 332: ¿Por qué llama recursivamente a `setupDE()`?

### Código:
```java
public void setupDE(GenerationCtx generationCtx, SOAPElement parentNode, 
                    SifenConfig sifenConfig) 
                    throws SOAPException, SifenException {
    this.setupDE(generationCtx, parentNode, sifenConfig, this.obtenerCDC());
}
```

### Razón de la recursión:
**NO es recursión infinita**, es un **patrón de sobrecarga de métodos (method overloading)**:

1. **Método público simplificado** (línea 331): Acepta 3 parámetros
2. **Método privado completo** (línea 270): Acepta 4 parámetros (incluye CDC)

### Flujo:
```
Cliente llama -> setupDE(ctx, node, config)
                      ↓
              Calcula CDC con obtenerCDC()
                      ↓
              Llama a -> setupDE(ctx, node, config, CDC_CALCULADO)
                      ↓
              Ejecuta toda la lógica de construcción del XML
```

### Propósito:
- **Simplicidad API**: El usuario no necesita calcular el CDC manualmente
- **Flexibilidad**: Permite pasar un CDC pre-calculado si es necesario
- **Separación de responsabilidades**: Un método calcula, el otro construye

---

## 4. CONDICIONES ANTES DE `setIdAttributeNode()`

### Verificaciones implícitas (líneas 280-284):

```java
// 1. Obtiene el CDC (puede generar uno nuevo o usar el recibido)
this.obtenerCDC(receivedCDC);

// 2. Crea el elemento DE
SOAPElement DE = rDE.addChildElement("DE");

// 3. Establece el atributo Id con el valor del CDC
DE.setAttribute("Id", this.getId());

// 4. CRÍTICO: Obtiene el nodo de atributo que DEBE existir
Attr idAttribute = DE.getAttributeNode("Id");

// 5. Marca como ID attribute
DE.setIdAttributeNode(idAttribute, true);
```

### Condiciones requeridas:
1. ✅ `this.getId()` debe retornar un valor NO nulo
2. ✅ `this.getId()` debe tener el formato correcto de CDC (43 caracteres)
3. ✅ El elemento `DE` debe estar correctamente creado en el DOM
4. ✅ El atributo `Id` debe existir después de `setAttribute()`
5. ✅ `getAttributeNode("Id")` debe retornar un nodo válido (no null)

### Tu error actual:
```
at com.roshka.sifen.core.beans.DocumentoElectronico.setupDE(DocumentoElectronico.java:285)
```

**Diagnóstico:** El atributo `Id` NO se está creando correctamente, posiblemente porque:
- `this.getId()` retorna `null` → el atributo no se crea
- Hay un problema con el namespace del elemento `DE`
- El elemento `DE` está en un estado inconsistente en el DOM

---

## 5. CAMPOS/GRUPOS OBLIGATORIOS

### Campos raíz obligatorios (DocumentoElectronico):
```java
private String Id;              // CDC completo (43 chars)
private String dDVId;           // Dígito verificador del CDC (1 char)
private LocalDateTime dFecFirma;// Fecha/hora de firma
private short dSisFact;         // Sistema de facturación (1 o 2)
```

### Grupos OBLIGATORIOS (campos con `setupSOAPElements`):

#### 1. **gOpeDE** - Operación del Documento Electrónico
```java
private TgOpeDE gOpeDE;
```
**Campos obligatorios:**
- `iTipEmi` (Tipo de emisión: 1=Normal, 2=Contingencia, etc.)
- `dCodSeg` (Código de seguridad: 9 dígitos aleatorios)

#### 2. **gTimb** - Timbrado
```java
private TgTimb gTimb;
```
**Campos obligatorios:**
- `iTiDE` (Tipo de documento: 1=Factura, 4=Autofactura, 5=NC, 6=ND, 7=Remisión)
- `dNumTim` (Número de timbrado)
- `dEst` (Establecimiento: 001)
- `dPunExp` (Punto de expedición: 002)
- `dNumDoc` (Número de documento: 0000001)
- `dFeIniT` (Fecha inicio vigencia timbrado)

#### 3. **gDatGralOpe** - Datos Generales de la Operación
```java
private TdDatGralOpe gDatGralOpe;
```
**Campos obligatorios:**
- `dFeEmiDE` (Fecha de emisión del DE)
- **gEmis** (Datos del emisor):
  - `dRucEm` (RUC del emisor: 80012345-0)
  - `dDVEmi` (DV del RUC)
  - `dNomEmi` (Nombre del emisor)
  - `iTipCont` (Tipo de contribuyente)
  - `dDirEmi` (Dirección)
  - `dNumCas` (Número de casa)
- **gDatRec** (Datos del receptor):
  - `iNatRec` (Naturaleza del receptor: 1=Contribuyente, 2=No contribuyente)
  - `iTiOpe` (Tipo de operación)
  - `dRucRec` o `dNumIDRec` (según naturaleza)
  - `dNomRec` (Nombre del receptor)
- **gOpeCom** (Operación comercial) - si iTiDE != 7:
  - `iTImp` (Tipo de impuesto)
  - `iMonOpe` (Moneda de operación)
  - `dCondTiCam` (Condición tipo de cambio)

#### 4. **gDtipDE** - Datos específicos del tipo de DE
```java
private TgDtipDE gDtipDE;
```
**Campos obligatorios:**
- **gCamItemList** (Lista de ítems del documento):
  - Mínimo 1 ítem
  - Cada ítem debe tener: código, descripción, cantidad, precio, etc.
- **gCamCond** (Condiciones de la operación):
  - `iCondOpe` (Condición de operación: 1=Contado, 2=Crédito)
  - Si es crédito: `gPagCredList` con cuotas

#### 5. **gTotSub** - Totales del documento (SI iTiDE != 7)
```java
private TgTotSub gTotSub;
```
**Se calcula automáticamente** en `setupSOAPElements()` si no está presente:
- `dSubExe` (Subtotal exento)
- `dSubExo` (Subtotal exonerado)  
- `dSub5` (Subtotal IVA 5%)
- `dSub10` (Subtotal IVA 10%)
- `dTotOpe` (Total de la operación)
- `dTotIVA` (Total IVA)
- `dTotGralOpe` (Total general)

### Grupos OPCIONALES:

#### 6. **gCamGen** - Campos generales adicionales
```java
private TgCamGen gCamGen;  // puede ser null
```
**Uso:** Información adicional de transporte, compras públicas, etc.

#### 7. **gCamDEAsocList** - Documentos asociados
```java
private List<TgCamDEAsoc> gCamDEAsocList;  // puede ser null
```
**Cuándo es obligatorio:**
- iTiDE = 4 (Autofactura)
- iTiDE = 5 (Nota de Crédito)
- iTiDE = 6 (Nota de Débito)
- iTiDE = 1, 7, 8 con retenciones

---

## 6. MÉTODO `obtenerCDC()` - Cálculo del CDC

### Versión sin parámetros (líneas 126-152):
```java
public String obtenerCDC() throws SifenException {
    // Se intenta la generación del CDC
    String CDC;
    try {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMdd");
        CDC = SifenUtil.leftPad(String.valueOf(this.getgTimb().getiTiDE().getVal()), '0', 2) +
                SifenUtil.leftPad(this.getgDatGralOpe().getgEmis().getdRucEm(), '0', 8) +
                this.getgDatGralOpe().getgEmis().getdDVEmi() +
                this.getgTimb().getdEst() +
                this.getgTimb().getdPunExp() +
                this.getgTimb().getdNumDoc() +
                this.getgDatGralOpe().getgEmis().getiTipCont().getVal() +
                this.getgDatGralOpe().getdFeEmiDE().format(formatter) +
                this.getgOpeDE().getiTipEmi().getVal() +
                this.getgOpeDE().getdCodSeg();
    } catch (Exception e) {
        throw SifenExceptionUtil.fieldNotFound(
            "Se produjo un error al generar el CDC. Verificar si todos los campos necesarios están presentes.");
    }

    // Se setean los valores generados
    this.dDVId = SifenUtil.generateDv(CDC);
    this.Id = CDC + this.dDVId;

    return this.Id;
}
```

### Estructura del CDC (43 caracteres):
```
01 03518733 9 001 002 0000001 1 20251027 1 396027335
│  │        │ │   │   │       │ │        │ │
│  │        │ │   │   │       │ │        │ └─ Código de seguridad (9 dígitos)
│  │        │ │   │   │       │ │        └─ Tipo de emisión
│  │        │ │   │   │       │ └─ Fecha emisión (yyyyMMdd)
│  │        │ │   │   │       └─ Tipo contribuyente
│  │        │ │   │   └─ Número de documento (7 dígitos)
│  │        │ │   └─ Punto de expedición (3 dígitos)
│  │        │ │   └─ Establecimiento (3 dígitos)
│  │        │ └─ DV del RUC
│  │        └─ RUC del emisor (8 dígitos)
│  └─ Tipo de DE (2 dígitos)

+ 1 dígito verificador al final = 43 caracteres totales
```

### Versión con CDC recibido (línea 154-157):
```java
public String obtenerCDC(String ReceivedCDC) throws SifenException {
    this.Id = ReceivedCDC;
    return this.Id;
}
```

---

## 7. DIAGNÓSTICO DEL ERROR ACTUAL

### Error:
```
org.w3c.dom.DOMException: NOT_FOUND_ERR: Se ha realizado un intento de hacer 
referencia a un nodo en un contexto en el que no existe.
    at com.roshka.sifen.core.beans.DocumentoElectronico.setupDE(DocumentoElectronico.java:285)
    at com.roshka.sifen.core.beans.DocumentoElectronico.setupDE(DocumentoElectronico.java:332)
```

### Causa raíz:
El método `this.getId()` en la línea 283 está retornando `null`, por lo que:
1. `DE.setAttribute("Id", null)` NO crea el atributo
2. `DE.getAttributeNode("Id")` retorna `null`
3. `DE.setIdAttributeNode(null, true)` lanza `NOT_FOUND_ERR`

### Verificación necesaria:
Antes de llamar a `setupDE()`, asegúrate que:
```java
// Opción 1: Dejar que obtenerCDC() calcule el Id
documentoElectronico.obtenerCDC(); // Esto setea this.Id internamente

// Opción 2: Pasar un CDC válido
String cdcValido = "01035187339001002000000112025102713960273350"; // 43 chars
documentoElectronico.obtenerCDC(cdcValido);

// Luego verificar
String id = documentoElectronico.getId();
System.out.println("Id antes de setupDE: " + id); // NO debe ser null
```

---

## 8. SOLUCIÓN AL ERROR

### En tu mapper `SifenDocumentoMapper.java`:

**ANTES (línea 103):**
```java
// Generar CDC manualmente
String cdc = generarCDC(documento);
// NO se llama a obtenerCDC()
```

**DESPUÉS:**
```java
// Opción A: Dejar que la librería calcule el CDC
documento.obtenerCDC(); // Esto setea Id y dDVId internamente

// Opción B: Si ya tienes el CDC calculado
String cdcCalculado = generarCDC(documento);
documento.obtenerCDC(cdcCalculado); // Esto setea this.Id

// Verificar que Id no es null
if (documento.getId() == null || documento.getId().isEmpty()) {
    throw new RuntimeException("El CDC (Id) no pudo ser generado o está vacío");
}
```

---

## RESUMEN EJECUTIVO

| Aspecto | Detalle |
|---------|---------|
| **Método crítico** | `setupDE()` línea 270-327 |
| **Línea 285** | `setIdAttributeNode()` - Marca el atributo Id como identificador XML para la firma digital |
| **Línea 332** | Sobrecarga del método que calcula el CDC automáticamente |
| **Causa del error** | `this.getId()` retorna `null`, el atributo Id no se crea, `getAttributeNode()` retorna `null` |
| **Solución** | Llamar a `obtenerCDC()` ANTES de `setupSOAPElements()` |
| **Grupos obligatorios** | gOpeDE, gTimb, gDatGralOpe, gDtipDE + gTotSub (si iTiDE≠7) |
| **Grupos opcionales** | gCamGen, gCamDEAsocList (según tipo de documento) |

---

## VERIFICACIÓN DE CAMPOS OBLIGATORIOS

### Checklist antes de enviar:
- [ ] gOpeDE.iTipEmi configurado
- [ ] gOpeDE.dCodSeg generado (9 dígitos)
- [ ] gTimb.iTiDE configurado
- [ ] gTimb.dNumTim, dEst, dPunExp, dNumDoc configurados
- [ ] gDatGralOpe.gEmis completo (RUC, nombre, dirección)
- [ ] gDatGralOpe.gDatRec completo (datos del receptor)
- [ ] gDatGralOpe.gOpeCom configurado (si iTiDE != 7)
- [ ] gDtipDE.gCamItemList tiene al menos 1 ítem
- [ ] gDtipDE.gCamCond configurado (contado/crédito)
- [ ] **CRÍTICO:** `obtenerCDC()` llamado antes de `setupSOAPElements()`
