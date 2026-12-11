/**
 * ============================================================================
 * VIEWMODEL DE HISTORIAL
 * Sistema de Alertas de Inundaciones - Córdoba
 * ============================================================================
 * 
 * ViewModel que gestiona la lógica de negocio para la pantalla de historial,
 * incluyendo paginación, filtros, estadísticas y exportación.
 * 
 * @author Sistema de Alertas Córdoba
 * @version 1.0.0
 * @since 2026
 */

package es.cordoba.alertas.ui.historial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.*
import dagger.hilt.android.lifecycle.HiltViewModel
import es.cordoba.alertas.datos.local.dao.DaoAlertas
import es.cordoba.alertas.datos.local.entidad.EntidadAlerta
import es.cordoba.alertas.dominio.modelo.Alerta
import es.cordoba.alertas.dominio.modelo.NivelRiesgo
import es.cordoba.alertas.dominio.repositorio.RepositorioAlertas
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

/**
 * ViewModel para la pantalla de historial de alertas.
 * Implementa paginación con Room y filtros dinámicos.
 */
@HiltViewModel
class ViewModelHistorial @Inject constructor(
    private val repositorioAlertas: RepositorioAlertas,
    private val daoAlertas: DaoAlertas
) : ViewModel() {

    // ============================================================================
    // ESTADO
    // ============================================================================

    /** Estado actual de la pantalla */
    private val _estado = MutableStateFlow<EstadoHistorial>(EstadoHistorial.Inicial)
    val estado: StateFlow<EstadoHistorial> = _estado.asStateFlow()

    /** Filtros actuales */
    private val _filtros = MutableStateFlow(FiltrosHistorial())
    val filtros: StateFlow<FiltrosHistorial> = _filtros.asStateFlow()

    /** Formateador de fechas */
    private val formateadorFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "ES"))

    // ============================================================================
    // PAGINACIÓN
    // ============================================================================

    /**
     * Flow de alertas paginadas con filtros aplicados.
     * Se actualiza automáticamente cuando cambian los filtros.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val alertasPaginadas: Flow<PagingData<Alerta>> = _filtros.flatMapLatest { filtros ->
        Pager(
            config = PagingConfig(
                pageSize = TAMANO_PAGINA,
                prefetchDistance = DISTANCIA_PRECARGA,
                enablePlaceholders = false,
                initialLoadSize = TAMANO_PAGINA * 2
            ),
            pagingSourceFactory = {
                daoAlertas.obtenerAlertasPaginadas(
                    fechaInicio = filtros.fechaInicio,
                    fechaFin = filtros.fechaFin,
                    niveles = filtros.niveles.map { it.ordinal },
                    zona = filtros.zona,
                    busqueda = filtros.busqueda?.let { "%$it%" }
                )
            }
        ).flow.map { pagingData ->
            pagingData.map { entidad -> entidad.aModelo() }
        }
    }.cachedIn(viewModelScope)

    // ============================================================================
    // MÉTODOS PÚBLICOS
    // ============================================================================

    /**
     * Aplica nuevos filtros al historial.
     * 
     * @param fechaInicio Timestamp de fecha inicio (null = sin límite)
     * @param fechaFin Timestamp de fecha fin (null = sin límite)
     * @param niveles Conjunto de niveles de riesgo a mostrar
     * @param zona Nombre de la zona a filtrar (null = todas)
     * @param busqueda Texto de búsqueda (null = sin búsqueda)
     */
    fun aplicarFiltros(
        fechaInicio: Long? = null,
        fechaFin: Long? = null,
        niveles: Set<NivelRiesgo> = emptySet(),
        zona: String? = null,
        busqueda: String? = null
    ) {
        _filtros.value = FiltrosHistorial(
            fechaInicio = fechaInicio,
            fechaFin = fechaFin,
            niveles = niveles,
            zona = zona,
            busqueda = busqueda
        )
    }

    /**
     * Limpia todos los filtros activos.
     */
    fun limpiarFiltros() {
        _filtros.value = FiltrosHistorial()
    }

    /**
     * Elimina una alerta del historial local.
     * 
     * @param alerta Alerta a eliminar
     */
    fun eliminarAlerta(alerta: Alerta) {
        viewModelScope.launch {
            try {
                _estado.value = EstadoHistorial.Cargando
                daoAlertas.eliminarPorId(alerta.id)
                _estado.value = EstadoHistorial.Exito
            } catch (e: Exception) {
                _estado.value = EstadoHistorial.Error(
                    e.message ?: "Error al eliminar alerta"
                )
            }
        }
    }

    /**
     * Limpia todo el historial de alertas local.
     */
    fun limpiarHistorial() {
        viewModelScope.launch {
            try {
                _estado.value = EstadoHistorial.Cargando
                daoAlertas.eliminarTodas()
                _estado.value = EstadoHistorial.Exito
            } catch (e: Exception) {
                _estado.value = EstadoHistorial.Error(
                    e.message ?: "Error al limpiar historial"
                )
            }
        }
    }

    /**
     * Obtiene la lista de zonas disponibles para filtrar.
     * 
     * @return Lista de nombres de zonas únicas
     */
    suspend fun obtenerZonasDisponibles(): List<String> {
        return try {
            daoAlertas.obtenerZonasUnicas()
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Calcula las estadísticas del historial de alertas.
     * 
     * @return Objeto con estadísticas calculadas
     */
    suspend fun obtenerEstadisticas(): EstadisticasHistorial {
        return try {
            val totalAlertas = daoAlertas.contarTodas()
            val alertasVerdes = daoAlertas.contarPorNivel(NivelRiesgo.VERDE.ordinal)
            val alertasAmarillas = daoAlertas.contarPorNivel(NivelRiesgo.AMARILLO.ordinal)
            val alertasNaranjas = daoAlertas.contarPorNivel(NivelRiesgo.NARANJA.ordinal)
            val alertasRojas = daoAlertas.contarPorNivel(NivelRiesgo.ROJO.ordinal)
            
            val ultimaAlerta = daoAlertas.obtenerUltima()
            val ultimaAlertaTexto = ultimaAlerta?.let {
                formateadorFecha.format(Date(it.fechaCreacion))
            } ?: "Sin alertas"
            
            val zonaMasFrecuente = daoAlertas.obtenerZonaMasFrecuente() ?: "N/A"
            
            EstadisticasHistorial(
                totalAlertas = totalAlertas,
                alertasVerdes = alertasVerdes,
                alertasAmarillas = alertasAmarillas,
                alertasNaranjas = alertasNaranjas,
                alertasRojas = alertasRojas,
                ultimaAlertaTexto = ultimaAlertaTexto,
                zonaMasFrecuente = zonaMasFrecuente
            )
        } catch (e: Exception) {
            EstadisticasHistorial(
                totalAlertas = 0,
                alertasVerdes = 0,
                alertasAmarillas = 0,
                alertasNaranjas = 0,
                alertasRojas = 0,
                ultimaAlertaTexto = "Error",
                zonaMasFrecuente = "Error"
            )
        }
    }

    /**
     * Exporta el historial de alertas a un archivo CSV.
     * 
     * @param directorio Directorio donde guardar el archivo
     * @return Archivo CSV generado
     */
    suspend fun exportarHistorialCSV(directorio: File): File {
        _estado.value = EstadoHistorial.Cargando
        
        return try {
            val alertas = daoAlertas.obtenerTodas()
            val nombreArchivo = "historial_alertas_${System.currentTimeMillis()}.csv"
            val archivo = File(directorio, nombreArchivo)
            
            FileWriter(archivo).use { escritor ->
                // Escribir cabecera
                escritor.append("ID,Título,Descripción,Nivel,Zona,Municipio,")
                escritor.append("Latitud,Longitud,Fecha Creación,Fecha Fin Validez\n")
                
                // Escribir datos
                alertas.forEach { alerta ->
                    escritor.append(escaparCSV(alerta.id.toString()))
                    escritor.append(",")
                    escritor.append(escaparCSV(alerta.titulo))
                    escritor.append(",")
                    escritor.append(escaparCSV(alerta.descripcion))
                    escritor.append(",")
                    escritor.append(escaparCSV(NivelRiesgo.values()[alerta.nivelRiesgo].name))
                    escritor.append(",")
                    escritor.append(escaparCSV(alerta.zona))
                    escritor.append(",")
                    escritor.append(escaparCSV(alerta.municipio ?: ""))
                    escritor.append(",")
                    escritor.append(alerta.latitud?.toString() ?: "")
                    escritor.append(",")
                    escritor.append(alerta.longitud?.toString() ?: "")
                    escritor.append(",")
                    escritor.append(formateadorFecha.format(Date(alerta.fechaCreacion)))
                    escritor.append(",")
                    escritor.append(
                        alerta.fechaFinValidez?.let { formateadorFecha.format(Date(it)) } ?: ""
                    )
                    escritor.append("\n")
                }
            }
            
            _estado.value = EstadoHistorial.Exito
            archivo
        } catch (e: Exception) {
            _estado.value = EstadoHistorial.Error(
                e.message ?: "Error al exportar historial"
            )
            throw e
        }
    }

    /**
     * Obtiene el conteo de alertas por nivel para el período especificado.
     * 
     * @param fechaInicio Inicio del período
     * @param fechaFin Fin del período
     * @return Mapa con conteos por nivel
     */
    suspend fun obtenerConteoPorNivel(
        fechaInicio: Long,
        fechaFin: Long
    ): Map<NivelRiesgo, Int> {
        return try {
            NivelRiesgo.values().associateWith { nivel ->
                daoAlertas.contarPorNivelYFechas(
                    nivel = nivel.ordinal,
                    fechaInicio = fechaInicio,
                    fechaFin = fechaFin
                )
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /**
     * Obtiene alertas por zona y período.
     * 
     * @param zona Nombre de la zona
     * @param fechaInicio Inicio del período (opcional)
     * @param fechaFin Fin del período (opcional)
     * @return Lista de alertas
     */
    suspend fun obtenerAlertasPorZona(
        zona: String,
        fechaInicio: Long? = null,
        fechaFin: Long? = null
    ): List<Alerta> {
        return try {
            daoAlertas.obtenerPorZonaYFechas(
                zona = zona,
                fechaInicio = fechaInicio ?: 0L,
                fechaFin = fechaFin ?: System.currentTimeMillis()
            ).map { it.aModelo() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    // ============================================================================
    // MÉTODOS PRIVADOS
    // ============================================================================

    /**
     * Escapa un valor para formato CSV.
     */
    private fun escaparCSV(valor: String): String {
        return if (valor.contains(",") || valor.contains("\"") || valor.contains("\n")) {
            "\"${valor.replace("\"", "\"\"")}\""
        } else {
            valor
        }
    }

    // ============================================================================
    // CONSTANTES
    // ============================================================================

    companion object {
        /** Tamaño de página para paginación */
        private const val TAMANO_PAGINA = 20
        
        /** Distancia de precarga */
        private const val DISTANCIA_PRECARGA = 5
    }
}

// ============================================================================
// CLASES DE DATOS
// ============================================================================

/**
 * Modelo de filtros para el historial.
 */
data class FiltrosHistorial(
    val fechaInicio: Long? = null,
    val fechaFin: Long? = null,
    val niveles: Set<NivelRiesgo> = emptySet(),
    val zona: String? = null,
    val busqueda: String? = null
) {
    /**
     * Indica si hay algún filtro activo.
     */
    val tieneFilrtosActivos: Boolean
        get() = fechaInicio != null || 
                fechaFin != null || 
                niveles.isNotEmpty() || 
                zona != null || 
                !busqueda.isNullOrBlank()
}

/**
 * Extensión para convertir EntidadAlerta a modelo de dominio.
 */
private fun EntidadAlerta.aModelo(): Alerta {
    return Alerta(
        id = this.id,
        titulo = this.titulo,
        descripcion = this.descripcion,
        nivelRiesgo = NivelRiesgo.values()[this.nivelRiesgo],
        zona = this.zona,
        municipio = this.municipio,
        latitud = this.latitud,
        longitud = this.longitud,
        fechaCreacion = this.fechaCreacion,
        fechaFinValidez = this.fechaFinValidez,
        activa = this.activa,
        leida = this.leida
    )
}
