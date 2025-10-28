<?php

namespace App\Http\Controllers;

use App\Http\Requests\EnviarDocumentoRequest;
use App\Services\SifenClientService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Log;
use Exception;

/**
 * Controlador para operaciones de facturación electrónica con SIFEN
 * 
 * Este controlador actúa como intermediario entre el cliente (Postman/Frontend)
 * y el microservicio Java que utiliza rshk-jsifenlib para comunicarse con SIFEN
 * 
 * @package App\Http\Controllers
 */
class SifenController extends Controller
{
    /**
     * Servicio de cliente para comunicación con microservicio Java
     * 
     * @var SifenClientService
     */
    private SifenClientService $sifenClient;

    /**
     * Constructor del controlador
     * 
     * @param SifenClientService $sifenClient
     */
    public function __construct(SifenClientService $sifenClient)
    {
        $this->sifenClient = $sifenClient;
    }

    /**
     * Envía un Documento Electrónico a SIFEN
     * 
     * Este endpoint recibe un JSON con los datos del documento electrónico,
     * los valida, y los reenvía al microservicio Java que realiza el proceso de:
     * 1. Mapeo a objetos DocumentoElectronico de rshk-jsifenlib
     * 2. Generación del XML
     * 3. Firma digital con certificado
     * 4. Envío a SIFEN (ambiente testing o producción)
     * 5. Retorno del CDC y XML firmado
     * 
     * @param EnviarDocumentoRequest $request Request validado con datos del DE
     * @return JsonResponse Respuesta con CDC, estado, XML firmado, etc.
     * 
     * @OA\Post(
     *     path="/api/sifen/enviar",
     *     tags={"SIFEN"},
     *     summary="Envía un Documento Electrónico a SIFEN",
     *     @OA\RequestBody(
     *         required=true,
     *         @OA\JsonContent(ref="#/components/schemas/DocumentoElectronico")
     *     ),
     *     @OA\Response(
     *         response=200,
     *         description="Documento enviado exitosamente",
     *         @OA\JsonContent(ref="#/components/schemas/SifenResponse")
     *     ),
     *     @OA\Response(
     *         response=422,
     *         description="Error de validación",
     *         @OA\JsonContent(ref="#/components/schemas/ErrorResponse")
     *     ),
     *     @OA\Response(
     *         response=500,
     *         description="Error interno del servidor",
     *         @OA\JsonContent(ref="#/components/schemas/ErrorResponse")
     *     )
     * )
     */
    public function enviar(EnviarDocumentoRequest $request): JsonResponse
    {
        $requestId = 'SIFEN-' . time() . '-' . substr(md5(uniqid()), 0, 6);

        try {
            // Log de inicio de proceso
            Log::channel('sifen')->info("[$requestId] Iniciando envío de documento electrónico", [
                'tipo_documento' => $request->input('tipoDocumento'),
                'emisor_ruc' => $request->input('emisor.ruc'),
                'receptor' => $request->input('receptor.numeroDocumento'),
                'items_count' => count($request->input('items', [])),
                'total' => $request->input('totales.totalGeneral'),
            ]);

            // Verificar que el microservicio esté disponible
            if (!config('services.sifen_microservice.enabled', true)) {
                return $this->errorResponse(
                    'Servicio SIFEN deshabilitado temporalmente',
                    503,
                    $requestId
                );
            }

            // Obtener datos validados del request
            $documentoData = $request->validated();

            // Agregar metadatos adicionales
            $documentoData['metadata'] = [
                'request_id' => $requestId,
                'ip_origen' => $request->ip(),
                'user_agent' => $request->userAgent(),
                'timestamp_request' => now()->toIso8601String(),
            ];

            // Enviar al microservicio Java
            $response = $this->sifenClient->enviarDocumento($documentoData);

            // Log de éxito
            Log::channel('sifen')->info("[$requestId] Documento enviado exitosamente", [
                'cdc' => $response['cdc'] ?? null,
                'estado' => $response['estado'] ?? null,
            ]);

            // Retornar respuesta exitosa
            return response()->json($response, 200);

        } catch (Exception $e) {
            // Log de error
            Log::channel('sifen')->error("[$requestId] Error al enviar documento", [
                'error' => $e->getMessage(),
                'code' => $e->getCode(),
                'trace' => config('app.debug') ? $e->getTraceAsString() : null,
            ]);

            // Determinar código de estado HTTP apropiado
            $statusCode = $this->determineStatusCode($e);

            // Retornar respuesta de error
            return $this->errorResponse(
                $e->getMessage(),
                $statusCode,
                $requestId,
                config('app.debug') ? [
                    'exception' => get_class($e),
                    'file' => $e->getFile(),
                    'line' => $e->getLine(),
                ] : null
            );
        }
    }

    /**
     * Consulta un Documento Electrónico por CDC
     * 
     * Permite verificar el estado de un documento electrónico previamente enviado
     * a SIFEN utilizando su Código de Control (CDC)
     * 
     * @param string $cdc Código de Control del documento (44 caracteres)
     * @return JsonResponse Información del documento consultado
     * 
     * @OA\Get(
     *     path="/api/sifen/consultar/{cdc}",
     *     tags={"SIFEN"},
     *     summary="Consulta un Documento Electrónico por CDC",
     *     @OA\Parameter(
     *         name="cdc",
     *         in="path",
     *         required=true,
     *         description="Código de Control del documento (44 caracteres)",
     *         @OA\Schema(type="string", example="80089752300100200100000012021040613265708133")
     *     ),
     *     @OA\Response(
     *         response=200,
     *         description="Consulta exitosa",
     *         @OA\JsonContent(ref="#/components/schemas/ConsultaResponse")
     *     ),
     *     @OA\Response(
     *         response=404,
     *         description="Documento no encontrado",
     *         @OA\JsonContent(ref="#/components/schemas/ErrorResponse")
     *     )
     * )
     */
    public function consultar(string $cdc): JsonResponse
    {
        try {
            // Validar formato de CDC (debe tener 44 caracteres)
            if (strlen($cdc) !== 44) {
                return $this->errorResponse(
                    'El CDC debe tener exactamente 44 caracteres',
                    400
                );
            }

            Log::channel('sifen')->info('Consultando documento por CDC', ['cdc' => $cdc]);

            // Consultar en el microservicio
            $response = $this->sifenClient->consultarDocumento($cdc);

            return response()->json([
                'success' => true,
                'data' => $response,
                'timestamp' => now()->toIso8601String(),
            ]);

        } catch (Exception $e) {
            Log::channel('sifen')->error('Error al consultar documento', [
                'cdc' => $cdc,
                'error' => $e->getMessage(),
            ]);

            return $this->errorResponse(
                $e->getMessage(),
                $this->determineStatusCode($e)
            );
        }
    }

    /**
     * Verifica el estado del microservicio Java
     * 
     * Endpoint útil para monitoreo y health checks
     * 
     * @return JsonResponse Estado del servicio
     * 
     * @OA\Get(
     *     path="/api/sifen/health",
     *     tags={"SIFEN"},
     *     summary="Verifica el estado del microservicio",
     *     @OA\Response(
     *         response=200,
     *         description="Servicio disponible",
     *         @OA\JsonContent(
     *             @OA\Property(property="disponible", type="boolean", example=true),
     *             @OA\Property(property="mensaje", type="string", example="Servicio disponible"),
     *             @OA\Property(property="microservicio_url", type="string", example="http://localhost:8080/api/sifen")
     *         )
     *     )
     * )
     */
    public function health(): JsonResponse
    {
        try {
            $estado = $this->sifenClient->verificarEstadoServicio();

            return response()->json([
                'disponible' => $estado['disponible'],
                'mensaje' => $estado['mensaje'],
                'microservicio_url' => $this->sifenClient->getMicroserviceUrl(),
                'detalles' => $estado['detalles'] ?? null,
                'timestamp' => now()->toIso8601String(),
            ], $estado['disponible'] ? 200 : 503);

        } catch (Exception $e) {
            return response()->json([
                'disponible' => false,
                'mensaje' => 'Error al verificar estado del servicio',
                'error' => $e->getMessage(),
                'timestamp' => now()->toIso8601String(),
            ], 503);
        }
    }

    /**
     * Endpoint de prueba para verificar conectividad
     * 
     * @return JsonResponse
     */
    public function test(): JsonResponse
    {
        return response()->json([
            'success' => true,
            'mensaje' => 'API SIFEN funcionando correctamente',
            'version' => '1.0.0',
            'ambiente' => config('app.env'),
            'microservicio_url' => $this->sifenClient->getMicroserviceUrl(),
            'timestamp' => now()->toIso8601String(),
        ]);
    }

    /**
     * Determina el código de estado HTTP apropiado según la excepción
     * 
     * @param Exception $exception
     * @return int Código de estado HTTP
     */
    private function determineStatusCode(Exception $exception): int
    {
        $code = $exception->getCode();

        // Si el código de la excepción es un código HTTP válido, usarlo
        if ($code >= 400 && $code < 600) {
            return $code;
        }

        // Casos especiales según el mensaje de error
        $message = strtolower($exception->getMessage());

        if (str_contains($message, 'validación') || str_contains($message, 'validation')) {
            return 422;
        }

        if (str_contains($message, 'no encontrado') || str_contains($message, 'not found')) {
            return 404;
        }

        if (str_contains($message, 'no autorizado') || str_contains($message, 'unauthorized')) {
            return 401;
        }

        if (str_contains($message, 'timeout') || str_contains($message, 'tiempo agotado')) {
            return 504;
        }

        if (str_contains($message, 'conexión') || str_contains($message, 'connection')) {
            return 503;
        }

        // Por defecto, error interno del servidor
        return 500;
    }

    /**
     * Genera una respuesta de error estandarizada
     * 
     * @param string $mensaje Mensaje de error
     * @param int $statusCode Código de estado HTTP
     * @param string|null $requestId ID de la petición (opcional)
     * @param array|null $detalles Detalles adicionales (opcional, solo en debug)
     * @return JsonResponse
     */
    private function errorResponse(
        string $mensaje,
        int $statusCode = 500,
        ?string $requestId = null,
        ?array $detalles = null
    ): JsonResponse {
        $response = [
            'success' => false,
            'error' => [
                'codigo' => (string) $statusCode,
                'mensaje' => $mensaje,
            ],
            'timestamp' => now()->toIso8601String(),
        ];

        if ($requestId) {
            $response['request_id'] = $requestId;
        }

        if ($detalles && config('app.debug')) {
            $response['error']['detalles'] = $detalles;
        }

        return response()->json($response, $statusCode);
    }
}
