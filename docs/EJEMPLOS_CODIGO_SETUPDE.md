# Ejemplos de Código: Implementación Correcta de setupSOAPElements

## 🎯 Ejemplo 1: Documento Electrónico Simple (Factura)

### ✅ Implementación Correcta

```java
// 1. Crear el documento electrónico
DocumentoElectronico de = new DocumentoElectronico();

// 2. Configurar datos del emisor
TgOpeDE gOpeDE = new TgOpeDE();
gOpeDE.setiTipEmi(TiTipEmi.CONTRIBUYENTE_CON_RUC);
gOpeDE.setdDesTipEmi(TiTipEmi.CONTRIBUYENTE_CON_RUC.getDescripcion());
// ... más configuración del emisor
de.setgOpeDE(gOpeDE);

// 3. Configurar timbrado
TgTimb gTimb = new TgTimb();
gTimb.setiTiDE(TTiDE.FACTURA_ELECTRONICA);
gTimb.setdNumTim(12345678);
gTimb.setdEst("001");
gTimb.setdPunExp("001");
gTimb.setdNumDoc(1);
// ... más configuración
de.setgTimb(gTimb);

// 4. Configurar datos generales de operación
TgDatGralOpe gDatGralOpe = new TgDatGralOpe();
gDatGralOpe.setdFeEmiDE(LocalDate.now());
// ... configurar receptor, operación comercial, etc.
de.setgDatGralOpe(gDatGralOpe);

// 5. Crear ítems del documento
List<TgCamItem> items = new ArrayList<>();

// 5.1. Primer ítem - Gravado IVA 10%
TgCamItem item1 = new TgCamItem();
item1.setdCodInt("PROD001");
item1.setdDesProSer("Producto de prueba");
item1.setcUniMed(TcUniMed.UNIDAD);
item1.setdCantProSer(new BigDecimal("10"));

// 5.1.1. Configurar valores del ítem
TgValorItem gValorItem1 = new TgValorItem();
gValorItem1.setdPUniProSer(new BigDecimal("10000"));  // ✅ Precio unitario
// ❌ NO setear dTotBruOpeItem - se calcula automáticamente

// 5.1.2. Configurar IVA del ítem
TgCamIVA gCamIVA1 = new TgCamIVA();
gCamIVA1.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);         // ✅ Afectación
gCamIVA1.setdPropIVA(new BigDecimal("100"));         // ✅ 100% gravado
gCamIVA1.setdTasaIVA(new BigDecimal("10"));          // ✅ IVA 10%
// ❌ NO setear dBasGravIVA - se calcula automáticamente
// ❌ NO setear dLiqIVAItem - se calcula automáticamente

item1.setgValorItem(gValorItem1);
item1.setgCamIVA(gCamIVA1);
items.add(item1);

// 5.2. Segundo ítem - Gravado IVA 5%
TgCamItem item2 = new TgCamItem();
item2.setdCodInt("PROD002");
item2.setdDesProSer("Servicio de prueba");
item2.setcUniMed(TcUniMed.SERVICIO);
item2.setdCantProSer(new BigDecimal("5"));

TgValorItem gValorItem2 = new TgValorItem();
gValorItem2.setdPUniProSer(new BigDecimal("20000"));

TgCamIVA gCamIVA2 = new TgCamIVA();
gCamIVA2.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);
gCamIVA2.setdPropIVA(new BigDecimal("100"));
gCamIVA2.setdTasaIVA(new BigDecimal("5"));           // ✅ IVA 5%

item2.setgValorItem(gValorItem2);
item2.setgCamIVA(gCamIVA2);
items.add(item2);

// 6. Configurar tipo de documento con los ítems
TgDtipDE gDtipDE = new TgDtipDE();
gDtipDE.setgCamItemList(items);
// ... más configuración
de.setgDtipDE(gDtipDE);

// 7. Configurar totales (VACÍO - se calculará automáticamente)
TgTotSub gTotSub = new TgTotSub();
// ❌ NO setear dSub5, dSub10, dTotOpe, etc.
// ✅ Opcionalmente setear comisión:
// gTotSub.setdComi(new BigDecimal("1000"));
de.setgTotSub(gTotSub);

// 8. Generar CDC
String cdc = generarCDC(de);  // Tu método para generar CDC

// 9. ⚠️ CRÍTICO: Establecer el Id ANTES de setupSOAPElements()
de.setId(cdc);

// 10. Serializar a XML con cálculos automáticos
GenerationCtx generationCtx = new GenerationCtx();
SifenConfig sifenConfig = loadSifenConfig();

try {
    SOAPMessage soapMessage = de.setupSOAPElements(generationCtx, 1, sifenConfig);
    
    // 11. Verificar que el XML tiene el atributo Id
    // El documento ahora tiene:
    // - <DE Id="CDC"> con atributo Id marcado
    // - dTotBruOpeItem calculado = 10 × 10000 = 100000
    // - dBasGravIVA calculado = 100000 / 1.1 = 90909
    // - dLiqIVAItem calculado = 100000 / 11 = 9091
    // - dSub10 calculado = 100000
    // - dSub5 calculado = 100000 (5 × 20000)
    // - dTotOpe calculado = 200000
    // - Firma XMLDSig con referencia a #CDC
    
    System.out.println("Documento creado exitosamente con Id: " + cdc);
    
} catch (SOAPException | SifenException e) {
    System.err.println("Error al crear documento: " + e.getMessage());
}
```

---

## 🎯 Ejemplo 2: Ítem con IVA Parcial (Nota Técnica 13)

```java
// Crear ítem con 70% gravado IVA 10% y 30% exento
TgCamItem itemMixto = new TgCamItem();
itemMixto.setdCodInt("PROD_MIXTO");
itemMixto.setdDesProSer("Producto con IVA parcial");
itemMixto.setcUniMed(TcUniMed.UNIDAD);
itemMixto.setdCantProSer(new BigDecimal("1"));

TgValorItem gValorItem = new TgValorItem();
gValorItem.setdPUniProSer(new BigDecimal("100000"));
itemMixto.setgValorItem(gValorItem);

// Configurar IVA parcial
TgCamIVA gCamIVA = new TgCamIVA();
gCamIVA.setiAfecIVA(TiAfecIVA.GRAVADO_PARCIAL);      // ✅ Afectación parcial
gCamIVA.setdPropIVA(new BigDecimal("70"));           // ✅ 70% gravado
gCamIVA.setdTasaIVA(new BigDecimal("10"));           // ✅ IVA 10%
// ❌ NO setear dBasGravIVA, dLiqIVAItem, dBasExe

itemMixto.setgCamIVA(gCamIVA);

// Al llamar setupSOAPElements() con NT13 habilitada:
// - dTotBruOpeItem = 100000
// - dBasGravIVA = 100000 × 0.7 / 1.1 = 63636
// - dLiqIVAItem = 100000 × 0.7 / 11 = 6364
// - dBasExe = [100 × 100000 × (100 - 70)] / [10000 + (10 × 70)] = 28302

GenerationCtx ctx = new GenerationCtx();
ctx.setHabilitarNotaTecnica13(true);  // ✅ Habilitar NT13
```

---

## 🎯 Ejemplo 3: Evento de Cancelación

```java
// 1. Crear evento de cancelación
EventosDE eventosDE = new EventosDE();

TrGesEve trGesEve = new TrGesEve();
trGesEve.setdFecFirma(LocalDateTime.now());

// 2. Configurar tipo de evento
TgGroupTiEvt gGroupTiEvt = new TgGroupTiEvt();

TrGeVeCan rGeVeCan = new TrGeVeCan();
rGeVeCan.setdMotEmi("Factura emitida por error");
// ... más configuración

gGroupTiEvt.setrGeVeCan(rGeVeCan);
trGesEve.setgGroupTiEvt(gGroupTiEvt);

// 3. Generar Id del evento
String idEvento = "EVE_" + UUID.randomUUID().toString();

// 4. ⚠️ CRÍTICO: Establecer el Id ANTES de setupSOAPElements()
trGesEve.setId(idEvento);

// 5. Agregar el evento
List<TrGesEve> eventos = new ArrayList<>();
eventos.add(trGesEve);
eventosDE.setgGroupGesEveList(eventos);

// 6. Serializar el evento
SifenConfig sifenConfig = loadSifenConfig();

try {
    // En el método setupSOAPElements():
    // - Establece <rEve Id="EVE_xxx">
    // - Marca el atributo Id con setIdAttributeNode()
    // - Firma el evento con SignatureHelper.signDocument()
    
    eventosDE.setupSOAPElements(gGroupGesEve, sifenConfig);
    
    System.out.println("Evento creado exitosamente con Id: " + idEvento);
    
} catch (SOAPException | SifenException e) {
    System.err.println("Error al crear evento: " + e.getMessage());
}
```

---

## 🎯 Ejemplo 4: Factura con Múltiples Tasas de IVA

```java
DocumentoElectronico de = new DocumentoElectronico();

// ... configurar emisor, timbrado, datos generales ...

List<TgCamItem> items = new ArrayList<>();

// Ítem 1: Gravado 10%
TgCamItem item1 = createItem(
    "PROD001", 
    "Producto 10%", 
    new BigDecimal("10"), 
    new BigDecimal("10000"),
    TiAfecIVA.GRAVADO_IVA,
    new BigDecimal("100"),
    new BigDecimal("10")
);
items.add(item1);

// Ítem 2: Gravado 5%
TgCamItem item2 = createItem(
    "PROD002", 
    "Producto 5%", 
    new BigDecimal("5"), 
    new BigDecimal("20000"),
    TiAfecIVA.GRAVADO_IVA,
    new BigDecimal("100"),
    new BigDecimal("5")
);
items.add(item2);

// Ítem 3: Exento
TgCamItem item3 = createItem(
    "PROD003", 
    "Producto Exento", 
    new BigDecimal("3"), 
    new BigDecimal("15000"),
    TiAfecIVA.EXENTO,
    new BigDecimal("0"),
    new BigDecimal("0")
);
items.add(item3);

// Ítem 4: Exonerado
TgCamItem item4 = createItem(
    "PROD004", 
    "Producto Exonerado", 
    new BigDecimal("2"), 
    new BigDecimal("25000"),
    TiAfecIVA.EXONERADO,
    new BigDecimal("0"),
    new BigDecimal("0")
);
items.add(item4);

TgDtipDE gDtipDE = new TgDtipDE();
gDtipDE.setgCamItemList(items);
de.setgDtipDE(gDtipDE);

// Totales se calcularán automáticamente:
TgTotSub gTotSub = new TgTotSub();
de.setgTotSub(gTotSub);

String cdc = generarCDC(de);
de.setId(cdc);  // ⚠️ ANTES de setupSOAPElements()

SOAPMessage soapMessage = de.setupSOAPElements(generationCtx, 1, sifenConfig);

// Resultado automático:
// - dSub10 = 100000 (10 × 10000)
// - dSub5 = 100000 (5 × 20000)
// - dSubExe = 45000 (3 × 15000)
// - dSubExo = 50000 (2 × 25000)
// - dTotOpe = 295000
// - dIVA10 = 9091
// - dIVA5 = 4762
// - dTotIVA = 13853
// - dBaseGrav10 = 90909
// - dBaseGrav5 = 95238
// - dTBasGraIVA = 186147
```

**Método auxiliar:**

```java
private TgCamItem createItem(
    String codigo,
    String descripcion,
    BigDecimal cantidad,
    BigDecimal precioUnitario,
    TiAfecIVA afectacionIVA,
    BigDecimal proporcionIVA,
    BigDecimal tasaIVA
) {
    TgCamItem item = new TgCamItem();
    item.setdCodInt(codigo);
    item.setdDesProSer(descripcion);
    item.setcUniMed(TcUniMed.UNIDAD);
    item.setdCantProSer(cantidad);
    
    // Valores
    TgValorItem gValorItem = new TgValorItem();
    gValorItem.setdPUniProSer(precioUnitario);
    
    TgValorRestaItem gValorRestaItem = new TgValorRestaItem();
    // Configurar descuentos, anticipos, etc. si aplica
    gValorItem.setgValorRestaItem(gValorRestaItem);
    
    item.setgValorItem(gValorItem);
    
    // IVA (solo si aplica)
    if (!afectacionIVA.equals(TiAfecIVA.EXENTO) && !afectacionIVA.equals(TiAfecIVA.EXONERADO)) {
        TgCamIVA gCamIVA = new TgCamIVA();
        gCamIVA.setiAfecIVA(afectacionIVA);
        gCamIVA.setdPropIVA(proporcionIVA);
        gCamIVA.setdTasaIVA(tasaIVA);
        item.setgCamIVA(gCamIVA);
    }
    
    return item;
}
```

---

## 🎯 Ejemplo 5: Conversión a Guaraníes (Moneda Extranjera)

```java
DocumentoElectronico de = new DocumentoElectronico();

// ... configurar emisor, timbrado ...

// Configurar operación comercial con moneda extranjera
TgOpeCom gOpeCom = new TgOpeCom();
gOpeCom.setiNatTrans(TiNatTrans.VENTA_MERCADERIAS);
gOpeCom.setiTipTra(TTipTra.VENTA);
gOpeCom.setiTipImp(TTImp.IVA);
gOpeCom.setcMoneOpe(CMondT.USD);                     // ✅ Moneda USD
gOpeCom.setdCondTiCam(TdCondTiCam.CAMBIO_GLOBAL);    // ✅ Cambio global
gOpeCom.setdTiCam(new BigDecimal("7500"));           // ✅ 1 USD = 7500 PYG

TgDatGralOpe gDatGralOpe = new TgDatGralOpe();
gDatGralOpe.setdFeEmiDE(LocalDate.now());
gDatGralOpe.setgOpeCom(gOpeCom);
de.setgDatGralOpe(gDatGralOpe);

// Crear ítem con precio en USD
TgCamItem item = new TgCamItem();
item.setdCodInt("PROD_USD");
item.setdDesProSer("Producto en dólares");
item.setcUniMed(TcUniMed.UNIDAD);
item.setdCantProSer(new BigDecimal("5"));

TgValorItem gValorItem = new TgValorItem();
gValorItem.setdPUniProSer(new BigDecimal("100.00"));  // ✅ Precio en USD

TgCamIVA gCamIVA = new TgCamIVA();
gCamIVA.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);
gCamIVA.setdPropIVA(new BigDecimal("100"));
gCamIVA.setdTasaIVA(new BigDecimal("10"));

item.setgValorItem(gValorItem);
item.setgCamIVA(gCamIVA);

List<TgCamItem> items = new ArrayList<>();
items.add(item);

TgDtipDE gDtipDE = new TgDtipDE();
gDtipDE.setgCamItemList(items);
de.setgDtipDE(gDtipDE);

TgTotSub gTotSub = new TgTotSub();
de.setgTotSub(gTotSub);

String cdc = generarCDC(de);
de.setId(cdc);

SOAPMessage soapMessage = de.setupSOAPElements(generationCtx, 1, sifenConfig);

// Resultado automático:
// - dTotBruOpeItem = 500.00 USD (5 × 100.00)
// - dTotOpe = 500.00 USD
// - dTotGralOpe = 500.00 USD
// - dTotalGs = 3750000 (500.00 × 7500) ← Calculado automáticamente
// - Todos los cálculos de IVA en USD con 2 decimales
```

---

## 🎯 Ejemplo 6: Factura con Descuentos

```java
TgCamItem item = new TgCamItem();
item.setdCodInt("PROD_DESC");
item.setdDesProSer("Producto con descuento");
item.setcUniMed(TcUniMed.UNIDAD);
item.setdCantProSer(new BigDecimal("10"));

TgValorItem gValorItem = new TgValorItem();
gValorItem.setdPUniProSer(new BigDecimal("10000"));

// Configurar descuentos
TgValorRestaItem gValorRestaItem = new TgValorRestaItem();
gValorRestaItem.setdDescItem(new BigDecimal("500"));      // ✅ Descuento por unidad
gValorRestaItem.setdPorcDesIt(new BigDecimal("5"));       // ✅ 5% descuento
// ❌ NO setear dTotOpeItem - se calcula automáticamente

gValorItem.setgValorRestaItem(gValorRestaItem);
item.setgValorItem(gValorItem);

// Configurar IVA
TgCamIVA gCamIVA = new TgCamIVA();
gCamIVA.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);
gCamIVA.setdPropIVA(new BigDecimal("100"));
gCamIVA.setdTasaIVA(new BigDecimal("10"));
item.setgCamIVA(gCamIVA);

// Al serializar:
// - dTotBruOpeItem = 100000 (10 × 10000)
// - dDescItem × cantidad = 5000 (500 × 10)
// - dTotOpeItem = 95000 (100000 - 5000)
// - En gTotSub:
//   - dTotDesc = 5000
//   - dTotOpe = 95000
//   - dPorcDescTotal = (5000 × 100) / (95000 + 5000) = 5.00%
```

---

## ❌ Antipatrón: Lo que NO debes hacer

```java
// ❌ INCORRECTO - Setear campos calculados
TgCamIVA gCamIVA = new TgCamIVA();
gCamIVA.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);
gCamIVA.setdPropIVA(new BigDecimal("100"));
gCamIVA.setdTasaIVA(new BigDecimal("10"));
gCamIVA.setdBasGravIVA(new BigDecimal("90909"));     // ❌ Se sobrescribirá
gCamIVA.setdLiqIVAItem(new BigDecimal("9091"));      // ❌ Se sobrescribirá

// ❌ INCORRECTO - Setear totales
TgTotSub gTotSub = new TgTotSub();
gTotSub.setdSub10(new BigDecimal("100000"));         // ❌ Se reseteará
gTotSub.setdTotOpe(new BigDecimal("100000"));        // ❌ Se reseteará
gTotSub.setdTotIVA(new BigDecimal("9091"));          // ❌ Se reseteará

// ❌ INCORRECTO - No establecer Id antes
DocumentoElectronico de = new DocumentoElectronico();
// ... configurar todo ...
de.setupSOAPElements(...);  // ❌ Sin Id - fallará la firma
de.setId(cdc);              // ❌ Demasiado tarde

// ❌ INCORRECTO - Establecer Id manualmente en XML
SOAPElement DE = rDE.addChildElement("DE");
DE.setAttribute("Id", cdc);
// ❌ Falta: DE.setIdAttributeNode(idAttribute, true);
// El atributo no será reconocido por XMLDSig

// ✅ CORRECTO - Dejar que setupDE() lo haga
de.setId(cdc);
de.setupSOAPElements(...);  // Internamente llama setupDE()
```

---

## 🔍 Debugging: Verificar que el Id está correctamente establecido

```java
// Después de setupSOAPElements(), verificar el XML
SOAPMessage soapMessage = de.setupSOAPElements(generationCtx, 1, sifenConfig);

// Convertir a Document para inspeccionar
Document doc = soapMessage.getSOAPPart().getEnvelope().getOwnerDocument();

// Buscar el elemento DE
NodeList deNodes = doc.getElementsByTagName("DE");
if (deNodes.getLength() > 0) {
    Element deElement = (Element) deNodes.item(0);
    
    // Verificar que tiene el atributo Id
    String id = deElement.getAttribute("Id");
    System.out.println("Id del elemento DE: " + id);
    
    // Verificar que el atributo está marcado como Id (para XMLDSig)
    Attr idAttr = deElement.getAttributeNode("Id");
    boolean isId = deElement.isId();  // Puede no funcionar en todas las implementaciones
    System.out.println("¿Atributo marcado como Id?: " + isId);
    
    // Verificar la firma
    NodeList signatureNodes = doc.getElementsByTagName("Signature");
    if (signatureNodes.getLength() > 0) {
        System.out.println("Firma digital presente: Sí");
        
        // Buscar la referencia
        NodeList referenceNodes = doc.getElementsByTagName("Reference");
        if (referenceNodes.getLength() > 0) {
            Element refElement = (Element) referenceNodes.item(0);
            String uri = refElement.getAttribute("URI");
            System.out.println("URI de referencia: " + uri);
            System.out.println("¿Referencia correcta?: " + uri.equals("#" + id));
        }
    } else {
        System.err.println("¡ADVERTENCIA! No se encontró firma digital");
    }
} else {
    System.err.println("¡ERROR! No se encontró elemento <DE>");
}
```

---

## 📝 Template: Método Completo para Crear Factura

```java
public DocumentoElectronico crearFacturaElectronica(
    DatosEmisor emisor,
    DatosReceptor receptor,
    List<ItemFactura> items,
    DatosComerciales datosComerciales
) throws SifenException {
    
    // 1. Crear documento
    DocumentoElectronico de = new DocumentoElectronico();
    de.setdFecFirma(LocalDateTime.now());
    de.setdSisFact(TiSisFact.FACTURACION_ELECTRONICA);
    
    // 2. Operación DE
    TgOpeDE gOpeDE = new TgOpeDE();
    gOpeDE.setiTipEmi(emisor.getTipoEmisor());
    gOpeDE.setdDesConTrOpe(emisor.getRuc());
    gOpeDE.setdRucEm(emisor.getRuc());
    gOpeDE.setdDVEmi(emisor.getDigitoVerificador());
    gOpeDE.setdNomEmi(emisor.getNombre());
    // ... más configuración
    de.setgOpeDE(gOpeDE);
    
    // 3. Timbrado
    TgTimb gTimb = new TgTimb();
    gTimb.setiTiDE(TTiDE.FACTURA_ELECTRONICA);
    gTimb.setdNumTim(datosComerciales.getNumeroTimbrado());
    gTimb.setdEst(datosComerciales.getEstablecimiento());
    gTimb.setdPunExp(datosComerciales.getPuntoExpedicion());
    gTimb.setdNumDoc(datosComerciales.getNumeroDocumento());
    gTimb.setdFeIniT(datosComerciales.getFechaInicioTimbrado());
    de.setgTimb(gTimb);
    
    // 4. Datos generales de operación
    TgDatGralOpe gDatGralOpe = new TgDatGralOpe();
    gDatGralOpe.setdFeEmiDE(LocalDate.now());
    
    // 4.1. Receptor
    TgDatRec gDatRec = new TgDatRec();
    gDatRec.setiNatRec(receptor.getNaturalezaReceptor());
    gDatRec.setiTiOpe(receptor.getTipoOperacion());
    gDatRec.setcPaisRec(receptor.getPais());
    gDatRec.setiTiContRec(receptor.getTipoContribuyente());
    gDatRec.setdRucRec(receptor.getRuc());
    gDatRec.setdDVRec(receptor.getDigitoVerificador());
    gDatRec.setdNomRec(receptor.getNombre());
    // ... más configuración
    gDatGralOpe.setgDatRec(gDatRec);
    
    // 4.2. Operación comercial
    TgOpeCom gOpeCom = new TgOpeCom();
    gOpeCom.setiTipTra(datosComerciales.getTipoTransaccion());
    gOpeCom.setiTimp(datosComerciales.getTipoImpuesto());
    gOpeCom.setcMoneOpe(datosComerciales.getMoneda());
    gOpeCom.setdCondTiCam(datosComerciales.getCondicionTipoCambio());
    if (datosComerciales.getTipoCambio() != null) {
        gOpeCom.setdTiCam(datosComerciales.getTipoCambio());
    }
    // ... más configuración
    gDatGralOpe.setgOpeCom(gOpeCom);
    
    de.setgDatGralOpe(gDatGralOpe);
    
    // 5. Tipo DE - Items
    TgDtipDE gDtipDE = new TgDtipDE();
    List<TgCamItem> gCamItemList = new ArrayList<>();
    
    for (ItemFactura itemFact : items) {
        TgCamItem gCamItem = new TgCamItem();
        gCamItem.setdCodInt(itemFact.getCodigo());
        gCamItem.setdDesProSer(itemFact.getDescripcion());
        gCamItem.setcUniMed(itemFact.getUnidadMedida());
        gCamItem.setdCantProSer(itemFact.getCantidad());
        
        // 5.1. Valores
        TgValorItem gValorItem = new TgValorItem();
        gValorItem.setdPUniProSer(itemFact.getPrecioUnitario());
        
        // 5.1.1. Valores restantes (descuentos, anticipos)
        TgValorRestaItem gValorRestaItem = new TgValorRestaItem();
        if (itemFact.getDescuentoUnitario() != null) {
            gValorRestaItem.setdDescItem(itemFact.getDescuentoUnitario());
            gValorRestaItem.setdPorcDesIt(itemFact.getPorcentajeDescuento());
        }
        gValorItem.setgValorRestaItem(gValorRestaItem);
        
        gCamItem.setgValorItem(gValorItem);
        
        // 5.2. IVA
        TgCamIVA gCamIVA = new TgCamIVA();
        gCamIVA.setiAfecIVA(itemFact.getAfectacionIVA());
        gCamIVA.setdPropIVA(itemFact.getProporcionIVA());
        gCamIVA.setdTasaIVA(itemFact.getTasaIVA());
        // ❌ NO setear dBasGravIVA ni dLiqIVAItem
        
        gCamItem.setgCamIVA(gCamIVA);
        
        gCamItemList.add(gCamItem);
    }
    
    gDtipDE.setgCamItemList(gCamItemList);
    
    // 5.3. Condición de la operación
    TgCamCond gCamCond = new TgCamCond();
    gCamCond.setiCondOpe(datosComerciales.getCondicionOperacion());
    // ... más configuración
    gDtipDE.setgCamCond(gCamCond);
    
    de.setgDtipDE(gDtipDE);
    
    // 6. Totales (se calculan automáticamente)
    TgTotSub gTotSub = new TgTotSub();
    // ❌ NO setear ningún campo
    de.setgTotSub(gTotSub);
    
    // 7. Generar CDC
    String cdc = CDCGenerator.generar(de);
    
    // 8. ⚠️ CRÍTICO: Establecer Id ANTES de setupSOAPElements()
    de.setId(cdc);
    
    // 9. El documento está listo para serializar
    return de;
}
```

---

**Última actualización:** 27 de octubre de 2025
