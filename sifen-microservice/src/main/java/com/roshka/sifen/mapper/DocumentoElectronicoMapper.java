package com.roshka.sifen.mapper;

import com.roshka.sifen.core.beans.DocumentoElectronico;
import com.roshka.sifen.core.fields.request.de.*;
import com.roshka.sifen.core.types.*;
import com.roshka.sifen.dto.DocumentoElectronicoDTO;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Mapper COMPLETO para DocumentoElectronico
 * Basado en ejemplo oficial de rshk-jsifenlib DETest.java
 * Incluye gOpeCom, gValorItem, gCamIVA completos para generación de XML
 */
@Slf4j
public class DocumentoElectronicoMapper {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * Convierte DocumentoElectronicoDTO a DocumentoElectronico de rshk-jsifenlib
     * VERSIÓN COMPLETA - Todos los campos requeridos para CDC y XML firmado
     */
    public DocumentoElectronico toDocumentoElectronico(DocumentoElectronicoDTO dto) {
        log.info("Iniciando mapeo COMPLETO de DTO a DocumentoElectronico");
        
        try {
            // Grupo A: Campos inherentes al DE
            DocumentoElectronico de = new DocumentoElectronico();
            de.setdFecFirma(LocalDateTime.now());
            de.setdSisFact((short) 1); // Sistema del cliente
            
            // Grupo B: Operación del DE (REQUERIDO PARA CDC)
            TgOpeDE gOpeDE = new TgOpeDE();
            gOpeDE.setiTipEmi(TTipEmi.NORMAL);
            gOpeDE.setdCodSeg(generarCodigoSeguridad());
            de.setgOpeDE(gOpeDE);
            
            // Grupo C: Timbrado (REQUERIDO PARA CDC)
            TgTimb gTimb = new TgTimb();
            gTimb.setiTiDE(TTiDE.FACTURA_ELECTRONICA);
            gTimb.setdNumTim(Integer.parseInt(dto.getTimbrado()));
            gTimb.setdEst(dto.getEstablecimiento());
            gTimb.setdPunExp(dto.getPunto());
            gTimb.setdNumDoc(dto.getNumero());
            // dSerieNum es OPCIONAL pero evita NullPointerException en algunas versiones
            gTimb.setdSerieNum(""); // Serie vacía por defecto
            
            // dFeIniT es OBLIGATORIO en setupSOAPElements (línea 33 de TgTimb.java)
            LocalDate fechaInicio = (dto.getFechaInicioVigencia() != null) 
                ? parseDate(dto.getFechaInicioVigencia()) 
                : LocalDate.now();
            gTimb.setdFeIniT(fechaInicio);
            de.setgTimb(gTimb);
            
            // Grupo D: Datos generales (REQUERIDO PARA CDC)
            TdDatGralOpe gDatGralOpe = new TdDatGralOpe();
            gDatGralOpe.setdFeEmiDE(dto.getFecha() != null ? parseDateTime(dto.getFecha()) : LocalDateTime.now());
            
            // *** CRÍTICO: gOpeCom es OBLIGATORIO para XML ***
            TgOpeCom gOpeCom = new TgOpeCom();
            gOpeCom.setiTipTra(TTipTra.VENTA_MERCADERIA);
            gOpeCom.setiTImp(TTImp.IVA);
            gOpeCom.setcMoneOpe(CMondT.PYG);
            gDatGralOpe.setgOpeCom(gOpeCom);
            
            // Emisor (REQUERIDO PARA CDC)
            TgEmis gEmis = new TgEmis();
            var emisor = dto.getEmisor();
            String ruc = emisor.getRuc();
            String rucSinDV = ruc.contains("-") ? ruc.split("-")[0] : ruc;
            String dv = ruc.contains("-") ? ruc.split("-")[1] : calcularDV(rucSinDV);
            
            gEmis.setdRucEm(rucSinDV);
            gEmis.setdDVEmi(dv);
            gEmis.setiTipCont(TiTipCont.PERSONA_FISICA);
            gEmis.setdNomEmi(emisor.getRazonSocial() != null ? emisor.getRazonSocial() : "Sin nombre");
            gEmis.setdNomFanEmi(emisor.getNombreFantasia() != null ? emisor.getNombreFantasia() : emisor.getRazonSocial());
            
            // Campos OBLIGATORIOS en TgEmis.java:56 - usar valores por defecto si no vienen
            gEmis.setdDirEmi(emisor.getDireccion() != null ? emisor.getDireccion() : "Sin dirección");
            gEmis.setdTelEmi(emisor.getTelefono() != null ? emisor.getTelefono() : "0000000");
            gEmis.setdEmailE(emisor.getEmail() != null ? emisor.getEmail() : "sin@email.com");
            
            // Campos obligatorios de ubicación - usar CAPITAL por defecto
            gEmis.setcDepEmi(TDepartamento.CAPITAL);
            gEmis.setcCiuEmi(1); // ASUNCION
            gEmis.setdDesCiuEmi("ASUNCION");
            
            // Actividad económica (requerida)
            List<TgActEco> actEcoList = new ArrayList<>();
            TgActEco actEco = new TgActEco();
            actEco.setcActEco("47190");
            actEco.setdDesActEco("Venta al por menor");
            actEcoList.add(actEco);
            gEmis.setgActEcoList(actEcoList);
            
            gDatGralOpe.setgEmis(gEmis);
            
            // Receptor (REQUERIDO PARA CDC)
            TgDatRec gDatRec = new TgDatRec();
            var receptor = dto.getReceptor();
            
            gDatRec.setiNatRec(receptor.getTipoContribuyente() != null && receptor.getTipoContribuyente() == 1
                ? TiNatRec.CONTRIBUYENTE
                : TiNatRec.NO_CONTRIBUYENTE);
            gDatRec.setiTiOpe(TiTiOpe.B2C);
            gDatRec.setcPaisRec(PaisType.PRY);
            gDatRec.setiTipIDRec(TiTipDocRec.CEDULA_PARAGUAYA);
            gDatRec.setdNumIDRec(receptor.getRuc());
            gDatRec.setdNomRec(receptor.getRazonSocial() != null ? receptor.getRazonSocial() : "Sin nombre");
            
            gDatGralOpe.setgDatRec(gDatRec);
            de.setgDatGralOpe(gDatGralOpe);
            
            // Grupo E: Tipo de DE - MINIMAL
            TgDtipDE gDtipDE = new TgDtipDE();
            
            TgCamFE gCamFE = new TgCamFE();
            gCamFE.setiIndPres(TiIndPres.OPERACION_ELECTRONICA);
            gDtipDE.setgCamFE(gCamFE);
            
            // Condiciones de pago
            TgCamCond gCamCond = new TgCamCond();
            gCamCond.setiCondOpe(TiCondOpe.CONTADO);
            
            // Para CONTADO (1): inicializar lista vacía para evitar NPE en línea 27 de TgCamCond.java
            gCamCond.setgPaConEIniList(new ArrayList<>());
            
            gDtipDE.setgCamCond(gCamCond);
            
            // Items - LA LIBRERÍA CALCULA AUTOMÁTICAMENTE LOS TOTALES
            if (dto.getItems() != null && !dto.getItems().isEmpty()) {
                List<TgCamItem> items = new ArrayList<>();
                for (var itemDto : dto.getItems()) {
                    TgCamItem item = new TgCamItem();
                    item.setdCodInt(itemDto.getCodigo());
                    item.setdDesProSer(itemDto.getDescripcion());
                    
                    // Unidad de medida como ENUM
                    item.setcUniMed(TcUniMed.UNI);
                    
                    // Cantidad como BigDecimal
                    java.math.BigDecimal cantidad = java.math.BigDecimal.valueOf(
                        itemDto.getCantidad() != null ? itemDto.getCantidad() : 1.0
                    );
                    item.setdCantProSer(cantidad);
                    
                    // Valores del item
                    TgValorItem gValorItem = new TgValorItem();
                    java.math.BigDecimal precioUnitario = java.math.BigDecimal.valueOf(
                        itemDto.getPrecioUnitario() != null ? itemDto.getPrecioUnitario() : 0.0
                    );
                    gValorItem.setdPUniProSer(precioUnitario);
                    
                    // TgValorRestaItem - Solo configurar descuento (la librería calcula totales)
                    TgValorRestaItem gValorRestaItem = new TgValorRestaItem();
                    gValorRestaItem.setdDescItem(java.math.BigDecimal.ZERO); // Sin descuento
                    gValorItem.setgValorRestaItem(gValorRestaItem);
                    
                    item.setgValorItem(gValorItem);
                    
                    // IVA del item - SOLO configuración, la librería calcula dBasGravIVA y dLiqIVAItem
                    TgCamIVA gCamIVA = new TgCamIVA();
                    gCamIVA.setiAfecIVA(TiAfecIVA.GRAVADO);           // Tipo: Gravado
                    gCamIVA.setdPropIVA(java.math.BigDecimal.valueOf(100));  // 100% gravado
                    gCamIVA.setdTasaIVA(java.math.BigDecimal.valueOf(10));   // IVA 10%
                    // NO setear dBasGravIVA ni dLiqIVAItem - se calculan en setupSOAPElements()
                    
                    item.setgCamIVA(gCamIVA);
                    
                    items.add(item);
                }
                gDtipDE.setgCamItemList(items);
            }
            
            de.setgDtipDE(gDtipDE);
            
            // Grupo F: Totales - LA LIBRERÍA CALCULA AUTOMÁTICAMENTE
            // TgTotSub.setupSOAPElements() calcula dSub10, dTotOpe, dTotGralOpe, dIVA10, etc.
            // basado en los items de gCamItemList. NO intentar setear manualmente.
            TgTotSub gTotSub = new TgTotSub();
            // Solo setear comisión si aplica (opcional)
            // gTotSub.setdComi(java.math.BigDecimal.ZERO);
            de.setgTotSub(gTotSub);
            
            log.info("Mapeo COMPLETO. TgTotSub calculará automáticamente en setupSOAPElements()");
            return de;
            
        } catch (Exception e) {
            log.error("Error al mapear DTO a DocumentoElectronico", e);
            throw new RuntimeException("Error en el mapeo: " + e.getMessage(), e);
        }
    }
    
    private String generarCodigoSeguridad() {
        return String.format("%09d", (int) (Math.random() * 1000000000));
    }
    
    private String calcularDV(String ruc) {
        int sum = 0;
        int[] multiplicadores = {2, 3, 4, 5, 6, 7, 2, 3, 4, 5, 6};
        
        for (int i = 0; i < Math.min(ruc.length(), multiplicadores.length); i++) {
            int digit = Character.getNumericValue(ruc.charAt(i));
            sum += digit * multiplicadores[i];
        }
        
        int dv = 11 - (sum % 11);
        if (dv == 11) dv = 0;
        if (dv == 10) dv = 1;
        
        return String.valueOf(dv);
    }
    
    private LocalDateTime parseDateTime(String dateTimeStr) {
        try {
            return LocalDateTime.parse(dateTimeStr, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            log.warn("Error parseando fecha/hora '{}', usando now()", dateTimeStr);
            return LocalDateTime.now();
        }
    }
    
    private java.time.LocalDate parseDate(String dateStr) {
        try {
            return java.time.LocalDate.parse(dateStr, DATE_FORMATTER);
        } catch (Exception e) {
            log.warn("Error parseando fecha '{}', usando now()", dateStr);
            return java.time.LocalDate.now();
        }
    }
}
