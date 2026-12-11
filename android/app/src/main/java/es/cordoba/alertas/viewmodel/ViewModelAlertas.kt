package es.cordoba.alertas.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.ZonaRiesgo
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo
import es.cordoba.alertas.repositorio.RepositorioAlertas
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * ViewModel para gestión de alertas.
 * 
 * Maneja el estado de las alertas y zonas de riesgo, proporcionando
 * LiveData observables para la UI.
 */
@HiltViewModel
class ViewModelAlertas @Inject constructor(
    private val repositorioAlertas: RepositorioAlertas
) : ViewModel() {
    
    // LiveData para alertas activas
    private val _alertasActivas = MutableLiveData<List<Alerta>>()
    val alertasActivas: LiveData<List<Alerta>> = _alertasActivas
    
    // LiveData para zonas de riesgo
    private val _zonasRiesgo = MutableLiveData<List<ZonaRiesgo>>()
    val zonasRiesgo: LiveData<List<ZonaRiesgo>> = _zonasRiesgo
    
    // LiveData para estado de carga
    private val _cargando = MutableLiveData<Boolean>()
    val cargando: LiveData<Boolean> = _cargando
    
    // LiveData para errores
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    // LiveData para ubicación actual
    private val _ubicacionActual = MutableLiveData<Pair<Double, Double>?>()
    val ubicacionActual: LiveData<Pair<Double, Double>?> = _ubicacionActual
    
    // LiveData para alerta seleccionada
    private val _alertaSeleccionada = MutableLiveData<Alerta?>()
    val alertaSeleccionada: LiveData<Alerta?> = _alertaSeleccionada
    
    // LiveData para contador de alertas críticas
    private val _alertasCriticas = MutableLiveData<Int>()
    val alertasCriticas: LiveData<Int> = _alertasCriticas
    
    init {
        Timber.d("ViewModelAlertas inicializado")
    }
    
    /**
     * Carga todas las alertas activas de la provincia.
     */
    fun cargarAlertasActivas() {
        viewModelScope.launch {
            try {
                _cargando.value = true
                _error.value = null
                
                Timber.d("Cargando alertas activas...")
                
                val alertas = repositorioAlertas.obtenerAlertasActivas()
                _alertasActivas.value = alertas
                
                // Actualizar contador de alertas críticas
                val criticas = alertas.count { it.nivelRiesgo == NivelRiesgo.ROJO }
                _alertasCriticas.value = criticas
                
                Timber.d("${alertas.size} alertas cargadas (${criticas} críticas)")
                
            } catch (e: Exception) {
                Timber.e(e, "Error al cargar alertas activas")
                _error.value = "No se pudieron cargar las alertas. Verifica tu conexión."
                _alertasActivas.value = emptyList()
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Carga alertas cercanas a una ubicación específica.
     *
     * @param latitud Latitud del usuario
     * @param longitud Longitud del usuario
     * @param radioKm Radio de búsqueda en kilómetros
     */
    fun cargarAlertasCercanas(latitud: Double, longitud: Double, radioKm: Int = 10) {
        viewModelScope.launch {
            try {
                _cargando.value = true
                _error.value = null
                
                Timber.d("Cargando alertas cercanas a ($latitud, $longitud) radio ${radioKm}km")
                
                val alertas = repositorioAlertas.obtenerAlertasCercanas(latitud, longitud, radioKm)
                _alertasActivas.value = alertas
                
                // Actualizar contador de alertas críticas
                val criticas = alertas.count { it.nivelRiesgo == NivelRiesgo.ROJO }
                _alertasCriticas.value = criticas
                
                Timber.d("${alertas.size} alertas cercanas encontradas")
                
            } catch (e: Exception) {
                Timber.e(e, "Error al cargar alertas cercanas")
                _error.value = "No se pudieron cargar las alertas cercanas."
                _alertasActivas.value = emptyList()
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Carga las zonas de riesgo de la provincia.
     */
    fun cargarZonasRiesgo() {
        viewModelScope.launch {
            try {
                _cargando.value = true
                
                Timber.d("Cargando zonas de riesgo...")
                
                val zonas = repositorioAlertas.obtenerZonasRiesgo()
                _zonasRiesgo.value = zonas
                
                Timber.d("${zonas.size} zonas de riesgo cargadas")
                
            } catch (e: Exception) {
                Timber.e(e, "Error al cargar zonas de riesgo")
                _error.value = "No se pudieron cargar las zonas de riesgo."
                _zonasRiesgo.value = emptyList()
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Obtiene el detalle de una alerta específica.
     *
     * @param idAlerta ID de la alerta
     */
    fun cargarDetalleAlerta(idAlerta: Long) {
        viewModelScope.launch {
            try {
                _cargando.value = true
                _error.value = null
                
                Timber.d("Cargando detalle de alerta ID: $idAlerta")
                
                val alerta = repositorioAlertas.obtenerAlertaPorId(idAlerta)
                _alertaSeleccionada.value = alerta
                
                Timber.d("Detalle de alerta cargado: ${alerta.titulo}")
                
            } catch (e: Exception) {
                Timber.e(e, "Error al cargar detalle de alerta")
                _error.value = "No se pudo cargar el detalle de la alerta."
                _alertaSeleccionada.value = null
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Confirma la lectura de una alerta por parte del usuario.
     *
     * @param idAlerta ID de la alerta
     * @param idUsuario ID del usuario
     */
    fun confirmarLecturaAlerta(idAlerta: Long, idUsuario: Long) {
        viewModelScope.launch {
            try {
                Timber.d("Confirmando lectura de alerta $idAlerta por usuario $idUsuario")
                
                repositorioAlertas.confirmarLecturaAlerta(idAlerta, idUsuario)
                
                Timber.d("Lectura confirmada exitosamente")
                
            } catch (e: Exception) {
                Timber.e(e, "Error al confirmar lectura de alerta")
                // No mostramos error al usuario ya que no es crítico
            }
        }
    }
    
    /**
     * Actualiza la ubicación actual del usuario.
     *
     * @param latitud Latitud
     * @param longitud Longitud
     */
    fun actualizarUbicacion(latitud: Double, longitud: Double) {
        Timber.d("Actualizando ubicación: ($latitud, $longitud)")
        _ubicacionActual.value = Pair(latitud, longitud)
        
        // Recargar alertas con la nueva ubicación
        cargarAlertasCercanas(latitud, longitud)
    }
    
    /**
     * Filtra alertas por nivel de riesgo.
     *
     * @param nivel Nivel de riesgo a filtrar
     */
    fun filtrarPorNivelRiesgo(nivel: NivelRiesgo?) {
        val alertasActuales = _alertasActivas.value ?: return
        
        if (nivel == null) {
            // Sin filtro, mostrar todas
            return
        }
        
        val alertasFiltradas = alertasActuales.filter { it.nivelRiesgo == nivel }
        _alertasActivas.value = alertasFiltradas
        
        Timber.d("Alertas filtradas por nivel $nivel: ${alertasFiltradas.size}")
    }
    
    /**
     * Ordena las alertas por nivel de riesgo (críticas primero).
     */
    fun ordenarPorCriticidad() {
        val alertasActuales = _alertasActivas.value ?: return
        
        val alertasOrdenadas = alertasActuales.sortedByDescending { 
            when (it.nivelRiesgo) {
                NivelRiesgo.ROJO -> 4
                NivelRiesgo.NARANJA -> 3
                NivelRiesgo.AMARILLO -> 2
                NivelRiesgo.VERDE -> 1
            }
        }
        
        _alertasActivas.value = alertasOrdenadas
        
        Timber.d("Alertas ordenadas por criticidad")
    }
    
    /**
     * Obtiene las alertas del historial de un usuario.
     *
     * @param idUsuario ID del usuario
     * @param limite Número máximo de alertas
     */
    fun cargarHistorialUsuario(idUsuario: Long, limite: Int = 50) {
        viewModelScope.launch {
            try {
                _cargando.value = true
                _error.value = null
                
                Timber.d("Cargando historial de usuario $idUsuario (límite: $limite)")
                
                val historial = repositorioAlertas.obtenerHistorialUsuario(idUsuario, limite)
                _alertasActivas.value = historial
                
                Timber.d("${historial.size} alertas en el historial")
                
            } catch (e: Exception) {
                Timber.e(e, "Error al cargar historial de usuario")
                _error.value = "No se pudo cargar el historial de alertas."
                _alertasActivas.value = emptyList()
            } finally {
                _cargando.value = false
            }
        }
    }
    
    /**
     * Limpia el error actual.
     */
    fun limpiarError() {
        _error.value = null
    }
    
    /**
     * Limpia la alerta seleccionada.
     */
    fun limpiarAlertaSeleccionada() {
        _alertaSeleccionada.value = null
    }
    
    /**
     * Verifica si hay alertas críticas activas.
     *
     * @return true si hay al menos una alerta crítica
     */
    fun hayAlertasCriticas(): Boolean {
        return (_alertasCriticas.value ?: 0) > 0
    }
    
    /**
     * Obtiene el nivel de riesgo máximo de las alertas activas.
     *
     * @return Nivel de riesgo máximo o null si no hay alertas
     */
    fun obtenerNivelRiesgoMaximo(): NivelRiesgo? {
        val alertas = _alertasActivas.value ?: return null
        
        if (alertas.isEmpty()) return null
        
        return alertas.maxOfOrNull { alerta ->
            when (alerta.nivelRiesgo) {
                NivelRiesgo.ROJO -> 4
                NivelRiesgo.NARANJA -> 3
                NivelRiesgo.AMARILLO -> 2
                NivelRiesgo.VERDE -> 1
            }
        }?.let { nivel ->
            when (nivel) {
                4 -> NivelRiesgo.ROJO
                3 -> NivelRiesgo.NARANJA
                2 -> NivelRiesgo.AMARILLO
                else -> NivelRiesgo.VERDE
            }
        }
    }
    
    /**
     * Recarga todos los datos (alertas y zonas).
     */
    fun recargarTodo() {
        Timber.d("Recargando todos los datos")
        
        val ubicacion = _ubicacionActual.value
        if (ubicacion != null) {
            cargarAlertasCercanas(ubicacion.first, ubicacion.second)
        } else {
            cargarAlertasActivas()
        }
        
        cargarZonasRiesgo()
    }
    
    override fun onCleared() {
        super.onCleared()
        Timber.d("ViewModelAlertas limpiado")
    }
}
