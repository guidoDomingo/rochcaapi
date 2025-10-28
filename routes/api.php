<?php

use Illuminate\Http\Request;
use Illuminate\Support\Facades\Route;
use App\Http\Controllers\SifenController;

/*
|--------------------------------------------------------------------------
| API Routes
|--------------------------------------------------------------------------
|
| Here is where you can register API routes for your application. These
| routes are loaded by the RouteServiceProvider and all of them will
| be assigned to the "api" middleware group. Make something great!
|
*/

Route::middleware('auth:sanctum')->get('/user', function (Request $request) {
    return $request->user();
});

/*
|--------------------------------------------------------------------------
| SIFEN Integration Routes
|--------------------------------------------------------------------------
|
| Rutas para la integración con SIFEN (Sistema Integrado de Facturación
| Electrónica Nacional de Paraguay) utilizando rshk-jsifenlib
|
*/

// Grupo de rutas SIFEN
Route::prefix('sifen')->group(function () {
    
    // Endpoint principal: Enviar Documento Electrónico a SIFEN
    Route::post('/enviar', [SifenController::class, 'enviar'])
        ->name('sifen.enviar');
    
    // Alias para generar-factura (mismo comportamiento que /enviar)
    Route::post('/generar-factura', [SifenController::class, 'enviar'])
        ->name('sifen.generar-factura');
    
    // Consultar Documento Electrónico por CDC
    Route::get('/consultar/{cdc}', [SifenController::class, 'consultar'])
        ->name('sifen.consultar')
        ->where('cdc', '[0-9]{44}'); // CDC debe tener 44 dígitos
    
    // Health check del microservicio Java
    Route::get('/health', [SifenController::class, 'health'])
        ->name('sifen.health');
    
    // Endpoint de prueba
    Route::get('/test', [SifenController::class, 'test'])
        ->name('sifen.test');
});
