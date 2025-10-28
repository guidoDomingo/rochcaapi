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
    private Integer tipoEmision;
    private Integer tipoContribuyente;
    private Integer tipoRegimen;
    private String establecimiento;
    private String punto;
    private String numero;
    private String fecha;
    private Integer tipoTransaccion;
    private Integer tipoImpuesto;
    private String moneda;
    private Integer condicionOperacion;

    private EmisorDTO emisor;
    private ReceptorDTO receptor;
    private List<ItemDTO> items;
    private TotalesDTO totales;
    private String timbrado;
    private String fechaInicioVigencia;
    private String fechaFinVigencia;

    @Data
    public static class EmisorDTO {
        private String ruc;
        private String razonSocial;
        private String nombreFantasia;
        private Integer departamento;
        private Integer distrito;
        private Integer ciudad;
        private String direccion;
        private String numeroCasa;
        private String telefono;
        private String email;
    }

    @Data
    public static class ReceptorDTO {
        private Integer tipoContribuyente;
        private String ruc;
        private String razonSocial;
        private Integer departamento;
        private Integer distrito;
        private Integer ciudad;
        private String direccion;
        private String numeroCasa;
        private String telefono;
        private String email;
    }

    @Data
    public static class ItemDTO {
        private String codigo;
        private String descripcion;
        private Double cantidad;
        private Integer unidadMedida;
        private Double precioUnitario;
        private Double cambio;
        private Double descuento;
        private Double anticipo;
        private Integer tipoIVA;
        private Integer iva;
        private Integer proporcionIVA;
    }

    @Data
    public static class TotalesDTO {
        private Double subtotal;
        private Double descuento;
        private Double anticipo;
        private Double totalOperacion;
        private Double totalIVA5;
        private Double totalIVA10;
        private Double totalIVA;
        private Double totalGeneral;
    }
}
