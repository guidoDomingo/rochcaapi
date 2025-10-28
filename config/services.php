<?php

return [

    /*
    |--------------------------------------------------------------------------
    | Third Party Services
    |--------------------------------------------------------------------------
    |
    | This file is for storing the credentials for third party services such
    | as Mailgun, Postmark, AWS and more. This file provides the de facto
    | location for this type of information, allowing packages to have
    | a conventional file to locate the various service credentials.
    |
    */

    'mailgun' => [
        'domain' => env('MAILGUN_DOMAIN'),
        'secret' => env('MAILGUN_SECRET'),
        'endpoint' => env('MAILGUN_ENDPOINT', 'api.mailgun.net'),
        'scheme' => 'https',
    ],

    'postmark' => [
        'token' => env('POSTMARK_TOKEN'),
    ],

    'ses' => [
        'key' => env('AWS_ACCESS_KEY_ID'),
        'secret' => env('AWS_SECRET_ACCESS_KEY'),
        'region' => env('AWS_DEFAULT_REGION', 'us-east-1'),
    ],

    /*
    |--------------------------------------------------------------------------
    | SIFEN Microservice Configuration
    |--------------------------------------------------------------------------
    |
    | Configuración para el microservicio Java Spring Boot que utiliza
    | rshk-jsifenlib para la integración con SIFEN (Paraguay)
    |
    */

    'sifen_microservice' => [
        // URL base del microservicio Java (Puerto 8081)
        'url' => env('SIFEN_MICROSERVICE_URL', 'http://localhost:8081/api/sifen'),
        
        // Timeout para peticiones HTTP (en segundos)
        'timeout' => env('SIFEN_MICROSERVICE_TIMEOUT', 60),
        
        // Número de reintentos en caso de fallo
        'retry_times' => env('SIFEN_MICROSERVICE_RETRY_TIMES', 3),
        
        // Tiempo de espera entre reintentos (en milisegundos)
        'retry_sleep' => env('SIFEN_MICROSERVICE_RETRY_SLEEP', 1000),
        
        // Habilitar/deshabilitar el servicio
        'enabled' => env('SIFEN_ENABLED', true),
        
        // Ambiente (testing/producción)
        'ambiente' => env('SIFEN_AMBIENTE', 'testing'),
    ],

];
