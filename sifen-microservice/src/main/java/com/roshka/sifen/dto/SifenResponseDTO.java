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
