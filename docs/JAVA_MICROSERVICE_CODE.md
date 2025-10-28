# Archivos Adicionales del Microservicio Java

Este documento contiene el código de los archivos Java restantes del microservicio. Copiar cada clase en su respectivo archivo.

## 1. SifenController.java
**Ruta:** `sifen-microservice/src/main/java/com/roshka/sifen/controller/SifenController.java`

```java
package com.roshka.sifen.controller;

import com.roshka.sifen.dto.DocumentoElectronicoDTO;
import com.roshka.sifen.dto.SifenResponseDTO;
import com.roshka.sifen.service.SifenDocumentoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Controlador REST para operaciones de SIFEN
 * 
 * Expone endpoints para envío y consulta de documentos electrónicos
 */
@Slf4j
@RestController
@RequestMapping("/api/sifen")
@RequiredArgsConstructor
public class SifenController {

    private final SifenDocumentoService sifenDocumentoService;

    /**
     * Endpoint principal: Procesa y envía un Documento Electrónico a SIFEN
     * 
     * Proceso:
     * 1. Recibe JSON con datos del DE
     * 2. Mapea a objetos de rshk-jsifenlib (DocumentoElectronico)
     * 3. Genera XML del DE
     * 4. Firma digitalmente con certificado
     * 5. Envía a SIFEN
     * 6. Retorna CDC y XML firmado
     */
    @PostMapping("/documento")
    public ResponseEntity<SifenResponseDTO> enviarDocumento(
            @Valid @RequestBody DocumentoElectronicoDTO documentoDTO) {
        
        String requestId = "REQ-" + System.currentTimeMillis();
        log.info("[{}] Recibida solicitud de envío de documento electrónico", requestId);
        log.debug("[{}] Datos: tipoDocumento={}, emisor={}, receptor={}", 
                requestId,
                documentoDTO.getTipoDocumento(),
                documentoDTO.getEmisor() != null ? documentoDTO.getEmisor().getRuc() : "N/A",
                documentoDTO.getReceptor() != null ? documentoDTO.getReceptor().getNumeroDocumento() : "N/A");

        try {
            // Procesar y enviar documento a SIFEN
            SifenResponseDTO response = sifenDocumentoService.procesarYEnviarDocumento(documentoDTO);
            
            log.info("[{}] Documento procesado exitosamente. CDC: {}", requestId, response.getCdc());
            
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("[{}] Error al procesar documento: {}", requestId, e.getMessage(), e);
            
            SifenResponseDTO errorResponse = SifenResponseDTO.builder()
                    .success(false)
                    .mensaje("Error al procesar documento: " + e.getMessage())
                    .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME))
                    .build();
            
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(errorResponse);
        }
    }

    /**
     * Consulta un documento electrónico por CDC
     */
    @GetMapping("/consulta/{cdc}")
    public ResponseEntity<Map<String, Object>> consultarDocumento(@PathVariable String cdc) {
        log.info("Consultando documento con CDC: {}", cdc);
        
        try {
            Map<String, Object> resultado = sifenDocumentoService.consultarDocumento(cdc);
            return ResponseEntity.ok(resultado);
        } catch (Exception e) {
            log.error("Error al consultar documento: {}", e.getMessage(), e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("mensaje", "Error al consultar documento: " + e.getMessage());
            
            return ResponseEntity
                    .status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(error);
        }
    }

    /**
     * Health check del microservicio
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("servicio", "SIFEN Microservice");
        health.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME));
        health.put("version", "1.0.0");
        
        return ResponseEntity.ok(health);
    }
}
```

## 2. SifenDocumentoService.java
**Ruta:** `sifen-microservice/src/main/java/com/roshka/sifen/service/SifenDocumentoService.java`

```java
package com.roshka.sifen.service;

import com.roshka.sifen.Sifen;
import com.roshka.sifen.core.SifenConfig;
import com.roshka.sifen.core.beans.DocumentoElectronico;
import com.roshka.sifen.core.beans.response.RespuestaConsultaDE;
import com.roshka.sifen.core.beans.response.RespuestaRecepcionDE;
import com.roshka.sifen.core.exceptions.SifenException;
import com.roshka.sifen.dto.DocumentoElectronicoDTO;
import com.roshka.sifen.dto.SifenResponseDTO;
import com.roshka.sifen.mapper.DocumentoElectronicoMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Servicio principal para operaciones con SIFEN
 * 
 * Utiliza rshk-jsifenlib para:
 * - Mapear DTOs a objetos DocumentoElectronico
 * - Generar XML del DE
 * - Firmar digitalmente
 * - Enviar a SIFEN
 */
@Slf4j
@Service
public class SifenDocumentoService {

    @Value("${sifen.ambiente}")
    private String ambiente;

    @Value("${sifen.certificado_cliente.tipo}")
    private String tipoCertificado;

    @Value("${sifen.certificado_cliente.archivo}")
    private String archivoCertificado;

    @Value("${sifen.certificado_cliente.contrasena}")
    private String contrasenaCertificado;

    @Value("${sifen.csc}")
    private String csc;

    @Value("${sifen.csc_id}")
    private String cscId;

    private final DocumentoElectronicoMapper mapper = new DocumentoElectronicoMapper();

    /**
     * Inicializa la configuración de SIFEN al arrancar el servicio
     */
    @PostConstruct
    public void inicializarSifen() {
        try {
            log.info("=== Inicializando configuración de SIFEN ===");
            log.info("Ambiente: {}", ambiente);
            log.info("Tipo certificado: {}", tipoCertificado);
            log.info("Archivo certificado: {}", archivoCertificado);
            log.info("CSC ID: {}", cscId);

            // Crear configuración de SIFEN
            SifenConfig.TipoAmbiente tipoAmbiente = "PROD".equals(ambiente)
                    ? SifenConfig.TipoAmbiente.PROD
                    : SifenConfig.TipoAmbiente.DEV;

            SifenConfig.TipoCertificadoCliente tipoCert = "JKS".equals(tipoCertificado)
                    ? SifenConfig.TipoCertificadoCliente.JKS
                    : SifenConfig.TipoCertificadoCliente.PFX;

            SifenConfig config = new SifenConfig(
                    tipoAmbiente,
                    cscId,
                    csc,
                    tipoCert,
                    archivoCertificado,
                    contrasenaCertificado
            );

            // Establecer configuración global
            Sifen.setSifenConfig(config);

            log.info("=== Configuración de SIFEN inicializada correctamente ===");
            
        } catch (Exception e) {
            log.error("ERROR al inicializar configuración de SIFEN: {}", e.getMessage(), e);
            throw new RuntimeException("No se pudo inicializar SIFEN", e);
        }
    }

    /**
     * Procesa un documento electrónico y lo envía a SIFEN
     */
    public SifenResponseDTO procesarYEnviarDocumento(DocumentoElectronicoDTO dto) throws SifenException {
        log.info("=== Iniciando procesamiento de documento electrónico ===");

        try {
            // 1. Mapear DTO a DocumentoElectronico de rshk-jsifenlib
            log.debug("Mapeando DTO a DocumentoElectronico...");
            DocumentoElectronico de = mapper.toDocumentoElectronico(dto);

            // 2. Obtener CDC
            String cdc = de.obtenerCDC();
            log.info("CDC generado: {}", cdc);

            // 3. Generar XML (rshk-jsifenlib se encarga de firmar automáticamente)
            log.debug("Generando XML del documento...");
            String xmlFirmado = de.generarXml();
            
            // 4. Enviar a SIFEN
            log.info("Enviando documento a SIFEN (ambiente: {})...", ambiente);
            RespuestaRecepcionDE respuesta = Sifen.recepcionDE(de);

            // 5. Procesar respuesta
            log.info("Respuesta de SIFEN recibida");
            log.debug("Detalles respuesta: {}", respuesta.toString());

            String estado = respuesta.getxProtDE() != null && respuesta.getxProtDE().getgResProc() != null
                    ? respuesta.getxProtDE().getgResProc().getdEstRes()
                    : "Desconocido";

            String mensaje = respuesta.getxProtDE() != null && respuesta.getxProtDE().getgResProc() != null
                    ? respuesta.getxProtDE().getgResProc().getdMsgRes()
                    : "Sin mensaje";

            String numeroProtocolo = respuesta.getxProtDE() != null
                    ? respuesta.getxProtDE().getId()
                    : null;

            // 6. Generar enlace QR (si está disponible)
            String qrCode = de.getEnlaceQR();

            // 7. Construir respuesta
            return SifenResponseDTO.builder()
                    .success(true)
                    .cdc(cdc)
                    .estado(estado)
                    .mensaje(mensaje)
                    .numeroProtocolo(numeroProtocolo)
                    .fechaRecepcion(LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME))
                    .xmlFirmado(Base64.getEncoder().encodeToString(xmlFirmado.getBytes()))
                    .qrCode(qrCode)
                    .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME))
                    .build();

        } catch (SifenException e) {
            log.error("Error de SIFEN al procesar documento: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            log.error("Error inesperado al procesar documento: {}", e.getMessage(), e);
            throw new SifenException("Error al procesar documento: " + e.getMessage());
        }
    }

    /**
     * Consulta un documento electrónico por CDC
     */
    public Map<String, Object> consultarDocumento(String cdc) throws SifenException {
        log.info("Consultando documento con CDC: {}", cdc);

        try {
            RespuestaConsultaDE respuesta = Sifen.consultaDE(cdc);

            Map<String, Object> resultado = new HashMap<>();
            resultado.put("success", true);
            resultado.put("cdc", cdc);
            resultado.put("respuesta", respuesta.toString());

            return resultado;

        } catch (SifenException e) {
            log.error("Error al consultar documento: {}", e.getMessage(), e);
            throw e;
        }
    }
}
```

## 3. DocumentoElectronicoDTO.java
**Ruta:** `sifen-microservice/src/main/java/com/roshka/sifen/dto/DocumentoElectronicoDTO.java`

```java
package com.roshka.sifen.dto;

import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * DTO para recibir datos del documento electrónico desde Laravel
 */
@Data
public class DocumentoElectronicoDTO {
    private Integer tipoDocumento;
    private String establecimiento;
    private String puntoExpedicion;
    private String numeroDocumento;
    private String fechaEmision;
    private Integer tipoEmision;
    private Integer tipoTransaccion;
    private Integer tipoImpuesto;
    private String moneda;
    private Integer condicionOperacion;

    private EmisorDTO emisor;
    private ReceptorDTO receptor;
    private List<ItemDTO> items;
    private TotalesDTO totales;
    private TimbradoDTO timbrado;
    private CondicionPagoDTO condicionPago;
    private Map<String, Object> metadata;

    @Data
    public static class EmisorDTO {
        private String ruc;
        private String razonSocial;
        private String nombreFantasia;
        private List<ActividadEconomicaDTO> actividadEconomica;
        private String direccion;
        private String numeroCasa;
        private Integer departamento;
        private Integer distrito;
        private Integer ciudad;
        private String pais;
        private String telefono;
        private String email;
    }

    @Data
    public static class ActividadEconomicaDTO {
        private String codigo;
        private String descripcion;
    }

    @Data
    public static class ReceptorDTO {
        private Integer tipoContribuyente;
        private Integer tipoDocumento;
        private String numeroDocumento;
        private String razonSocial;
        private String direccion;
        private String numeroCasa;
        private Integer departamento;
        private Integer distrito;
        private Integer ciudad;
        private String pais;
        private String telefono;
        private String email;
    }

    @Data
    public static class ItemDTO {
        private String codigo;
        private String descripcion;
        private Double cantidad;
        private String unidadMedida;
        private Double precioUnitario;
        private Double descuento;
        private Integer tasaIVA;
        private Double baseGravada;
        private Double liquidacionIVA;
        private String observacion;
    }

    @Data
    public static class TotalesDTO {
        private Double subtotal;
        private Double descuento;
        private Double totalOperacion;
        private Double totalIVA;
        private Double totalGeneral;
    }

    @Data
    public static class TimbradoDTO {
        private Integer numero;
        private String fechaInicio;
        private String fechaFin;
    }

    @Data
    public static class CondicionPagoDTO {
        private Integer tipo;
        private String descripcion;
        private String plazo;
    }
}
```

## 4. SifenResponseDTO.java
**Ruta:** `sifen-microservice/src/main/java/com/roshka/sifen/dto/SifenResponseDTO.java`

```java
package com.roshka.sifen.dto;

import lombok.Builder;
import lombok.Data;

/**
 * DTO de respuesta del microservicio SIFEN
 */
@Data
@Builder
public class SifenResponseDTO {
    private Boolean success;
    private String cdc;
    private String estado;
    private String mensaje;
    private String numeroProtocolo;
    private String fechaRecepcion;
    private String xmlFirmado;
    private String qrCode;
    private String timestamp;
    private Object detalles;
}
```

## 5. DocumentoElectronicoMapper.java
**Ruta:** `sifen-microservice/src/main/java/com/roshka/sifen/mapper/DocumentoElectronicoMapper.java`

```java
package com.roshka.sifen.mapper;

import com.roshka.sifen.core.beans.DocumentoElectronico;
import com.roshka.sifen.core.fields.request.de.*;
import com.roshka.sifen.core.types.*;
import com.roshka.sifen.dto.DocumentoElectronicoDTO;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Mapper para convertir DTOs a objetos de rshk-jsifenlib
 */
@Slf4j
public class DocumentoElectronicoMapper {

    /**
     * Convierte DocumentoElectronicoDTO a DocumentoElectronico de rshk-jsifenlib
     */
    public DocumentoElectronico toDocumentoElectronico(DocumentoElectronicoDTO dto) {
        log.debug("Mapeando DocumentoElectronicoDTO a DocumentoElectronico");

        DocumentoElectronico de = new DocumentoElectronico();

        // Grupo A: Campos inherentes al DE
        de.setdFecFirma(LocalDateTime.parse(dto.getFechaEmision(), DateTimeFormatter.ISO_DATE_TIME));
        de.setdSisFact((short) 1); // 1 = Sistema propio

        // Grupo B: Operación del DE
        TgOpeDE gOpeDE = new TgOpeDE();
        gOpeDE.setiTipEmi(TTipEmi.valueOf(dto.getTipoEmision()));
        de.setgOpeDE(gOpeDE);

        // Grupo C: Timbrado
        TgTimb gTimb = new TgTimb();
        gTimb.setiTiDE(TTiDE.valueOf(dto.getTipoDocumento()));
        gTimb.setdNumTim(dto.getTimbrado().getNumero());
        gTimb.setdEst(dto.getEstablecimiento());
        gTimb.setdPunExp(dto.getPuntoExpedicion());
        gTimb.setdNumDoc(dto.getNumeroDocumento());
        gTimb.setdFeIniT(LocalDate.parse(dto.getTimbrado().getFechaInicio()));
        de.setgTimb(gTimb);

        // Grupo D: Datos generales - Emisor y Receptor
        TgDatGralOpe gDatGralOpe = mapearDatosGenerales(dto);
        de.setgDatGralOpe(gDatGralOpe);

        // Grupo E: Ítems
        TgDtipDE gDtipDE = mapearItems(dto);
        de.setgDtipDE(gDtipDE);

        // Grupo F: Totales
        TgTotSub gTotSub = mapearTotales(dto);
        de.setgTotSub(gTotSub);

        return de;
    }

    private TgDatGralOpe mapearDatosGenerales(DocumentoElectronicoDTO dto) {
        TgDatGralOpe gDatGralOpe = new TgDatGralOpe();
        
        LocalDateTime fechaEmision = LocalDateTime.parse(dto.getFechaEmision(), DateTimeFormatter.ISO_DATE_TIME);
        gDatGralOpe.setdFeEmiDE(fechaEmision.toLocalDate());

        // Emisor
        TgEmis gEmis = new TgEmis();
        gEmis.setdRucEm(dto.getEmisor().getRuc());
        gEmis.setdDVEmi(calcularDigitoVerificador(dto.getEmisor().getRuc()));
        gEmis.setiTipCont(TiTipCont.PERSONA_JURIDICA);
        gEmis.setcTipReg(TcTipReg.GENERAL);
        gEmis.setdNomEmi(dto.getEmisor().getRazonSocial());
        gEmis.setdNomFanEmi(dto.getEmisor().getNombreFantasia());
        gEmis.setdDirEmi(dto.getEmisor().getDireccion());
        gEmis.setdNumCas(dto.getEmisor().getNumeroCasa());
        gEmis.setcDepEmi(dto.getEmisor().getDepartamento());
        gEmis.setcDisEmi(dto.getEmisor().getDistrito());
        gEmis.setcCiuEmi(dto.getEmisor().getCiudad());
        gEmis.setdTelEmi(dto.getEmisor().getTelefono());
        gEmis.setdEmailE(dto.getEmisor().getEmail());

        // Actividades económicas
        List<TgActEco> actEcoList = new ArrayList<>();
        for (DocumentoElectronicoDTO.ActividadEconomicaDTO actDTO : dto.getEmisor().getActividadEconomica()) {
            TgActEco actEco = new TgActEco();
            actEco.setcActEco(actDTO.getCodigo());
            actEco.setdDesActEco(actDTO.getDescripcion());
            actEcoList.add(actEco);
        }
        gEmis.setgActEcoList(actEcoList);
        gDatGralOpe.setgEmis(gEmis);

        // Receptor
        TgDatRec gDatRec = new TgDatRec();
        gDatRec.setiNatRec(dto.getReceptor().getTipoContribuyente() == 1 
                ? TiNatRec.CONTRIBUYENTE : TiNatRec.NO_CONTRIBUYENTE);
        gDatRec.setiTiOpe(TiTiOpe.valueOf(dto.getTipoTransaccion()));
        gDatRec.setcPaisRec(PaisType.valueOf(dto.getReceptor().getPais()));
        gDatRec.setiTipIDRec(TiTipDocRec.valueOf(dto.getReceptor().getTipoDocumento()));
        gDatRec.setdNumIDRec(dto.getReceptor().getNumeroDocumento());
        gDatRec.setdNomRec(dto.getReceptor().getRazonSocial());
        gDatRec.setdDirRec(dto.getReceptor().getDireccion());
        gDatRec.setdNumCasRec(dto.getReceptor().getNumeroCasa());
        gDatRec.setdTelRec(dto.getReceptor().getTelefono());
        gDatRec.setdEmailRec(dto.getReceptor().getEmail());

        gDatGralOpe.setgDatRec(gDatRec);

        return gDatGralOpe;
    }

    private TgDtipDE mapearItems(DocumentoElectronicoDTO dto) {
        TgDtipDE gDtipDE = new TgDtipDE();

        List<TgCamItem> itemsList = new ArrayList<>();

        for (DocumentoElectronicoDTO.ItemDTO itemDTO : dto.getItems()) {
            TgCamItem item = new TgCamItem();
            item.setdCodInt(itemDTO.getCodigo());
            item.setdDesProSer(itemDTO.getDescripcion());
            item.setdCantProSer(BigDecimal.valueOf(itemDTO.getCantidad()));
            item.setcUniMed(TcUniMed.valueOf(itemDTO.getUnidadMedida()));
            item.setdPUniProSer(BigDecimal.valueOf(itemDTO.getPrecioUnitario()));
            
            if (itemDTO.getDescuento() != null && itemDTO.getDescuento() > 0) {
                item.setdDescItem(BigDecimal.valueOf(itemDTO.getDescuento()));
            }

            item.setiAfecIVA(TiAfecIVA.GRAVADO_IVA);
            item.setdTasaIVA(BigDecimal.valueOf(itemDTO.getTasaIVA()));
            item.setdBasGravIVA(BigDecimal.valueOf(itemDTO.getBaseGravada()));
            item.setdLiqIVAItem(BigDecimal.valueOf(itemDTO.getLiquidacionIVA()));

            itemsList.add(item);
        }

        gDtipDE.setgCamItemList(itemsList);

        // Condición de pago
        TgCamCond gCamCond = new TgCamCond();
        gCamCond.setiCondOpe(TiCondOpe.valueOf(dto.getCondicionOperacion()));
        gDtipDE.setgCamCond(gCamCond);

        return gDtipDE;
    }

    private TgTotSub mapearTotales(DocumentoElectronicoDTO dto) {
        TgTotSub gTotSub = new TgTotSub();
        gTotSub.setdSubExe(BigDecimal.ZERO);
        gTotSub.setdSubExo(BigDecimal.ZERO);
        gTotSub.setdSub5(BigDecimal.ZERO);
        gTotSub.setdSub10(BigDecimal.valueOf(dto.getTotales().getTotalOperacion()));
        gTotSub.setdTotOpe(BigDecimal.valueOf(dto.getTotales().getTotalOperacion()));
        gTotSub.setdTotGralOpe(BigDecimal.valueOf(dto.getTotales().getTotalGeneral()));
        gTotSub.setdTotIVA(BigDecimal.valueOf(dto.getTotales().getTotalIVA()));
        gTotSub.setcMoneOpe(TMoneOpe.valueOf(dto.getMoneda()));
        gTotSub.setdCondTiCam(BigDecimal.ONE);
        return gTotSub;
    }

    private int calcularDigitoVerificador(String ruc) {
        // Implementación simplificada del cálculo de DV
        // Para producción, usar el algoritmo oficial
        int basemax = 11;
        int[] k = {2, 3, 4, 5, 6, 7, 2, 3, 4, 5, 6, 7};
        int total = 0;

        String rucPadded = String.format("%8s", ruc).replace(' ', '0');

        for (int i = 0; i < rucPadded.length(); i++) {
            total += Integer.parseInt(String.valueOf(rucPadded.charAt(i))) * k[i];
        }

        int resto = total % basemax;
        return resto > 1 ? basemax - resto : 0;
    }
}
```

---

## Instrucciones de Compilación

### 1. Compilar el proyecto
```powershell
cd c:\laragon\www\roshkafac\sifen-microservice
mvn clean install
```

### 2. Ejecutar el microservicio
```powershell
mvn spring-boot:run
```

### 3. Ejecutar con perfil específico
```powershell
# Desarrollo
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Testing
mvn spring-boot:run -Dspring-boot.run.profiles=test

# Producción
mvn spring-boot:run -Dspring-boot.run.profiles=prod
```

### 4. Generar JAR ejecutable
```powershell
mvn clean package
java -jar target/sifen-microservice-1.0.0.jar
```
