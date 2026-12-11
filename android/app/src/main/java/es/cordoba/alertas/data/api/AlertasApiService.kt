package es.cordoba.alertas.data.api

import es.cordoba.alertas.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface AlertasApiService {

    // ============ AUTENTICACIÓN ============

    @POST("autenticacion/login")
    suspend fun login(@Body request: LoginRequest): Response<TokenResponse>

    @POST("autenticacion/registro")
    suspend fun registro(@Body request: RegistroRequest): Response<Map<String, Any>>

    @POST("autenticacion/verificar-token")
    suspend fun verificarToken(
        @Header("Authorization") token: String
    ): Response<Map<String, Any>>

    // ============ ALERTAS ============

    @GET("alertas/activas")
    suspend fun obtenerAlertasActivas(): Response<List<Alerta>>

    @GET("alertas/cercanas")
    suspend fun obtenerAlertasCercanas(
        @Query("latitud") latitud: Double,
        @Query("longitud") longitud: Double,
        @Query("radioKm") radioKm: Double = 20.0
    ): Response<List<Alerta>>

    @GET("alertas/{id}")
    suspend fun obtenerAlertaPorId(@Path("id") id: Long): Response<Alerta>

    @GET("alertas/resumen")
    suspend fun obtenerResumen(): Response<ResumenAlertas>

    // ============ USUARIOS ============

    @GET("usuarios/perfil/{id}")
    suspend fun obtenerPerfil(
        @Path("id") id: Long,
        @Header("Authorization") token: String
    ): Response<Usuario>

    @PUT("usuarios/perfil/{id}")
    suspend fun actualizarPerfil(
        @Path("id") id: Long,
        @Body usuario: Usuario,
        @Header("Authorization") token: String
    ): Response<Usuario>

    @PUT("usuarios/token-fcm/{id}")
    suspend fun actualizarTokenFcm(
        @Path("id") id: Long,
        @Body body: Map<String, String>,
        @Header("Authorization") token: String
    ): Response<Map<String, Any>>

    // ============ CHAT IA ============

    @POST("chat/preguntar")
    suspend fun preguntarChat(
        @Header("Authorization") token: String,
        @Body peticion: PreguntaChatDTO
    ): Response<RespuestaChatDTO>

    @GET("chat/historial/{convId}")
    suspend fun obtenerHistorialChat(
        @Header("Authorization") token: String,
        @Path("convId") convId: String
    ): Response<List<Map<String, Any>>>

    @GET("chat/conversaciones")
    suspend fun obtenerConversaciones(
        @Header("Authorization") token: String
    ): Response<List<String>>

    // ============ FAVORITOS ============

    @GET("favoritos")
    suspend fun obtenerFavoritos(
        @Header("Authorization") token: String
    ): Response<List<Favorito>>

    @GET("favoritos/disponibles")
    suspend fun obtenerMunicipiosDisponibles(): Response<List<String>>

    @POST("favoritos")
    suspend fun agregarFavorito(
        @Header("Authorization") token: String,
        @Body body: AgregarFavoritoDTO
    ): Response<Favorito>

    @DELETE("favoritos/{id}")
    suspend fun eliminarFavorito(
        @Header("Authorization") token: String,
        @Path("id") id: Long
    ): Response<Void>

    @PATCH("favoritos/{id}/notificaciones")
    suspend fun actualizarNotificaciones(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("activas") activas: Boolean
    ): Response<Favorito>
}
