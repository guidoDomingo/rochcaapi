package com.roshka.sifen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Aplicación principal del Microservicio SIFEN
 * 
 * Este microservicio proporciona una API REST para integración con SIFEN
 * (Sistema Integrado de Facturación Electrónica Nacional de Paraguay)
 * utilizando la librería rshk-jsifenlib desarrollada por Roshka.
 * 
 * Funcionalidades principales:
 * - Recepción y envío de Documentos Electrónicos (DE) a SIFEN
 * - Firma digital de documentos con certificado digital
 * - Consulta de documentos por CDC
 * - Validación de RUC
 * 
 * @author GitHub Copilot
 * @version 1.0.0
 * @see <a href="https://github.com/roshkadev/rshk-jsifenlib">rshk-jsifenlib</a>
 * @see <a href="https://www.dnit.gov.py/web/e-kuatia/documentacion-tecnica">Documentación SIFEN</a>
 */
@SpringBootApplication
public class SifenMicroserviceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SifenMicroserviceApplication.class, args);
    }

}
