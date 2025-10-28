# Análisis Completo: Atributos Id en la Librería rshk-jsifenlib v0.2.4

## 📋 Resumen Ejecutivo

**Hallazgo Crítico:** La librería rshk-jsifenlib utiliza `setIdAttributeNode()` en **DOS lugares distintos**:

1. ✅ **DocumentoElectronico.java** - Elemento `<DE>` (ya lo estamos manejando)
2. ⚠️ **TrGesEve.java** - Elemento `<rEve>` (eventos de documentos electrónicos)

---

## 🔍 Detalles de Implementación

### 1. Documento Electrónico Principal (`<DE>`)

**Archivo:** `com/roshka/sifen/core/beans/DocumentoElectronico.java`

**Método:** `setupDE(GenerationCtx, SOAPElement, SifenConfig, String)`

**Líneas relevantes:** 271-285

```java
public void setupDE(GenerationCtx generationCtx, SOAPElement parentNode, SifenConfig sifenConfig, String receivedCDC) throws SOAPException, SifenException {
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    SOAPElement rDE = parentNode.addChildElement(new QName(Constants.SIFEN_NS_URI, "rDE"));

    rDE.addNamespaceDeclaration("xsi", "http://www.w3.org/2001/XMLSchema-instance");
    rDE.setAttributeNS("http://www.w3.org/2001/XMLSchema-instance", "xsi:schemaLocation", Constants.SIFEN_NS_URI_RECEP_DE);
    rDE.addChildElement("dVerFor").setTextContent(SIFEN_CURRENT_VERSION);

    this.obtenerCDC(receivedCDC);

    SOAPElement DE = rDE.addChildElement("DE");
    DE.setAttribute("Id", this.getId());  // ⬅️ Establecer atributo Id
    Attr idAttribute = DE.getAttributeNode("Id");
    DE.setIdAttributeNode(idAttribute, true);  // ⬅️ CRÍTICO: Marcar como atributo Id para XMLDSig

    DE.addChildElement("dDVId").setTextContent(this.getdDVId());
    DE.addChildElement("dFecFirma").setTextContent(this.getdFecFirma().format(formatter));
    // ... continúa con el resto del documento
}
```

**Condiciones necesarias:**
- El CDC debe estar establecido **antes** de llamar a `setupSOAPElements()`
- Se llama desde `DocumentoElectronico.setupSOAPElements()` línea 256
- La firma digital se crea inmediatamente después (línea 322) usando el Id establecido

---

### 2. Eventos de Documentos Electrónicos (`<rEve>`)

**Archivo:** `com/roshka/sifen/core/fields/request/event/TrGesEve.java`

**Método:** `setupSOAPElements(SOAPElement, SifenConfig)`

**Líneas relevantes:** 26-41

```java
public void setupSOAPElements(SOAPElement gGroupGesEve, SifenConfig sifenConfig) throws SOAPException, SifenException {
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    SOAPElement rGesEve = gGroupGesEve.addChildElement("rGesEve");

    SOAPElement rEve = rGesEve.addChildElement("rEve");
    rEve.setAttribute("Id", this.Id);  // ⬅️ Establecer atributo Id
    Attr idAttribute = rEve.getAttributeNode("Id");
    rEve.setIdAttributeNode(idAttribute, true);  // ⬅️ CRÍTICO: Marcar como atributo Id para XMLDSig

    rEve.addChildElement("dFecFirma").setTextContent(this.dFecFirma.format(formatter));
    rEve.addChildElement("dVerFor").setTextContent(SIFEN_CURRENT_VERSION);
    this.gGroupTiEvt.setupSOAPElements(rEve);

    // Firma Digital del Evento
    SignatureHelper.signDocument(sifenConfig, rGesEve, this.Id);  // ⬅️ Firma con el Id
}
```

**Condiciones necesarias:**
- El `Id` debe estar establecido en el objeto `TrGesEve` antes de serializar
- Se usa para firmar eventos como:
  - Cancelación (TrGeVeCan)
  - Inutilización (TrGeVeInu)
  - Notificación de no recepción (TrGeVeNotRec)
  - Conformidad (TrGeVeConf)
  - Disconformidad (TrGeVeDisconf)
  - Desconocimiento (TrGeVeDescon)
  - Transporte (TrGeVeTr)

**Archivo de request:** `com/roshka/sifen/internal/request/ReqRecEventoDe.java`

---

### 3. Validación de Firmas (SignatureHelper)

**Archivo:** `com/roshka/sifen/internal/helpers/SignatureHelper.java`

**Método crítico:** `validateSignature(File)`

**Líneas relevantes:** 140-147

```java
// Get signed element from document
DOMValidateContext valContext = new DOMValidateContext(new X509KeySelector(), signatureNodes.item(0));
NodeList DENodes = document.getElementsByTagName("DE");
if (DENodes.getLength() > 0) {
    valContext.setIdAttributeNS((Element) DENodes.item(0), null, "Id");  // ⬅️ Marca el atributo Id para validación
} else {
    return ValidezFirmaDigital.create(false, "No se encontró el nodo 'DE' en el " +
            "Documento Electrónico.");
}
XMLSignature signature = _xmlSignatureFactory.unmarshalXMLSignature(valContext);
```

**Nota importante:** 
- Al validar firmas, la librería **SOLO** busca el nodo `<DE>`
- NO busca nodos `<rEve>` en la validación
- Esto sugiere que los eventos tienen un proceso de validación diferente

---

## 🔧 Métodos setupSOAPElements - Cálculos Automáticos

### TgCamItem (Items del documento)

**Archivo:** `com/roshka/sifen/core/fields/request/de/TgCamItem.java`

**Método:** `setupSOAPElements(GenerationCtx, SOAPElement, TTiDE, TdDatGralOpe)`

**Cálculos que realiza:**
- Formatea y valida todos los campos del ítem
- **NO calcula** precios ni totales (solo los serializa)
- Delega cálculos de valores a `TgValorItem.setupSOAPElements()`
- Delega cálculos de IVA a `TgCamIVA.setupSOAPElements()`

```java
if (iTiDE.getVal() != 7) {
    this.gValorItem.setupSOAPElements(gCamItem, iTiDE, dCondTiCam, iTImp, this.dCantProSer, cMoneOpe);
}

if (iTImp != null && (iTImp.getVal() == 1 || iTImp.getVal() == 3 || iTImp.getVal() == 4 || iTImp.getVal() == 5) && iTiDE.getVal() != 4 && iTiDE.getVal() != 7)
    this.gCamIVA.setupSOAPElements(generationCtx, gCamItem, cMoneOpe, this.gValorItem.getgValorRestaItem().getdTotOpeItem());
```

---

### TgValorItem (Valores del ítem)

**Archivo:** `com/roshka/sifen/core/fields/request/de/TgValorItem.java`

**Método:** `setupSOAPElements(SOAPElement, TTiDE, TdCondTiCam, TTImp, BigDecimal, CMondT)`

**Cálculos que realiza:**
```java
// ✅ CALCULA: Total bruto de la operación del ítem
this.dTotBruOpeItem = this.dPUniProSer.multiply(dCantProSer);

// ✅ APLICA REDONDEO: Según la moneda (0 decimales para PYG, 2 para otras)
int scale = cMoneOpe.name().equals("PYG") ? 0 : 2;
this.dTotBruOpeItem = this.dTotBruOpeItem.setScale(scale, RoundingMode.HALF_UP);
```

**Delegación:**
- Delega cálculos de descuentos y total neto a `TgValorRestaItem.setupSOAPElements()`

---

### TgCamIVA (IVA del ítem)

**Archivo:** `com/roshka/sifen/core/fields/request/de/TgCamIVA.java`

**Método:** `setupSOAPElements(GenerationCtx, SOAPElement, CMondT, BigDecimal)`

**Cálculos que realiza:**

```java
// ✅ CALCULA: Base gravada y liquidación de IVA según la tasa

BigDecimal hundred = BigDecimal.valueOf(100);
BigDecimal propIVA = this.dPropIVA.divide(hundred, scale, RoundingMode.HALF_UP);

if (this.iAfecIVA.getVal() == 1 || this.iAfecIVA.getVal() == 4) {
    if (this.dTasaIVA.equals(BigDecimal.valueOf(10))) {
        // IVA 10%
        this.dBasGravIVA = dTotOpeItem.multiply(propIVA).divide(BigDecimal.valueOf(1.1), scale, RoundingMode.HALF_UP);
        this.dLiqIVAItem = dTotOpeItem.multiply(propIVA).divide(BigDecimal.valueOf(11), scale, RoundingMode.HALF_UP);
    } else if (this.dTasaIVA.equals(BigDecimal.valueOf(5))) {
        // IVA 5%
        this.dBasGravIVA = dTotOpeItem.multiply(propIVA).divide(BigDecimal.valueOf(1.05), scale, RoundingMode.HALF_UP);
        this.dLiqIVAItem = dTotOpeItem.multiply(propIVA).divide(BigDecimal.valueOf(21), scale, RoundingMode.HALF_UP);
    }
} else {
    // Exento o no gravado
    this.dBasGravIVA = BigDecimal.ZERO;
    this.dLiqIVAItem = BigDecimal.ZERO;
}

// ✅ Nota Técnica 13: Calcula base exenta para ítems mixtos
if (generationCtx.isHabilitarNotaTecnica13()) {
    if (this.iAfecIVA.getVal() == 4) {
        // E737 = [100 * EA008 * (100 – E733)] / [10000 + (E734 * E733)]
        this.dBasExe = (dTotOpeItem.multiply(hundred.subtract(dPropIVA)).multiply(hundred))
            .divide((this.dTasaIVA.multiply(dPropIVA)).add(BigDecimal.valueOf(10000)), scale, RoundingMode.HALF_UP);
    }
}
```

**Campos que NO debes setear manualmente:**
- ❌ `dBasGravIVA` - Se calcula automáticamente
- ❌ `dLiqIVAItem` - Se calcula automáticamente
- ❌ `dBasExe` - Se calcula automáticamente (si está habilitada NT13)

**Campos que SÍ debes setear:**
- ✅ `iAfecIVA` - Tipo de afectación (1=Gravado IVA, 2=Exonerado, 3=Exento, 4=Gravado Parcial)
- ✅ `dPropIVA` - Proporción de IVA (100 = 100%, 50 = 50%)
- ✅ `dTasaIVA` - Tasa de IVA (10 o 5)

---

### TgTotSub (Totales y subtotales del documento)

**Archivo:** `com/roshka/sifen/core/fields/request/de/TgTotSub.java`

**Método:** `setupSOAPElements(SOAPElement, TTiDE, TgDtipDE, TgOpeCom)`

**⚠️ EXTREMADAMENTE CRÍTICO:** Este método **CALCULA TODO** basándose en los ítems.

**Reinicia todos los valores antes de calcular:**
```java
private void resetValues() {
    dSubExe = BigDecimal.ZERO;
    dSubExo = BigDecimal.ZERO;
    dSub5 = BigDecimal.ZERO;
    dSub10 = BigDecimal.ZERO;
    dTotOpe = BigDecimal.ZERO;
    dTotDesc = BigDecimal.ZERO;
    dTotDescGlotem = BigDecimal.ZERO;
    dTotAntItem = BigDecimal.ZERO;
    dTotAnt = BigDecimal.ZERO;
    dPorcDescTotal = BigDecimal.ZERO;
    dDescTotal = BigDecimal.ZERO;
    dAnticipo = BigDecimal.ZERO;
    dRedon = BigDecimal.ZERO;
    dComi = BigDecimal.ZERO;
    dTotGralOpe = BigDecimal.ZERO;
    dIVA5 = BigDecimal.ZERO;
    dIVA10 = BigDecimal.ZERO;
    dLiqTotIVA5 = BigDecimal.ZERO;
    dLiqTotIVA10 = BigDecimal.ZERO;
    dIVAComi = BigDecimal.ZERO;
    dTotIVA = BigDecimal.ZERO;
    dBaseGrav5 = BigDecimal.ZERO;
    dBaseGrav10 = BigDecimal.ZERO;
    dTBasGraIVA = BigDecimal.ZERO;
    dTotalGs = BigDecimal.ZERO;
}
```

**Cálculos principales:**

1. **Suma de subtotales por tasa de IVA:**
```java
for (TgCamItem gCamItem : gDtipDE.getgCamItemList()) {
    TgCamIVA gCamIVA = gCamItem.getgCamIVA();
    BigDecimal dTotOpeItem = gCamItem.getgValorItem().getgValorRestaItem().getdTotOpeItem();

    if (gCamIVA.getiAfecIVA().getVal() == 1 || gCamIVA.getiAfecIVA().getVal() == 4) {
        if (gCamIVA.getdTasaIVA().equals(BigDecimal.valueOf(10))) {
            this.dSub10 = this.dSub10.add(dTotOpeItem);  // ⬅️ Suma IVA 10%
            this.dIVA10 = this.dIVA10.add(dLiqIVAItem);
            this.dBaseGrav10 = this.dBaseGrav10.add(dBasGravIVA);
        } else if (gCamIVA.getdTasaIVA().equals(BigDecimal.valueOf(5))) {
            this.dSub5 = this.dSub5.add(dTotOpeItem);    // ⬅️ Suma IVA 5%
            this.dIVA5 = this.dIVA5.add(dLiqIVAItem);
            this.dBaseGrav5 = this.dBaseGrav5.add(dBasGravIVA);
        }
    } else if (gCamIVA.getiAfecIVA().getVal() == 2) {
        this.dSubExo = this.dSubExo.add(dTotOpeItem);    // ⬅️ Suma Exonerado
    } else if (gCamIVA.getiAfecIVA().getVal() == 3) {
        this.dSubExe = this.dSubExe.add(dTotOpeItem);    // ⬅️ Suma Exento
    }
}
```

2. **Total de operación:**
```java
if (iTiDE.getVal() != 4 && (iTImp.getVal() == 1 || iTImp.getVal() == 3 || iTImp.getVal() == 4 || iTImp.getVal() == 5)) {
    this.dTotOpe = this.dSub10.add(this.dSub5).add(this.dSubExo).add(this.dSubExe);
}
```

3. **Descuentos totales:**
```java
this.dDescTotal = this.dTotDesc.add(this.dTotDescGlotem);
this.dPorcDescTotal = this.dDescTotal.multiply(BigDecimal.valueOf(100))
    .divide(this.dTotOpe.add(this.dDescTotal), 2, RoundingMode.HALF_UP);
```

4. **Redondeo oficial de la SET:**
```java
this.dRedon = RedondeoUtil.redondeoOficialSET(cMoneOpe, this.dTotOpe);
this.dTotGralOpe = this.dTotOpe.subtract(this.dRedon).add(SifenUtil.coalesce(this.dComi, BigDecimal.ZERO));
this.dRedon = this.dRedon.abs();
```

5. **IVA Total:**
```java
this.dTotIVA = this.dIVA5.add(this.dIVA10).subtract(this.dLiqTotIVA5).subtract(this.dLiqTotIVA10).add(this.dIVAComi);
this.dTBasGraIVA = this.dBaseGrav5.add(this.dBaseGrav10);
```

6. **Total en Guaraníes (si la moneda no es PYG):**
```java
if (!cMoneOpe.name().equals("PYG") && dCondTiCam.getVal() == 1)
    this.dTotalGs = this.dTotGralOpe.multiply(dTiCam);
```

**❌ NUNCA debes setear manualmente estos campos:**
- `dSubExe`, `dSubExo`, `dSub5`, `dSub10`
- `dTotOpe`, `dTotDesc`, `dTotDescGlotem`
- `dTotAntItem`, `dTotAnt`
- `dPorcDescTotal`, `dDescTotal`, `dAnticipo`
- `dRedon`, `dTotGralOpe`
- `dIVA5`, `dIVA10`, `dLiqTotIVA5`, `dLiqTotIVA10`
- `dIVAComi`, `dTotIVA`
- `dBaseGrav5`, `dBaseGrav10`, `dTBasGraIVA`
- `dTotalGs`

**✅ El ÚNICO campo opcional que puedes setear:**
- `dComi` - Valor de la comisión (si aplica)

---

## 🎯 Conclusiones y Recomendaciones

### 1. Atributos Id en XMLDSig

**Elementos que requieren atributo Id:**
- ✅ `<DE>` - Documento Electrónico principal
- ✅ `<rEve>` - Evento de documento electrónico

**Elementos que NO requieren atributo Id:**
- ❌ `<gCamItem>` - Items individuales
- ❌ `<gTotSub>` - Totales y subtotales
- ❌ `<gValorItem>` - Valores de ítems
- ❌ Cualquier otro elemento del documento

### 2. Orden de Operaciones Correcto

Para **Documentos Electrónicos**:
```
1. Crear objeto DocumentoElectronico
2. Setear TODOS los datos (ítems, totales, etc.)
3. ⚠️ CRÍTICO: de.setId(cdc) ← Antes de setupSOAPElements()
4. Llamar a setupSOAPElements()
   └─> Internamente llama a setupDE()
       └─> Establece DE.setAttribute("Id", this.getId())
       └─> Marca con setIdAttributeNode(idAttribute, true)
       └─> Calcula todos los valores automáticos
5. Firma el documento con SignatureHelper.signDocument()
```

Para **Eventos**:
```
1. Crear objeto TrGesEve
2. Setear datos del evento
3. ⚠️ CRÍTICO: trGesEve.setId(idEvento) ← Antes de setupSOAPElements()
4. Llamar a setupSOAPElements()
   └─> Establece rEve.setAttribute("Id", this.Id)
   └─> Marca con setIdAttributeNode(idAttribute, true)
5. Firma el evento con SignatureHelper.signDocument()
```

### 3. Campos Calculados Automáticamente

**NO setear manualmente:**
- TgCamIVA: `dBasGravIVA`, `dLiqIVAItem`, `dBasExe`
- TgValorItem: `dTotBruOpeItem`
- TgTotSub: ¡TODOS los campos excepto `dComi`!

**Consecuencias de setearlos manualmente:**
- Se sobrescribirán durante `setupSOAPElements()`
- Causará inconsistencias si los valores no coinciden
- Puede provocar rechazo por parte de la SET

### 4. Validación de Firmas

- La validación **solo busca el nodo `<DE>`**
- Los eventos (`<rEve>`) probablemente tienen validación separada
- Siempre usar `setIdAttributeNode()` antes de firmar

---

## 📝 Notas Técnicas Adicionales

### Nota Técnica 13 (NT13)

La librería soporta la Nota Técnica 13 para cálculo de base exenta en ítems con IVA parcial:

```java
if (generationCtx.isHabilitarNotaTecnica13()) {
    if (this.iAfecIVA.getVal() == 4) {
        // E737 = [100 * EA008 * (100 – E733)] / [10000 + (E734 * E733)]
        this.dBasExe = (dTotOpeItem.multiply(hundred.subtract(dPropIVA)).multiply(hundred))
            .divide((this.dTasaIVA.multiply(dPropIVA)).add(BigDecimal.valueOf(10000)), scale, RoundingMode.HALF_UP);
    }
}
```

### Redondeo Oficial de la SET

La librería implementa el redondeo oficial:

```java
this.dRedon = RedondeoUtil.redondeoOficialSET(cMoneOpe, this.dTotOpe);
```

- Para PYG: redondea a múltiplos de 50 Gs.
- Para otras monedas: aplica redondeo bancario a 2 decimales

### Escalas de Decimales

```java
int scale = cMoneOpe.name().equals("PYG") ? 0 : 2;
```

- **PYG (Guaraníes):** 0 decimales
- **USD, EUR, etc.:** 2 decimales

---

## ✅ Checklist de Implementación

Para implementar correctamente en tu microservicio:

- [ ] Verificar que `de.setId(cdc)` se llame ANTES de `setupSOAPElements()`
- [ ] NO setear manualmente campos calculados de `TgCamIVA`
- [ ] NO setear manualmente campos de `TgTotSub` (excepto `dComi`)
- [ ] Dejar que `TgValorItem` calcule `dTotBruOpeItem`
- [ ] Asegurar que el CDC esté correctamente formateado
- [ ] Verificar que el certificado esté configurado correctamente
- [ ] Probar la firma digital después de establecer el atributo Id

---

## 📚 Referencias

- Librería: rshk-jsifenlib v0.2.4
- Fuente: `rshk-jsifenlib-0.2.4-sources.jar`
- Ubicación local: `C:\Users\Guido\.m2\repository\com\roshka\sifen\rshk-jsifenlib\0.2.4\`
- Archivos extraídos: `c:\laragon\www\roshkafac\temp-sources\`

---

**Generado:** 27 de octubre de 2025  
**Autor:** Análisis de código fuente de la librería rshk-jsifenlib
