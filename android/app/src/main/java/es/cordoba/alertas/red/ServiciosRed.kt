package es.cordoba.alertas.red

import es.cordoba.alertas.dto.*
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.ZonaRiesgo
import retrofit2.http.*

/**
 * Interfaz de Retrofit para endpoints de alertas.
 */
interface ServicioAPIAlertas {
    
    @GET("alertas/activas")
    suspend fun obtenerAlertasActivas(): RespuestaDTO<List<Alerta>>
    
    @GET("alertas/cercanas")
    suspend fun obtenerAlertasCercanas(
        @Query("latitud") latitud: Double,
        @Query("longitud") longitud: Double,
        @Query("radioKm") radioKm: Int
    ): RespuestaDTO<List<Alerta>>
    
    @GET("alertas/{id}")
    suspend fun obtenerAlertaPorId(
        @Path("id") idAlerta: Long
    ): RespuestaDTO<Alerta>
    
    @POST("alertas/{id}/confirmar-lectura")
    suspend fun confirmarLecturaAlerta(
        @Path("id") idAlerta: Long,
        @Query("idUsuario") idUsuario: Long
    ): RespuestaDTO<Void>
    
    @GET("alertas/historial/{idUsuario}")
    suspend fun obtenerHistorialUsuario(
        @Path("idUsuario") idUsuario: Long,
        @Query("limite") limite: Int
    ): RespuestaDTO<List<Alerta>>
    
    @GET("zonas")
    suspend fun obtenerZonasRiesgo(): RespuestaDTO<List<ZonaRiesgo>>
    
    @GET("zonas/{id}")
    suspend fun obtenerZonaPorId(
        @Path("id") idZona: Int
    ): RespuestaDTO<ZonaRiesgo>
}


// ============================================================================

package es.cordoba.alertas.red

import es.cordoba.alertas.dto.*
import retrofit2.http.*

/**
 * Interfaz de Retrofit para endpoints de autenticación y usuarios.
 */
interface ServicioAPIUsuarios {
    
    @POST("autenticacion/registro")
    suspend fun registrar(
        @Body solicitud: RegistroRequestDTO
    ): RespuestaDTO<LoginResponseDTO>
    
    @POST("autenticacion/login")
    suspend fun login(
        @Body solicitud: LoginRequestDTO
    ): RespuestaDTO<LoginResponseDTO>
    
    @POST("autenticacion/logout")
    suspend fun logout(): RespuestaDTO<Void>
    
    @GET("autenticacion/verificar-token")
    suspend fun verificarToken(
        @Query("token") token: String
    ): RespuestaDTO<Boolean>
    
    @GET("usuarios/perfil/{id}")
    suspend fun obtenerPerfil(
        @Path("id") idUsuario: Long
    ): RespuestaDTO<UsuarioDTO>
    
    @PUT("usuarios/perfil/{id}")
    suspend fun actualizarPerfil(
        @Path("id") idUsuario: Long,
        @Body usuario: UsuarioDTO
    ): RespuestaDTO<UsuarioDTO>
    
    @PUT("usuarios/ubicacion/{id}")
    suspend fun actualizarUbicacion(
        @Path("id") idUsuario: Long,
        @Body ubicacion: ActualizacionUbicacionDTO
    ): RespuestaDTO<UsuarioDTO>
    
    @PUT("usuarios/token-fcm/{id}")
    suspend fun actualizarTokenFCM(
        @Path("id") idUsuario: Long,
        @Body tokenFcm: String
    ): RespuestaDTO<Void>
    
    @GET("usuarios/configuracion/{id}")
    suspend fun obtenerConfiguracion(
        @Path("id") idUsuario: Long
    ): RespuestaDTO<ConfiguracionUsuarioDTO>
    
    @PUT("usuarios/configuracion/{id}")
    suspend fun actualizarConfiguracion(
        @Path("id") idUsuario: Long,
        @Body configuracion: ConfiguracionUsuarioDTO
    ): RespuestaDTO<ConfiguracionUsuarioDTO>
}


// ============================================================================

package es.cordoba.alertas.red

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import es.cordoba.alertas.BuildConfig
import es.cordoba.alertas.repositorio.PreferenciasUsuario
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * Módulo de Hilt para proveer instancias de Retrofit y servicios de red.
 */
@Module
@InstallIn(SingletonComponent::class)
object ModuloRed {
    
    private const val URL_BASE = BuildConfig.API_BASE_URL
    private const val TIMEOUT_CONEXION = 30L
    private const val TIMEOUT_LECTURA = 30L
    
    /**
     * Provee el interceptor de autenticación que añade el token JWT.
     */
    @Provides
    @Singleton
    fun proveerInterceptorAutenticacion(
        preferencias: PreferenciasUsuario
    ): Interceptor {
        return Interceptor { cadena ->
            val requestOriginal = cadena.request()
            
            // Obtener token de forma bloqueante (dentro del interceptor)
            val token = runBlocking {
                preferencias.obtenerToken()
            }
            
            val request = if (!token.isNullOrBlank()) {
                requestOriginal.newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
            } else {
                requestOriginal
            }
            
            cadena.proceed(request)
        }
    }
    
    /**
     * Provee el cliente OkHttp configurado.
     */
    @Provides
    @Singleton
    fun proveerOkHttpClient(
        interceptorAutenticacion: Interceptor
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_CONEXION, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_LECTURA, TimeUnit.SECONDS)
            .addInterceptor(interceptorAutenticacion)
        
        // Añadir logging en modo debug
        if (BuildConfig.DEBUG_MODE) {
            val loggingInterceptor = HttpLoggingInterceptor { mensaje ->
                Timber.tag("OkHttp").d(mensaje)
            }.apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            builder.addInterceptor(loggingInterceptor)
        }
        
        return builder.build()
    }
    
    /**
     * Provee la instancia de Retrofit.
     */
    @Provides
    @Singleton
    fun proveerRetrofit(
        okHttpClient: OkHttpClient
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(URL_BASE)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
    
    /**
     * Provee el servicio de API de alertas.
     */
    @Provides
    @Singleton
    fun proveerServicioAPIAlertas(retrofit: Retrofit): ServicioAPIAlertas {
        return retrofit.create(ServicioAPIAlertas::class.java)
    }
    
    /**
     * Provee el servicio de API de usuarios.
     */
    @Provides
    @Singleton
    fun proveerServicioAPIUsuarios(retrofit: Retrofit): ServicioAPIUsuarios {
        return retrofit.create(ServicioAPIUsuarios::class.java)
    }
}


// ============================================================================

package es.cordoba.alertas.util

/**
 * Clase sellada para representar el resultado de operaciones.
 */
sealed class Resultado<out T> {
    data class Exito<T>(val datos: T) : Resultado<T>()
    data class Error(val excepcion: Exception, val mensaje: String? = null) : Resultado<Nothing>()
    object Cargando : Resultado<Nothing>()
}


// ============================================================================

package es.cordoba.alertas.dto

import com.google.gson.annotations.SerializedName
import java.time.LocalDateTime

/**
 * DTO de respuesta genérica de la API.
 */
data class RespuestaDTO<T>(
    @SerializedName("exito")
    val exito: Boolean,
    
    @SerializedName("mensaje")
    val mensaje: String?,
    
    @SerializedName("datos")
    val datos: T?,
    
    @SerializedName("timestamp")
    val timestamp: String?
)
