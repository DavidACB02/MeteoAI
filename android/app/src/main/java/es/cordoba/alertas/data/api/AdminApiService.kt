package es.cordoba.alertas.data.api

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

// ── Modelos de respuesta del panel admin ──────────────────────

data class EstadoSistema(
    val ok: Boolean,
    val version: String?,
    val intervalo_minutos: Int?,
    val total_municipios: Int?,
    val estado: EstadoDetalle?
)

data class EstadoDetalle(
    val ultimo_ciclo: String?,
    val ciclos_totales: Int?,
    val alertas_creadas_total: Int?,
    val ultimo_resultado: UltimoResultado?,
    val municipios_ok: Int?,
    val municipios_error: Int?,
    val errores: List<String>?
)

data class UltimoResultado(
    val alertas: AlertasConteo?,
    val nuevas: Int?,
    val municipios_con_alerta: List<String>?
)

data class AlertasConteo(
    val rojo: Int?,
    val naranja: Int?,
    val amarillo: Int?
)

data class RespuestaAdmin(
    val ok: Boolean,
    val mensaje: String?,
    val desactivadas: Int?,
    val error: String?,
    val resultado: UltimoResultado?
)

data class RespuestaLogs(
    val ok: Boolean,
    val logs: List<String>?,
    val error: String?
)

data class RespuestaSimulacion(
    val ok: Boolean,
    val mensaje: String?,
    val alertas: List<AlertaSimulada>?,
    val resumen: AlertasConteo?,
    val error: String?
)

data class AlertaSimulada(
    val municipio: String?,
    val nivel: String?
)

// ── Interfaz de la API de administración ──────────────────────

interface AdminApiService {

    // Estado del sistema — público, sin auth
    @GET("admin/estado")
    suspend fun obtenerEstado(): EstadoSistema

    // Forzar ciclo AEMET — público en el Python
    @GET("admin/forzar-ciclo")
    suspend fun forzarCiclo(): RespuestaAdmin

    // Logs del sistema — público en el Python
    @GET("admin/logs")
    suspend fun obtenerLogs(): RespuestaLogs

    // Limpiar alertas — requiere token JWT de admin
    @POST("api/admin/limpiar-alertas")
    suspend fun limpiarAlertas(
        @Header("Authorization") token: String
    ): RespuestaAdmin

    // Simular alerta de prueba — requiere token JWT de admin
    @POST("api/admin/simular-alerta")
    suspend fun simularAlertas(
        @Header("Authorization") token: String
    ): RespuestaSimulacion
}
