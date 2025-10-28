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
                documentoDTO.getReceptor() != null ? documentoDTO.getReceptor().getRuc() : "N/A");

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
