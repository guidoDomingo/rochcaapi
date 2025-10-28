# Diagrama de Flujo: Proceso de setupSOAPElements y Atributos Id

## 📊 Flujo Principal - Documento Electrónico

```
┌─────────────────────────────────────────────────────────────────┐
│ 1. CREAR OBJETO DocumentoElectronico                           │
│    - Llenar todos los datos                                     │
│    - Agregar ítems (gCamItemList)                               │
│    - Configurar emisor, receptor, etc.                          │
└────────────────────┬────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 2. ⚠️ CRÍTICO: de.setId(cdc)                                    │
│    - Generar o recibir CDC                                      │
│    - Establecer ANTES de setupSOAPElements()                    │
│    - Formato: 01-80016875-7-001-001-00000001-20241027-12345678 │
└────────────────────┬────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 3. de.setupSOAPElements(generationCtx, 1, sifenConfig)         │
└────────────────────┬────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 4. setupDE() - Líneas 271-331                                   │
│                                                                  │
│    SOAPElement DE = rDE.addChildElement("DE");                  │
│    DE.setAttribute("Id", this.getId());  ←─────────┐            │
│    Attr idAttribute = DE.getAttributeNode("Id");   │            │
│    DE.setIdAttributeNode(idAttribute, true); ──────┼────✅ Id   │
│                                                     │   marcado  │
│    └─> gOpeDE.setupSOAPElements(DE, iTiDE)         │            │
│    └─> gTimb.setupSOAPElements(DE)                 │            │
│    └─> gDatGralOpe.setupSOAPElements(DE, iTiDE)    │            │
│    └─> gDtipDE.setupSOAPElements(...)              │            │
│         │                                           │            │
│         └──> Para cada gCamItem:                    │            │
│              gCamItem.setupSOAPElements(...)        │            │
│                │                                    │            │
│                └─> gValorItem.setupSOAPElements()  │            │
│                     │                               │            │
│                     └─> ✅ CALCULA dTotBruOpeItem  │            │
│                                                     │            │
│                └─> gCamIVA.setupSOAPElements()     │            │
│                     │                               │            │
│                     └─> ✅ CALCULA:                │            │
│                         - dBasGravIVA               │            │
│                         - dLiqIVAItem               │            │
│                         - dBasExe (NT13)            │            │
│                                                     │            │
│    └─> gTotSub.setupSOAPElements(...)              │            │
│         │                                           │            │
│         └─> resetValues() ──────────────────────┐  │            │
│         │                                        │  │            │
│         └─> ✅ CALCULA TODOS LOS TOTALES:       │  │            │
│             - dSub5, dSub10, dSubExe, dSubExo    │  │            │
│             - dTotOpe, dTotDesc, dTotGralOpe     │  │            │
│             - dIVA5, dIVA10, dTotIVA              │  │            │
│             - dRedon (redondeo oficial SET)      │  │            │
│             - dTotalGs (conversión a guaraníes)  │  │            │
│                                                  │  │            │
└──────────────────────────────────────────────────┼──┼────────────┘
                     │                             │  │
                     ▼                             │  │
┌─────────────────────────────────────────────────┼──┼────────────┐
│ 5. SignatureHelper.signDocument(                │  │            │
│       sifenConfig,                               │  │            │
│       rDE,                                       │  │            │
│       this.getId()) ◄────────────────────────────┘  │            │
│                                                     │            │
│    - Usa el Id del elemento <DE>                    │            │
│    - Crea la firma XMLDSig                          │            │
│    - Referencia: #CDC                                │            │
└─────────────────────────────────────────────────────┘            │
                     │                                              │
                     ▼                                              │
┌─────────────────────────────────────────────────────────────────┐
│ 6. DOCUMENTO XML FIRMADO COMPLETO                               │
│                                                                  │
│    <rDE>                                                         │
│      <DE Id="CDC"> ◄─────────────────────────────────────────────┘
│        <dDVId>...</dDVId>
│        <gOpeDE>...</gOpeDE>
│        <gDtipDE>
│          <gCamItem>
│            <gValorItem>
│              <dTotBruOpeItem>CALCULADO</dTotBruOpeItem>
│            </gValorItem>
│            <gCamIVA>
│              <dBasGravIVA>CALCULADO</dBasGravIVA>
│              <dLiqIVAItem>CALCULADO</dLiqIVAItem>
│            </gCamIVA>
│          </gCamItem>
│        </gDtipDE>
│        <gTotSub>
│          <dSub5>CALCULADO</dSub5>
│          <dSub10>CALCULADO</dSub10>
│          <dTotOpe>CALCULADO</dTotOpe>
│          <dTotGralOpe>CALCULADO</dTotGralOpe>
│          <dIVA5>CALCULADO</dIVA5>
│          <dIVA10>CALCULADO</dIVA10>
│          <dTotIVA>CALCULADO</dTotIVA>
│        </gTotSub>
│      </DE>
│      <Signature>
│        <SignedInfo>
│          <Reference URI="#CDC">...</Reference>
│        </SignedInfo>
│      </Signature>
│    </rDE>
│
└─────────────────────────────────────────────────────────────────┘
```

---

## 📊 Flujo Alternativo - Eventos de Documentos

```
┌─────────────────────────────────────────────────────────────────┐
│ 1. CREAR OBJETO EventosDE                                       │
│    - Crear TrGesEve                                             │
│    - Configurar tipo de evento (cancelación, etc.)              │
└────────────────────┬────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 2. ⚠️ CRÍTICO: trGesEve.setId(idEvento)                         │
│    - Generar Id del evento                                      │
│    - Establecer ANTES de setupSOAPElements()                    │
└────────────────────┬────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 3. eventosDE.setupSOAPElements(gGroupGesEve, sifenConfig)      │
└────────────────────┬────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 4. TrGesEve.setupSOAPElements() - Líneas 26-41                  │
│                                                                  │
│    SOAPElement rEve = rGesEve.addChildElement("rEve");          │
│    rEve.setAttribute("Id", this.Id);  ←─────────────┐           │
│    Attr idAttribute = rEve.getAttributeNode("Id");  │           │
│    rEve.setIdAttributeNode(idAttribute, true); ─────┼────✅ Id  │
│                                                     │   marcado  │
│    rEve.addChildElement("dFecFirma")...             │            │
│    rEve.addChildElement("dVerFor")...               │            │
│    gGroupTiEvt.setupSOAPElements(rEve);             │            │
│                                                     │            │
└─────────────────────────────────────────────────────┼────────────┘
                     │                                │
                     ▼                                │
┌─────────────────────────────────────────────────────┼────────────┐
│ 5. SignatureHelper.signDocument(                   │            │
│       sifenConfig,                                  │            │
│       rGesEve,                                      │            │
│       this.Id) ◄────────────────────────────────────┘            │
│                                                                  │
│    - Usa el Id del elemento <rEve>                              │
│    - Crea la firma XMLDSig del evento                           │
└─────────────────────────────────────────────────────────────────┘
                     │
                     ▼
┌─────────────────────────────────────────────────────────────────┐
│ 6. EVENTO XML FIRMADO                                           │
│                                                                  │
│    <rGesEve>                                                    │
│      <rEve Id="ID_EVENTO"> ◄────────────────────────────────────┘
│        <dFecFirma>...</dFecFirma>
│        <gGroupTiEvt>
│          <rGeVeCan>...</rGeVeCan>
│        </gGroupTiEvt>
│      </rEve>
│      <Signature>
│        <SignedInfo>
│          <Reference URI="#ID_EVENTO">...</Reference>
│        </SignedInfo>
│      </Signature>
│    </rGesEve>
│
└─────────────────────────────────────────────────────────────────┘
```

---

## 🔍 Elementos que REQUIEREN atributo Id

```
┌─────────────────────────────────────────────────────────────────┐
│ ELEMENTOS CON setIdAttributeNode()                              │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ✅ <DE Id="CDC">                                                │
│     - Documento Electrónico principal                           │
│     - Archivo: DocumentoElectronico.java línea 285              │
│     - Método: setupDE()                                         │
│     - Requisito: setId(cdc) ANTES de setupSOAPElements()        │
│                                                                  │
│  ✅ <rEve Id="ID_EVENTO">                                        │
│     - Evento de documento electrónico                           │
│     - Archivo: TrGesEve.java línea 34                           │
│     - Método: setupSOAPElements()                               │
│     - Requisito: setId(idEvento) ANTES de setupSOAPElements()   │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

---

## ❌ Elementos que NO requieren atributo Id

```
┌─────────────────────────────────────────────────────────────────┐
│ ELEMENTOS SIN atributo Id                                       │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ❌ <gCamItem>        - Items del documento                      │
│  ❌ <gValorItem>      - Valores de ítems                         │
│  ❌ <gCamIVA>         - IVA de ítems                             │
│  ❌ <gTotSub>         - Totales y subtotales                     │
│  ❌ <gOpeDE>          - Operación del DE                         │
│  ❌ <gTimb>           - Timbrado                                 │
│  ❌ <gDatGralOpe>     - Datos generales de operación             │
│  ❌ <gDtipDE>         - Tipo de DE                               │
│  ❌ <gCamGen>         - Campos generales                         │
│  ❌ Cualquier otro elemento del XML                             │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

---

## ⚙️ Campos Calculados Automáticamente

```
┌─────────────────────────────────────────────────────────────────┐
│ TgValorItem.setupSOAPElements()                                 │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INPUT (debes setear):                                          │
│    ✅ dPUniProSer    - Precio unitario                           │
│    ✅ dTiCamIt       - Tipo de cambio (opcional)                 │
│                                                                  │
│  OUTPUT (calcula automáticamente):                              │
│    ⚙️ dTotBruOpeItem = dPUniProSer × dCantProSer                │
│                      + redondeo según moneda                    │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ TgCamIVA.setupSOAPElements()                                    │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INPUT (debes setear):                                          │
│    ✅ iAfecIVA       - Afectación (1=Gravado, 2=Exo, 3=Exe, 4=Parcial) │
│    ✅ dPropIVA       - Proporción (0-100)                        │
│    ✅ dTasaIVA       - Tasa (5 o 10)                             │
│                                                                  │
│  OUTPUT (calcula automáticamente):                              │
│    ⚙️ dBasGravIVA    - Base gravada                             │
│    ⚙️ dLiqIVAItem    - Liquidación de IVA                       │
│    ⚙️ dBasExe        - Base exenta (si NT13 habilitada)         │
│                                                                  │
│  FÓRMULAS:                                                       │
│    - IVA 10%: dBasGravIVA = total × prop / 1.1                  │
│              dLiqIVAItem = total × prop / 11                    │
│                                                                  │
│    - IVA 5%:  dBasGravIVA = total × prop / 1.05                 │
│              dLiqIVAItem = total × prop / 21                    │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ TgTotSub.setupSOAPElements()                                    │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INPUT (opcional):                                              │
│    ✅ dComi          - Comisión (único campo que puedes setear)  │
│                                                                  │
│  OUTPUT (calcula TODOS automáticamente):                        │
│    ⚙️ dSubExe        - Subtotal exento                          │
│    ⚙️ dSubExo        - Subtotal exonerado                       │
│    ⚙️ dSub5          - Subtotal IVA 5%                          │
│    ⚙️ dSub10         - Subtotal IVA 10%                         │
│    ⚙️ dTotOpe        - Total de operación                       │
│    ⚙️ dTotDesc       - Total descuentos                         │
│    ⚙️ dTotDescGlotem - Total descuentos globales                │
│    ⚙️ dTotAntItem    - Total anticipos por ítem                 │
│    ⚙️ dTotAnt        - Total anticipos                          │
│    ⚙️ dPorcDescTotal - Porcentaje descuento total               │
│    ⚙️ dDescTotal     - Descuento total                          │
│    ⚙️ dAnticipo      - Anticipo                                 │
│    ⚙️ dRedon         - Redondeo (oficial SET)                   │
│    ⚙️ dTotGralOpe    - Total general de operación               │
│    ⚙️ dIVA5          - IVA 5%                                   │
│    ⚙️ dIVA10         - IVA 10%                                  │
│    ⚙️ dLiqTotIVA5    - Liquidación total IVA 5%                 │
│    ⚙️ dLiqTotIVA10   - Liquidación total IVA 10%                │
│    ⚙️ dIVAComi       - IVA de comisión                          │
│    ⚙️ dTotIVA        - Total IVA                                │
│    ⚙️ dBaseGrav5     - Base gravada 5%                          │
│    ⚙️ dBaseGrav10    - Base gravada 10%                         │
│    ⚙️ dTBasGraIVA    - Total base gravada IVA                   │
│    ⚙️ dTotalGs       - Total en guaraníes                       │
│                                                                  │
│  ⚠️ resetValues() se llama al inicio - borra todo!             │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

---

## 🚨 Errores Comunes a Evitar

```
┌─────────────────────────────────────────────────────────────────┐
│ ❌ ERROR 1: No llamar setId() antes de setupSOAPElements()      │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INCORRECTO:                                                    │
│    de.setupSOAPElements(...);  ← Sin Id establecido             │
│    de.setId(cdc);              ← Demasiado tarde                │
│                                                                  │
│  CORRECTO:                                                      │
│    de.setId(cdc);              ← Primero el Id                  │
│    de.setupSOAPElements(...);  ← Luego setupSOAPElements        │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ ❌ ERROR 2: Setear campos calculados manualmente                │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INCORRECTO:                                                    │
│    gCamIVA.setdBasGravIVA(new BigDecimal("10000"));             │
│    gCamIVA.setdLiqIVAItem(new BigDecimal("1000"));              │
│    // ← Se sobrescribirán en setupSOAPElements()                │
│                                                                  │
│  CORRECTO:                                                      │
│    gCamIVA.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);                  │
│    gCamIVA.setdPropIVA(new BigDecimal("100"));                  │
│    gCamIVA.setdTasaIVA(new BigDecimal("10"));                   │
│    // ← Dejar que setupSOAPElements() calcule el resto          │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ ❌ ERROR 3: Setear totales en TgTotSub                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INCORRECTO:                                                    │
│    gTotSub.setdSub10(new BigDecimal("100000"));                 │
│    gTotSub.setdTotOpe(new BigDecimal("100000"));                │
│    gTotSub.setdTotIVA(new BigDecimal("10000"));                 │
│    // ← Se resetearán y recalcularán TODOS                      │
│                                                                  │
│  CORRECTO:                                                      │
│    // No setear nada en gTotSub                                 │
│    // Opcionalmente:                                            │
│    gTotSub.setdComi(new BigDecimal("5000"));  ← Solo este       │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ ❌ ERROR 4: Intentar agregar Id a elementos incorrectos         │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  INCORRECTO:                                                    │
│    gCamItem.setAttribute("Id", "ITEM_001");  ← No necesario     │
│    gTotSub.setAttribute("Id", "TOTAL_001");  ← No necesario     │
│                                                                  │
│  CORRECTO:                                                      │
│    // Solo <DE> y <rEve> necesitan atributo Id                  │
│    // Los demás elementos no requieren Id                       │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

---

## ✅ Checklist de Validación

```
┌─────────────────────────────────────────────────────────────────┐
│ ANTES DE ENVIAR A SIFEN                                         │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  [ ] de.setId(cdc) llamado ANTES de setupSOAPElements()         │
│  [ ] CDC generado correctamente (formato válido)                │
│  [ ] NO seteamos dBasGravIVA ni dLiqIVAItem manualmente         │
│  [ ] NO seteamos dTotBruOpeItem manualmente                     │
│  [ ] NO seteamos ningún campo de TgTotSub (excepto dComi)       │
│  [ ] Certificado digital configurado correctamente              │
│  [ ] Atributo Id existe en <DE> del XML final                   │
│  [ ] Firma XMLDSig presente y válida                            │
│  [ ] Reference URI apunta a #CDC correcto                       │
│  [ ] XML válido contra el XSD de SIFEN                          │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

---

**Última actualización:** 27 de octubre de 2025
