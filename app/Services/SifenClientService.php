<?php

namespace App\Services;

use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;
use Exception;

/**
 * Servicio para comunicación con el microservicio Java de SIFEN
 * 
 * Este servicio se encarga de enviar documentos electrónicos al microservicio
 * Java Spring Boot que utiliza rshk-jsifenlib para la integración con SIFEN
 */
class SifenClientService
{
    /**
     * URL base del microservicio Java
     * 
     * @var string
     */
    private string $microserviceUrl;

    /**
     * Timeout para las peticiones HTTP (en segundos)
     * 
     * @var int
     */
    private int $timeout;

    /**
     * Número de reintentos en caso de fallo
     * 
     * @var int
     */
    private int $retryTimes;

    /**
     * Tiempo de espera entre reintentos (en milisegundos)
     * 
     * @var int
     */
    private int $retrySleep;

    /**
     * Constructor del servicio
     */
    public function __construct()
    {
        $this->microserviceUrl = config('services.sifen_microservice.url', 'http://localhost:8080/api/sifen');
        $this->timeout = config('services.sifen_microservice.timeout', 60);
        $this->retryTimes = config('services.sifen_microservice.retry_times', 3);
        $this->retrySleep = config('services.sifen_microservice.retry_sleep', 1000);
    }

    /**
     * Envía un documento electrónico al microservicio Java
     * 
     * @param array $documentoData Datos del documento electrónico validados
     * @return array Respuesta del microservicio con CDC, XML firmado, etc.
     * @throws Exception Si hay un error en la comunicación o en el procesamiento
     */
    public function enviarDocumento(array $documentoData): array
    {
        $startTime = microtime(true);
        
        try {
            Log::channel('sifen')->info('Iniciando envío de documento a microservicio', [
                'tipo_documento' => $documentoData['tipoDocumento'] ?? null,
                'emisor_ruc' => $documentoData['emisor']['ruc'] ?? null,
                'receptor_documento' => $documentoData['receptor']['numeroDocumento'] ?? null,
            ]);

            // Transformar estructura de datos para el microservicio Java
            $transformedData = $this->transformDataForMicroservice($documentoData);

            // Realizar petición HTTP con reintentos
            $response = Http::retry($this->retryTimes, $this->retrySleep)
                ->timeout($this->timeout)
                ->withHeaders([
                    'Content-Type' => 'application/json',
                    'Accept' => 'application/json',
                    'X-Request-ID' => $this->generateRequestId(),
                ])
                ->post($this->microserviceUrl . '/documento', $transformedData);

            $duration = round((microtime(true) - $startTime) * 1000, 2); // Duración en ms

            // Verificar si la respuesta fue exitosa
            if ($response->successful()) {
                $responseData = $response->json();
                
                Log::channel('sifen')->info('Documento enviado exitosamente', [
                    'cdc' => $responseData['cdc'] ?? null,
                    'estado' => $responseData['estado'] ?? null,
                    'duration_ms' => $duration,
                ]);

                return $this->formatSuccessResponse($responseData);
            }

            // Manejar errores HTTP
            $this->handleHttpError($response, $duration);

        } catch (\Illuminate\Http\Client\ConnectionException $e) {
            Log::channel('sifen')->error('Error de conexión con microservicio', [
                'error' => $e->getMessage(),
                'microservice_url' => $this->microserviceUrl,
                'duration_ms' => round((microtime(true) - $startTime) * 1000, 2),
            ]);

            throw new Exception(
                'No se pudo conectar con el microservicio de SIFEN. Verifique que esté ejecutándose en ' . $this->microserviceUrl,
                503
            );

        } catch (\Illuminate\Http\Client\RequestException $e) {
            Log::channel('sifen')->error('Error en la petición HTTP', [
                'error' => $e->getMessage(),
                'status_code' => $e->response->status() ?? null,
            ]);

            throw new Exception(
                'Error en la petición al microservicio: ' . $e->getMessage(),
                $e->response->status() ?? 500
            );

        } catch (Exception $e) {
            Log::channel('sifen')->error('Error inesperado al enviar documento', [
                'error' => $e->getMessage(),
                'trace' => $e->getTraceAsString(),
            ]);

            throw $e;
        }
    }

    /**
     * Consulta el estado de un documento electrónico por CDC
     * 
     * @param string $cdc Código de Control del documento
     * @return array Información del documento
     * @throws Exception Si hay un error en la consulta
     */
    public function consultarDocumento(string $cdc): array
    {
        try {
            Log::channel('sifen')->info('Consultando documento por CDC', ['cdc' => $cdc]);

            $response = Http::timeout($this->timeout)
                ->get($this->microserviceUrl . '/consulta/' . $cdc);

            if ($response->successful()) {
                return $response->json();
            }

            throw new Exception(
                'Error al consultar documento: ' . ($response->json()['mensaje'] ?? 'Error desconocido'),
                $response->status()
            );

        } catch (Exception $e) {
            Log::channel('sifen')->error('Error al consultar documento', [
                'cdc' => $cdc,
                'error' => $e->getMessage(),
            ]);

            throw $e;
        }
    }

    /**
     * Verifica el estado del microservicio Java
     * 
     * @return array Estado del servicio
     */
    public function verificarEstadoServicio(): array
    {
        try {
            $response = Http::timeout(5)
                ->get($this->microserviceUrl . '/health');

            return [
                'disponible' => $response->successful(),
                'status_code' => $response->status(),
                'mensaje' => $response->successful() ? 'Servicio disponible' : 'Servicio no disponible',
                'detalles' => $response->json(),
            ];

        } catch (Exception $e) {
            return [
                'disponible' => false,
                'status_code' => 0,
                'mensaje' => 'No se pudo conectar con el servicio',
                'error' => $e->getMessage(),
            ];
        }
    }

    /**
     * Maneja errores HTTP de la respuesta
     * 
     * @param \Illuminate\Http\Client\Response $response
     * @param float $duration Duración de la petición en ms
     * @throws Exception
     */
    private function handleHttpError($response, float $duration): void
    {
        $statusCode = $response->status();
        $errorData = $response->json();

        Log::channel('sifen')->error('Error HTTP del microservicio', [
            'status_code' => $statusCode,
            'error_data' => $errorData,
            'duration_ms' => $duration,
        ]);

        // Mapear códigos de error comunes
        $errorMessages = [
            400 => 'Datos inválidos enviados al microservicio',
            401 => 'No autorizado para acceder al microservicio',
            422 => 'Error de validación en SIFEN: ' . ($errorData['mensaje'] ?? 'Datos no válidos'),
            500 => 'Error interno del microservicio',
            502 => 'Error de comunicación con SIFEN',
            503 => 'Microservicio no disponible temporalmente',
            504 => 'Timeout en la comunicación con SIFEN',
        ];

        $mensaje = $errorMessages[$statusCode] ?? 'Error desconocido en el microservicio';

        // Si hay detalles adicionales en la respuesta, incluirlos
        if (isset($errorData['mensaje'])) {
            $mensaje .= ' - ' . $errorData['mensaje'];
        }

        throw new Exception($mensaje, $statusCode);
    }

    /**
     * Formatea la respuesta exitosa del microservicio
     * 
     * @param array $responseData Datos de respuesta del microservicio
     * @return array Respuesta formateada
     */
    private function formatSuccessResponse(array $responseData): array
    {
        return [
            'success' => true,
            'cdc' => $responseData['cdc'] ?? null,
            'estado' => $responseData['estado'] ?? 'Desconocido',
            'mensaje' => $responseData['mensaje'] ?? 'Documento procesado correctamente',
            'numeroProtocolo' => $responseData['numeroProtocolo'] ?? null,
            'fechaRecepcion' => $responseData['fechaRecepcion'] ?? null,
            'xmlFirmado' => $responseData['xmlFirmado'] ?? null,
            'qrCode' => $responseData['qrCode'] ?? null,
            'detalles' => $responseData['detalles'] ?? null,
            'timestamp' => now()->toIso8601String(),
        ];
    }

    /**
     * Genera un ID único para la petición (útil para tracking)
     * 
     * @return string
     */
    private function generateRequestId(): string
    {
        return 'REQ-' . date('YmdHis') . '-' . substr(md5(uniqid(rand(), true)), 0, 8);
    }

    /**
     * Obtiene la URL configurada del microservicio
     * 
     * @return string
     */
    public function getMicroserviceUrl(): string
    {
        return $this->microserviceUrl;
    }

    /**
     * Transforma los datos del documento al formato esperado por el microservicio Java
     *
     * @param array $data Datos originales del documento
     * @return array Datos transformados
     */
    private function transformDataForMicroservice(array $data): array
    {
        // Extraer timbrado al nivel superior
        if (isset($data['timbrado']) && is_array($data['timbrado'])) {
            $data['timbrado'] = (string) $data['timbrado']['numero'];
            $data['fechaInicioVigencia'] = $data['timbrado']['fechaInicio'] ?? null;
            $data['fechaFinVigencia'] = $data['timbrado']['fechaFin'] ?? null;
        }

        // Renombrar campos para coincidir con DTO de Java
        if (isset($data['puntoExpedicion'])) {
            $data['punto'] = $data['puntoExpedicion'];
            unset($data['puntoExpedicion']);
        }

        if (isset($data['numeroDocumento'])) {
            $data['numero'] = $data['numeroDocumento'];
            unset($data['numeroDocumento']);
        }

        if (isset($data['fechaEmision'])) {
            // Extraer solo la fecha (YYYY-MM-DD)
            $data['fecha'] = substr($data['fechaEmision'], 0, 10);
        }

        // Transformar receptor para usar 'ruc' en lugar de 'numeroDocumento'
        if (isset($data['receptor']['numeroDocumento'])) {
            $data['receptor']['ruc'] = $data['receptor']['numeroDocumento'];
            unset($data['receptor']['numeroDocumento']);
        }

        // Transformar items: convertir unidadMedida de string a código numérico
        if (isset($data['items']) && is_array($data['items'])) {
            foreach ($data['items'] as &$item) {
                if (isset($item['unidadMedida']) && is_string($item['unidadMedida'])) {
                    $item['unidadMedida'] = $this->mapUnidadMedida($item['unidadMedida']);
                }
                if (isset($item['tipoIVA']) && is_string($item['tipoIVA'])) {
                    $item['tipoIVA'] = (int) $item['tipoIVA'];
                }
                if (isset($item['iva']) && is_string($item['iva'])) {
                    $item['iva'] = (int) $item['iva'];
                }
            }
        }

        return $data;
    }

    /**
     * Mapea códigos de unidad de medida según Manual Técnico SIFEN
     * 
     * @param string $codigo Código alfanumérico de unidad
     * @return int Código numérico SIFEN
     */
    private function mapUnidadMedida(string $codigo): int
    {
        $mapeo = [
            'UNI' => 77, // Unidad
            'KGM' => 22, // Kilogramo
            'GRM' => 21, // Gramo
            'LTR' => 27, // Litro
            'MTR' => 29, // Metro
            'MTK' => 31, // Metro cuadrado
            'MTQ' => 32, // Metro cúbico
            'SET' => 67, // Conjunto/Set
            'PAR' => 49, // Par
            'DZN' => 11, // Docena
            'MLT' => 28, // Mililitro
            'HR' => 20,  // Hora
            'MIN' => 34, // Minuto
            'DAY' => 8,  // Día
        ];

        return $mapeo[strtoupper($codigo)] ?? 77; // Por defecto: Unidad
    }
}
