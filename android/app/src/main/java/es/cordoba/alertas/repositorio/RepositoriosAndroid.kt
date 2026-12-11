package es.cordoba.alertas.repositorio

import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.ZonaRiesgo
import es.cordoba.alertas.red.ServicioAPIAlertas
import es.cordoba.alertas.util.Resultado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio para gestión de alertas.
 * 
 * Actúa como única fuente de verdad para los datos de alertas,
 * combinando datos de la API REST y caché local.
 */
@Singleton
class RepositorioAlertas @Inject constructor(
    private val servicioAPI: ServicioAPIAlertas,
    private val daoAlertas: DaoAlertas?,
    private val preferencias: PreferenciasUsuario
) {
    
    /**
     * Obtiene todas las alertas activas.
     * 
     * @return Lista de alertas activas
     */
    suspend fun obtenerAlertasActivas(): List<Alerta> = withContext(Dispatchers.IO) {
        try {
            Timber.d("Obteniendo alertas activas desde API")
            
            val respuesta = servicioAPI.obtenerAlertasActivas()
            
            if (respuesta.exito && respuesta.datos != null) {
                val alertas = respuesta.datos
                
                // Guardar en caché local
                daoAlertas?.insertarAlertas(alertas)
                
                Timber.d("${alertas.size} alertas obtenidas exitosamente")
                alertas
            } else {
                Timber.w("Respuesta de API sin éxito, intentando caché local")
                daoAlertas?.obtenerAlertasActivas() ?: emptyList()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error al obtener alertas activas, usando caché")
            
            // Intentar obtener desde caché local
            daoAlertas?.obtenerAlertasActivas() ?: emptyList()
        }
    }
    
    /**
     * Obtiene alertas cercanas a una ubicación.
     * 
     * @param latitud Latitud del usuario
     * @param longitud Longitud del usuario
     * @param radioKm Radio de búsqueda en km
     * @return Lista de alertas cercanas
     */
    suspend fun obtenerAlertasCercanas(
        latitud: Double,
        longitud: Double,
        radioKm: Int
    ): List<Alerta> = withContext(Dispatchers.IO) {
        try {
            Timber.d("Obteniendo alertas cercanas: lat=$latitud, lon=$longitud, radio=${radioKm}km")
            
            val respuesta = servicioAPI.obtenerAlertasCercanas(latitud, longitud, radioKm)
            
            if (respuesta.exito && respuesta.datos != null) {
                val alertas = respuesta.datos
                
                // Guardar en caché
                daoAlertas?.insertarAlertas(alertas)
                
                Timber.d("${alertas.size} alertas cercanas encontradas")
                alertas
            } else {
                emptyList()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error al obtener alertas cercanas")
            emptyList()
        }
    }
    
    /**
     * Obtiene el detalle de una alerta específica.
     * 
     * @param idAlerta ID de la alerta
     * @return Alerta o null si no se encuentra
     */
    suspend fun obtenerAlertaPorId(idAlerta: Long): Alerta? = withContext(Dispatchers.IO) {
        try {
            Timber.d("Obteniendo detalle de alerta ID: $idAlerta")
            
            val respuesta = servicioAPI.obtenerAlertaPorId(idAlerta)
            
            if (respuesta.exito && respuesta.datos != null) {
                respuesta.datos
            } else {
                // Intentar desde caché
                daoAlertas?.obtenerAlertaPorId(idAlerta)
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error al obtener detalle de alerta")
            daoAlertas?.obtenerAlertaPorId(idAlerta)
        }
    }
    
    /**
     * Confirma la lectura de una alerta.
     * 
     * @param idAlerta ID de la alerta
     * @param idUsuario ID del usuario
     */
    suspend fun confirmarLecturaAlerta(idAlerta: Long, idUsuario: Long) = withContext(Dispatchers.IO) {
        try {
            Timber.d("Confirmando lectura de alerta $idAlerta por usuario $idUsuario")
            
            servicioAPI.confirmarLecturaAlerta(idAlerta, idUsuario)
            
            Timber.d("Lectura confirmada exitosamente")
            
        } catch (e: Exception) {
            Timber.e(e, "Error al confirmar lectura de alerta")
            // No lanzamos excepción ya que no es crítico
        }
    }
    
    /**
     * Obtiene el historial de alertas de un usuario.
     * 
     * @param idUsuario ID del usuario
     * @param limite Número máximo de alertas
     * @return Lista de alertas del historial
     */
    suspend fun obtenerHistorialUsuario(
        idUsuario: Long,
        limite: Int = 50
    ): List<Alerta> = withContext(Dispatchers.IO) {
        try {
            Timber.d("Obteniendo historial de usuario $idUsuario (límite: $limite)")
            
            val respuesta = servicioAPI.obtenerHistorialUsuario(idUsuario, limite)
            
            if (respuesta.exito && respuesta.datos != null) {
                respuesta.datos
            } else {
                emptyList()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error al obtener historial de usuario")
            emptyList()
        }
    }
    
    /**
     * Obtiene las zonas de riesgo de la provincia.
     * 
     * @return Lista de zonas de riesgo
     */
    suspend fun obtenerZonasRiesgo(): List<ZonaRiesgo> = withContext(Dispatchers.IO) {
        try {
            Timber.d("Obteniendo zonas de riesgo")
            
            val respuesta = servicioAPI.obtenerZonasRiesgo()
            
            if (respuesta.exito && respuesta.datos != null) {
                val zonas = respuesta.datos
                
                // Guardar en caché
                daoAlertas?.insertarZonas(zonas)
                
                Timber.d("${zonas.size} zonas de riesgo obtenidas")
                zonas
            } else {
                // Intentar desde caché
                daoAlertas?.obtenerZonasRiesgo() ?: emptyList()
            }
            
        } catch (e: Exception) {
            Timber.e(e, "Error al obtener zonas de riesgo, usando caché")
            daoAlertas?.obtenerZonasRiesgo() ?: emptyList()
        }
    }
    
    /**
     * Limpia la caché local de alertas.
     */
    suspend fun limpiarCache() = withContext(Dispatchers.IO) {
        try {
            Timber.d("Limpiando caché de alertas")
            daoAlertas?.limpiarAlertas()
        } catch (e: Exception) {
            Timber.e(e, "Error al limpiar caché")
        }
    }
}


// ============================================================================

package es.cordoba.alertas.repositorio

import es.cordoba.alertas.dto.LoginRequestDTO
import es.cordoba.alertas.dto.LoginResponseDTO
import es.cordoba.alertas.dto.RegistroRequestDTO
import es.cordoba.alertas.red.ServicioAPIUsuarios
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repositorio para autenticación y gestión de usuarios.
 */
@Singleton
class RepositorioAutenticacion @Inject constructor(
    private val servicioAPI: ServicioAPIUsuarios,
    private val preferencias: PreferenciasUsuario
) {
    
    /**
     * Registra un nuevo usuario.
     * 
     * @param solicitud Datos del registro
     * @return Respuesta con token JWT
     */
    suspend fun registrar(solicitud: RegistroRequestDTO): LoginResponseDTO = withContext(Dispatchers.IO) {
        Timber.d("Registrando nuevo usuario: ${solicitud.email}")
        
        val respuesta = servicioAPI.registrar(solicitud)
        
        if (respuesta.exito && respuesta.datos != null) {
            val loginResponse = respuesta.datos
            
            // Guardar token y datos del usuario
            preferencias.guardarToken(loginResponse.token)
            preferencias.guardarIdUsuario(loginResponse.idUsuario)
            preferencias.guardarEmail(loginResponse.email)
            
            Timber.d("Usuario registrado exitosamente")
            loginResponse
        } else {
            throw Exception(respuesta.mensaje ?: "Error al registrar usuario")
        }
    }
    
    /**
     * Inicia sesión de un usuario.
     * 
     * @param email Email del usuario
     * @param contrasena Contraseña
     * @return Respuesta con token JWT
     */
    suspend fun login(email: String, contrasena: String): LoginResponseDTO = withContext(Dispatchers.IO) {
        Timber.d("Iniciando sesión: $email")
        
        val solicitud = LoginRequestDTO(email, contrasena)
        val respuesta = servicioAPI.login(solicitud)
        
        if (respuesta.exito && respuesta.datos != null) {
            val loginResponse = respuesta.datos
            
            // Guardar token y datos del usuario
            preferencias.guardarToken(loginResponse.token)
            preferencias.guardarIdUsuario(loginResponse.idUsuario)
            preferencias.guardarEmail(loginResponse.email)
            
            Timber.d("Inicio de sesión exitoso")
            loginResponse
        } else {
            throw Exception(respuesta.mensaje ?: "Credenciales inválidas")
        }
    }
    
    /**
     * Cierra la sesión del usuario actual.
     */
    suspend fun logout() = withContext(Dispatchers.IO) {
        Timber.d("Cerrando sesión")
        
        try {
            servicioAPI.logout()
        } catch (e: Exception) {
            Timber.e(e, "Error al cerrar sesión en el servidor")
        }
        
        // Limpiar datos locales
        preferencias.limpiarSesion()
        
        Timber.d("Sesión cerrada localmente")
    }
    
    /**
     * Verifica si el usuario tiene una sesión activa.
     * 
     * @return true si hay una sesión válida
     */
    suspend fun tieneSesionActiva(): Boolean = withContext(Dispatchers.IO) {
        val token = preferencias.obtenerToken()
        
        if (token.isNullOrBlank()) {
            return@withContext false
        }
        
        try {
            val respuesta = servicioAPI.verificarToken(token)
            respuesta.exito && respuesta.datos == true
        } catch (e: Exception) {
            Timber.e(e, "Error al verificar token")
            false
        }
    }
    
    /**
     * Obtiene el token JWT guardado.
     * 
     * @return Token o null si no existe
     */
    fun obtenerToken(): String? {
        return preferencias.obtenerToken()
    }
    
    /**
     * Obtiene el ID del usuario actual.
     * 
     * @return ID del usuario o null
     */
    fun obtenerIdUsuario(): Long? {
        return preferencias.obtenerIdUsuario()
    }
}


// ============================================================================

package es.cordoba.alertas.repositorio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gestión de preferencias del usuario usando DataStore.
 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "preferencias_usuario")

@Singleton
class PreferenciasUsuario @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    private object Llaves {
        val TOKEN = stringPreferencesKey("token_jwt")
        val ID_USUARIO = longPreferencesKey("id_usuario")
        val EMAIL = stringPreferencesKey("email")
        val NOTIFICACIONES_ACTIVAS = booleanPreferencesKey("notificaciones_activas")
        val UBICACION_COMPARTIDA = booleanPreferencesKey("ubicacion_compartida")
        val LATITUD = doublePreferencesKey("latitud")
        val LONGITUD = doublePreferencesKey("longitud")
        val MUNICIPIO = stringPreferencesKey("municipio")
    }
    
    /**
     * Guarda el token JWT.
     */
    suspend fun guardarToken(token: String) {
        context.dataStore.edit { preferencias ->
            preferencias[Llaves.TOKEN] = token
        }
        Timber.d("Token JWT guardado")
    }
    
    /**
     * Obtiene el token JWT.
     */
    suspend fun obtenerToken(): String? {
        return context.dataStore.data.map { preferencias ->
            preferencias[Llaves.TOKEN]
        }.first()
    }
    
    /**
     * Guarda el ID del usuario.
     */
    suspend fun guardarIdUsuario(id: Long) {
        context.dataStore.edit { preferencias ->
            preferencias[Llaves.ID_USUARIO] = id
        }
    }
    
    /**
     * Obtiene el ID del usuario.
     */
    suspend fun obtenerIdUsuario(): Long? {
        return context.dataStore.data.map { preferencias ->
            preferencias[Llaves.ID_USUARIO]
        }.first()
    }
    
    /**
     * Guarda el email del usuario.
     */
    suspend fun guardarEmail(email: String) {
        context.dataStore.edit { preferencias ->
            preferencias[Llaves.EMAIL] = email
        }
    }
    
    /**
     * Obtiene el email del usuario.
     */
    suspend fun obtenerEmail(): String? {
        return context.dataStore.data.map { preferencias ->
            preferencias[Llaves.EMAIL]
        }.first()
    }
    
    /**
     * Guarda la ubicación del usuario.
     */
    suspend fun guardarUbicacion(latitud: Double, longitud: Double, municipio: String?) {
        context.dataStore.edit { preferencias ->
            preferencias[Llaves.LATITUD] = latitud
            preferencias[Llaves.LONGITUD] = longitud
            municipio?.let { preferencias[Llaves.MUNICIPIO] = it }
        }
        Timber.d("Ubicación guardada: ($latitud, $longitud)")
    }
    
    /**
     * Obtiene la ubicación guardada.
     */
    suspend fun obtenerUbicacion(): Triple<Double?, Double?, String?>? {
        return context.dataStore.data.map { preferencias ->
            val lat = preferencias[Llaves.LATITUD]
            val lon = preferencias[Llaves.LONGITUD]
            val municipio = preferencias[Llaves.MUNICIPIO]
            
            if (lat != null && lon != null) {
                Triple(lat, lon, municipio)
            } else {
                null
            }
        }.first()
    }
    
    /**
     * Guarda las preferencias de notificaciones.
     */
    suspend fun guardarPreferenciasNotificaciones(activas: Boolean) {
        context.dataStore.edit { preferencias ->
            preferencias[Llaves.NOTIFICACIONES_ACTIVAS] = activas
        }
    }
    
    /**
     * Obtiene si las notificaciones están activas.
     */
    suspend fun notificacionesActivas(): Boolean {
        return context.dataStore.data.map { preferencias ->
            preferencias[Llaves.NOTIFICACIONES_ACTIVAS] ?: true
        }.first()
    }
    
    /**
     * Guarda la preferencia de compartir ubicación.
     */
    suspend fun guardarCompartirUbicacion(compartir: Boolean) {
        context.dataStore.edit { preferencias ->
            preferencias[Llaves.UBICACION_COMPARTIDA] = compartir
        }
    }
    
    /**
     * Limpia toda la sesión del usuario.
     */
    suspend fun limpiarSesion() {
        context.dataStore.edit { preferencias ->
            preferencias.remove(Llaves.TOKEN)
            preferencias.remove(Llaves.ID_USUARIO)
            preferencias.remove(Llaves.EMAIL)
        }
        Timber.d("Sesión limpiada")
    }
    
    /**
     * Limpia todas las preferencias.
     */
    suspend fun limpiarTodo() {
        context.dataStore.edit { preferencias ->
            preferencias.clear()
        }
        Timber.d("Todas las preferencias limpiadas")
    }
    
    /**
     * Flow reactivo del token.
     */
    val tokenFlow: Flow<String?> = context.dataStore.data.map { preferencias ->
        preferencias[Llaves.TOKEN]
    }
}
