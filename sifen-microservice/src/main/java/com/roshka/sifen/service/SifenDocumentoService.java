package com.roshka.sifen.service;

import com.roshka.sifen.Sifen;
import com.roshka.sifen.core.SifenConfig;
import com.roshka.sifen.core.beans.DocumentoElectronico;
import com.roshka.sifen.core.beans.response.RespuestaConsultaDE;
import com.roshka.sifen.core.beans.response.RespuestaRecepcionDE;
import com.roshka.sifen.dto.DocumentoElectronicoDTO;
import com.roshka.sifen.dto.SifenResponseDTO;
import com.roshka.sifen.mapper.DocumentoElectronicoMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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

            // Crear configuración de SIFEN según documentación oficial
            SifenConfig.TipoAmbiente tipoAmbiente = "PROD".equals(ambiente)
                    ? SifenConfig.TipoAmbiente.PROD
                    : SifenConfig.TipoAmbiente.DEV;

            SifenConfig.TipoCertificadoCliente tipoCert = SifenConfig.TipoCertificadoCliente.PFX;

            SifenConfig config = new SifenConfig(
                    tipoAmbiente,
                    cscId,
                    csc,
                    tipoCert,
                    archivoCertificado,
                    contrasenaCertificado
            );

            // Establecer configuración global de SIFEN
            Sifen.setSifenConfig(config);

            log.info("=== Configuración de SIFEN inicializada correctamente ===");
            
        } catch (Exception e) {
            log.error("ERROR al inicializar configuración de SIFEN: {}", e.getMessage(), e);
            throw new RuntimeException("No se pudo inicializar SIFEN: " + e.getMessage(), e);
        }
    }

    /**
     * Procesa un documento electrónico y lo envía a SIFEN
     */
    public SifenResponseDTO procesarYEnviarDocumento(DocumentoElectronicoDTO dto) {
        log.info("=== Iniciando procesamiento de documento electrónico ===");

        try {
            // 1. Mapear DTO a DocumentoElectronico de rshk-jsifenlib
            log.debug("Mapeando DTO a DocumentoElectronico...");
            DocumentoElectronico de = mapper.toDocumentoElectronico(dto);

            // 2. Obtener CDC - obtenerCDC() YA setea this.Id y this.dDVId internamente
            String cdc = de.obtenerCDC();  // Calcula CDC, setea Id (43 chars) y dDVId (1 char)
            log.info("CDC generado: {}", cdc);
            
            // DEBUG: Verificar estructura antes de enviar
            log.debug("=== Verificando estructura del DocumentoElectronico ===");
            log.debug("getId(): {}", de.getId());
            log.debug("getdDVId(): {}", de.getdDVId());
            log.debug("gOpeDE null? {}", de.getgOpeDE() == null);
            log.debug("gTimb null? {}", de.getgTimb() == null);
            log.debug("gDatGralOpe null? {}", de.getgDatGralOpe() == null);
            log.debug("gDtipDE null? {}", de.getgDtipDE() == null);
            log.debug("gTotSub null? {}", de.getgTotSub() == null);
            if (de.getgDtipDE() != null) {
                log.debug("gCamItemList size: {}", 
                    de.getgDtipDE().getgCamItemList() != null ? de.getgDtipDE().getgCamItemList().size() : "NULL");
            }

            // 3. Enviar a SIFEN
            log.info("Enviando documento a SIFEN (ambiente: {})...", ambiente);
            RespuestaRecepcionDE respuesta = Sifen.recepcionDE(de);

            // 4. Procesar respuesta
            log.info("Respuesta de SIFEN recibida");
            log.debug("Detalles respuesta: {}", respuesta);

            // Extraer información de la respuesta
            String estado = "Procesado";
            String mensaje = "Documento enviado correctamente";
            String numeroProtocolo = null;
            
            if (respuesta != null && respuesta.getxProtDE() != null) {
                numeroProtocolo = respuesta.getxProtDE().getId();
                log.info("Número de protocolo: {}", numeroProtocolo);
            }

            // 5. Generar enlace QR
            String qrCode = de.getEnlaceQR();
            if (qrCode == null || qrCode.isEmpty()) {
                qrCode = "https://ekuatia.set.gov.py/consultas/qr?nro=" + cdc;
            }

            // 6. Construir respuesta
            return SifenResponseDTO.builder()
                    .success(true)
                    .cdc(cdc)
                    .estado(estado)
                    .mensaje(mensaje)
                    .numeroProtocolo(numeroProtocolo)
                    .fechaRecepcion(LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME))
                    .xmlFirmado("")
                    .qrCode(qrCode)
                    .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME))
                    .build();

        } catch (Exception e) {
            log.error("Error al procesar documento: {}", e.getMessage(), e);
            throw new RuntimeException("Error al procesar documento: " + e.getMessage(), e);
        }
    }

    /**
     * Consulta un documento electrónico por CDC
     */
    public Map<String, Object> consultarDocumento(String cdc) {
        log.info("Consultando documento con CDC: {}", cdc);

        try {
            RespuestaConsultaDE respuesta = Sifen.consultaDE(cdc);

            Map<String, Object> resultado = new HashMap<>();
            resultado.put("success", true);
            resultado.put("cdc", cdc);
            resultado.put("respuesta", respuesta.toString());

            return resultado;

        } catch (Exception e) {
            log.error("Error al consultar documento: {}", e.getMessage(), e);
            throw new RuntimeException("Error al consultar documento: " + e.getMessage(), e);
        }
    }
}
