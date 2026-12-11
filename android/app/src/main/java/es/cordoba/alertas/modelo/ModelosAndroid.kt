package es.cordoba.alertas.modelo

import android.os.Parcelable
import androidx.room.Entity
import androidx.room.PrimaryKey
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo
import es.cordoba.alertas.modelo.enumeracion.TipoAlerta
import kotlinx.parcelize.Parcelize
import java.time.LocalDateTime

/**
 * Modelo de datos para Alerta.
 */
@Parcelize
@Entity(tableName = "alertas")
data class Alerta(
    @PrimaryKey
    val idAlerta: Long,
    val idZona: Int,
    val nombreZona: String,
    val municipio: String,
    val tipoAlerta: TipoAlerta,
    val nivelRiesgo: NivelRiesgo,
    val titulo: String,
    val mensaje: String,
    val recomendaciones: String?,
    val fechaEmision: String,
    val fechaInicioValidez: String,
    val fechaFinValidez: String,
    val activa: Boolean,
    val usuariosNotificados: Int,
    val confirmacionesLectura: Int,
    val codigoColor: String,
    val horasRestantes: Long
) : Parcelable {
    
    /**
     * Verifica si la alerta está vigente actualmente.
     */
    fun estaVigente(): Boolean {
        return activa && horasRestantes > 0
    }
    
    /**
     * Verifica si es una alerta crítica.
     */
    fun esCritica(): Boolean {
        return nivelRiesgo == NivelRiesgo.ROJO
    }
    
    /**
     * Obtiene un resumen breve de la alerta.
     */
    fun obtenerResumen(): String {
        return "$titulo - $municipio"
    }
}


// ============================================================================

package es.cordoba.alertas.modelo

import android.os.Parcelable
import androidx.room.Entity
import androidx.room.PrimaryKey
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgoBase
import es.cordoba.alertas.modelo.enumeracion.TipoZona
import kotlinx.parcelize.Parcelize

/**
 * Modelo de datos para Zona de Riesgo.
 */
@Parcelize
@Entity(tableName = "zonas_riesgo")
data class ZonaRiesgo(
    @PrimaryKey
    val idZona: Int,
    val nombreZona: String,
    val municipio: String,
    val tipoZona: TipoZona,
    val geometriaGeojson: String,
    val latitudCentro: Double,
    val longitudCentro: Double,
    val altitudMedia: Double?,
    val pendienteMedia: Double?,
    val superficieKm2: Double?,
    val poblacionEstimada: Int?,
    val nivelRiesgoBase: NivelRiesgoBase,
    val cuencaHidrografica: String,
    val activa: Boolean
) : Parcelable {
    
    /**
     * Verifica si la zona es de alto riesgo.
     */
    fun esAltoRiesgo(): Boolean {
        return nivelRiesgoBase == NivelRiesgoBase.ALTO ||
               nivelRiesgoBase == NivelRiesgoBase.MUY_ALTO
    }
    
    /**
     * Calcula la densidad de población.
     */
    fun calcularDensidadPoblacion(): Double {
        return if (poblacionEstimada != null && superficieKm2 != null && superficieKm2 > 0) {
            poblacionEstimada / superficieKm2
        } else {
            0.0
        }
    }
}


// ============================================================================

package es.cordoba.alertas.modelo

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Modelo de datos para Usuario.
 */
@Parcelize
data class Usuario(
    val idUsuario: Long,
    val nombre: String,
    val apellidos: String,
    val email: String,
    val telefono: String?,
    val latitud: Double?,
    val longitud: Double?,
    val municipio: String?,
    val notificacionesActivas: Boolean,
    val ubicacionCompartida: Boolean
) : Parcelable {
    
    /**
     * Obtiene el nombre completo del usuario.
     */
    fun nombreCompleto(): String {
        return "$nombre $apellidos"
    }
    
    /**
     * Verifica si tiene ubicación configurada.
     */
    fun tieneUbicacion(): Boolean {
        return latitud != null && longitud != null
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion

/**
 * Niveles de riesgo de inundación.
 */
enum class NivelRiesgo {
    VERDE,
    AMARILLO,
    NARANJA,
    ROJO;
    
    /**
     * Obtiene el nombre para mostrar en español.
     */
    fun obtenerNombre(): String {
        return when (this) {
            VERDE -> "Sin riesgo"
            AMARILLO -> "Riesgo bajo"
            NARANJA -> "Riesgo importante"
            ROJO -> "Riesgo extremo"
        }
    }
    
    /**
     * Obtiene el código de color hexadecimal.
     */
    fun obtenerColor(): String {
        return when (this) {
            VERDE -> "#4CAF50"
            AMARILLO -> "#FFC107"
            NARANJA -> "#FF9800"
            ROJO -> "#F44336"
        }
    }
    
    /**
     * Obtiene el valor numérico (0-3).
     */
    fun obtenerValorNumerico(): Int {
        return when (this) {
            VERDE -> 0
            AMARILLO -> 1
            NARANJA -> 2
            ROJO -> 3
        }
    }
    
    companion object {
        /**
         * Obtiene el nivel de riesgo desde un valor numérico.
         */
        fun desdeValorNumerico(valor: Int): NivelRiesgo {
            return when (valor) {
                0 -> VERDE
                1 -> AMARILLO
                2 -> NARANJA
                3 -> ROJO
                else -> VERDE
            }
        }
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion

/**
 * Tipos de alerta.
 */
enum class TipoAlerta {
    PREVENTIVA,
    ACTIVA,
    CRITICA;
    
    /**
     * Obtiene el nombre para mostrar en español.
     */
    fun obtenerNombre(): String {
        return when (this) {
            PREVENTIVA -> "Alerta preventiva"
            ACTIVA -> "Alerta activa"
            CRITICA -> "Alerta crítica"
        }
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion

/**
 * Niveles de riesgo base de una zona.
 */
enum class NivelRiesgoBase {
    BAJO,
    MEDIO,
    ALTO,
    MUY_ALTO;
    
    fun obtenerNombre(): String {
        return when (this) {
            BAJO -> "Riesgo bajo"
            MEDIO -> "Riesgo medio"
            ALTO -> "Riesgo alto"
            MUY_ALTO -> "Riesgo muy alto"
        }
    }
}


// ============================================================================

package es.cordoba.alertas.modelo.enumeracion

/**
 * Tipos de zona geográfica.
 */
enum class TipoZona {
    URBANA,
    RURAL,
    RIBERA,
    EMBALSE;
    
    fun obtenerNombre(): String {
        return when (this) {
            URBANA -> "Zona urbana"
            RURAL -> "Zona rural"
            RIBERA -> "Zona de ribera"
            EMBALSE -> "Zona de embalse"
        }
    }
}


// ============================================================================

package es.cordoba.alertas.modelo

/**
 * Constantes del sistema.
 */
object Constantes {
    
    // Límites geográficos de Córdoba
    const val LATITUD_MINIMA_CORDOBA = 37.0
    const val LATITUD_MAXIMA_CORDOBA = 38.7
    const val LONGITUD_MINIMA_CORDOBA = -5.6
    const val LONGITUD_MAXIMA_CORDOBA = -4.0
    
    // Coordenadas del centro de Córdoba
    const val LATITUD_CENTRO_CORDOBA = 37.8833
    const val LONGITUD_CENTRO_CORDOBA = -4.7833
    
    // Configuración de mapa
    const val ZOOM_MAPA_DEFAULT = 10f
    const val ZOOM_MAPA_DETALLE = 14f
    const val RADIO_BUSQUEDA_DEFAULT_KM = 10
    
    // Configuración de notificaciones
    const val CANAL_NOTIFICACIONES_GENERAL = "alertas_generales"
    const val CANAL_NOTIFICACIONES_CRITICAS = "alertas_criticas"
    
    // Intervalo de actualización de datos
    const val INTERVALO_ACTUALIZACION_MINUTOS = 30L
    
    // Preferencias
    const val NOMBRE_PREFERENCIAS = "preferencias_alertas"
    
    // Request codes
    const val REQUEST_CODE_UBICACION = 1001
    const val REQUEST_CODE_NOTIFICACIONES = 1002
}
