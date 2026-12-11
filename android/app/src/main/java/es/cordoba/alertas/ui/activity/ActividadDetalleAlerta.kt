package es.cordoba.alertas.ui.activity

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PolygonOptions
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import es.cordoba.alertas.R
import es.cordoba.alertas.databinding.ActivityDetalleAlertaBinding
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.Constantes
import es.cordoba.alertas.repositorio.PreferenciasUsuario
import es.cordoba.alertas.viewmodel.ViewModelAlertas
import timber.log.Timber
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * Activity que muestra el detalle completo de una alerta.
 * 
 * Incluye información detallada, mapa de la zona afectada y recomendaciones.
 */
@AndroidEntryPoint
class ActividadDetalleAlerta : AppCompatActivity(), OnMapReadyCallback {
    
    private lateinit var binding: ActivityDetalleAlertaBinding
    private val viewModel: ViewModelAlertas by viewModels()
    
    @Inject
    lateinit var preferencias: PreferenciasUsuario
    
    private var googleMap: GoogleMap? = null
    private var alerta: Alerta? = null
    private var idAlerta: Long = -1
    
    companion object {
        const val EXTRA_ID_ALERTA = "id_alerta"
        const val EXTRA_ALERTA = "alerta"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityDetalleAlertaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Obtener ID de alerta o alerta completa del Intent
        idAlerta = intent.getLongExtra(EXTRA_ID_ALERTA, -1)
        alerta = intent.getParcelableExtra(EXTRA_ALERTA)
        
        configurarUI()
        configurarMapa()
        configurarObservadores()
        
        // Cargar datos
        if (alerta != null) {
            mostrarAlerta(alerta!!)
        } else if (idAlerta != -1L) {
            viewModel.cargarDetalleAlerta(idAlerta)
        } else {
            Timber.e("No se proporcionó ID de alerta ni alerta")
            finish()
        }
    }
    
    /**
     * Configura la interfaz de usuario.
     */
    private fun configurarUI() {
        // Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.detalle_alerta)
        }
        
        // Botón de confirmar lectura
        binding.botonConfirmarLectura.setOnClickListener {
            confirmarLectura()
        }
        
        // Botón de compartir
        binding.botonCompartir.setOnClickListener {
            compartirAlerta()
        }
    }
    
    /**
     * Configura el fragmento del mapa.
     */
    private fun configurarMapa() {
        val fragmentoMapa = supportFragmentManager
            .findFragmentById(R.id.mapa) as? SupportMapFragment
        
        fragmentoMapa?.getMapAsync(this)
    }
    
    /**
     * Configura los observadores del ViewModel.
     */
    private fun configurarObservadores() {
        // Observar estado de carga
        viewModel.cargando.observe(this) { cargando ->
            binding.progressBar.visibility = if (cargando) View.VISIBLE else View.GONE
        }
        
        // Observar alerta seleccionada
        viewModel.alertaSeleccionada.observe(this) { alertaObservada ->
            alertaObservada?.let {
                alerta = it
                mostrarAlerta(it)
            }
        }
        
        // Observar errores
        viewModel.error.observe(this) { mensaje ->
            mensaje?.let {
                mostrarError(it)
                viewModel.limpiarError()
            }
        }
    }
    
    /**
     * Muestra la información de la alerta en la UI.
     */
    private fun mostrarAlerta(alerta: Alerta) {
        binding.apply {
            // Título y nivel
            textViewTitulo.text = alerta.titulo
            textViewNivel.text = alerta.nivelRiesgo.obtenerNombre()
            textViewNivel.setBackgroundColor(Color.parseColor(alerta.codigoColor))
            
            // Tipo y zona
            textViewTipo.text = alerta.tipoAlerta.obtenerNombre()
            textViewZona.text = getString(R.string.zona_formato, alerta.nombreZona, alerta.municipio)
            
            // Fechas
            val formateador = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            textViewFechaEmision.text = formatearFecha(alerta.fechaEmision)
            textViewValidezHasta.text = formatearFecha(alerta.fechaFinValidez)
            
            // Estado
            val horasRestantes = calcularHorasRestantes(alerta.fechaFinValidez)
            textViewEstado.text = when {
                !alerta.activa -> getString(R.string.alerta_desactivada)
                horasRestantes <= 0 -> getString(R.string.alerta_expirada)
                horasRestantes == 1L -> getString(R.string.expira_1_hora)
                horasRestantes < 24 -> getString(R.string.expira_horas, horasRestantes)
                else -> getString(R.string.expira_dias, horasRestantes / 24)
            }
            
            // Mensaje completo
            textViewMensaje.text = alerta.mensaje
            
            // Recomendaciones
            if (!alerta.recomendaciones.isNullOrEmpty()) {
                textViewRecomendaciones.text = alerta.recomendaciones
                layoutRecomendaciones.visibility = View.VISIBLE
            } else {
                layoutRecomendaciones.visibility = View.GONE
            }
            
            // Indicador de criticidad
            if (alerta.esCritica()) {
                chipCritico.visibility = View.VISIBLE
                cardViewAlerta.setCardBackgroundColor(
                    resources.getColor(R.color.fondo_alerta_critica, null)
                )
            } else {
                chipCritico.visibility = View.GONE
            }
            
            // Estadísticas
            textViewUsuariosNotificados.text = alerta.usuariosNotificados.toString()
            textViewConfirmaciones.text = alerta.confirmacionesLectura.toString()
        }
        
        // Dibujar zona en el mapa si está listo
        googleMap?.let { dibujarZonaEnMapa(alerta) }
    }
    
    /**
     * Callback cuando el mapa está listo.
     */
    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        
        // Configurar mapa
        map.uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = false
        }
        
        // Dibujar zona si ya tenemos la alerta
        alerta?.let { dibujarZonaEnMapa(it) }
    }
    
    /**
     * Dibuja la zona afectada en el mapa.
     */
    private fun dibujarZonaEnMapa(alerta: Alerta) {
        googleMap?.let { mapa ->
            try {
                // Parsear GeoJSON (simplificado)
                val coordenadas = parsearCoordenadasGeoJSON(alerta.geometriaGeojson ?: "")
                
                if (coordenadas.isNotEmpty()) {
                    // Crear polígono
                    val opciones = PolygonOptions()
                        .addAll(coordenadas)
                        .strokeColor(Color.parseColor(alerta.codigoColor))
                        .strokeWidth(5f)
                        .fillColor(Color.parseColor(alerta.codigoColor).and(0x33FFFFFF))
                    
                    mapa.addPolygon(opciones)
                    
                    // Centrar mapa en el polígono
                    val centro = calcularCentro(coordenadas)
                    mapa.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(centro, Constantes.ZOOM_MAPA_DETALLE)
                    )
                } else {
                    // Si no hay coordenadas, centrar en Córdoba
                    val centroCordoba = LatLng(
                        Constantes.LATITUD_CENTRO_CORDOBA,
                        Constantes.LONGITUD_CENTRO_CORDOBA
                    )
                    mapa.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(centroCordoba, Constantes.ZOOM_MAPA_DEFAULT)
                    )
                }
            } catch (e: Exception) {
                Timber.e(e, "Error al dibujar zona en mapa")
            }
        }
    }
    
    /**
     * Parsea coordenadas desde GeoJSON (simplificado).
     */
    private fun parsearCoordenadasGeoJSON(geojson: String): List<LatLng> {
        val coordenadas = mutableListOf<LatLng>()
        
        try {
            // Extraer coordenadas con regex simple
            val patron = "\\[([+-]?\\d+\\.\\d+),\\s*([+-]?\\d+\\.\\d+)\\]".toRegex()
            val matches = patron.findAll(geojson)
            
            matches.forEach { match ->
                val lon = match.groupValues[1].toDouble()
                val lat = match.groupValues[2].toDouble()
                coordenadas.add(LatLng(lat, lon))
            }
        } catch (e: Exception) {
            Timber.e(e, "Error al parsear GeoJSON")
        }
        
        return coordenadas
    }
    
    /**
     * Calcula el centro de una lista de coordenadas.
     */
    private fun calcularCentro(coordenadas: List<LatLng>): LatLng {
        if (coordenadas.isEmpty()) {
            return LatLng(Constantes.LATITUD_CENTRO_CORDOBA, Constantes.LONGITUD_CENTRO_CORDOBA)
        }
        
        val latMedia = coordenadas.map { it.latitude }.average()
        val lonMedia = coordenadas.map { it.longitude }.average()
        
        return LatLng(latMedia, lonMedia)
    }
    
    /**
     * Confirma la lectura de la alerta.
     */
    private fun confirmarLectura() {
        alerta?.let { alertaActual ->
            kotlinx.coroutines.GlobalScope.launch {
                val idUsuario = preferencias.obtenerIdUsuario()
                
                if (idUsuario != null) {
                    viewModel.confirmarLecturaAlerta(alertaActual.idAlerta, idUsuario)
                    
                    runOnUiThread {
                        binding.botonConfirmarLectura.isEnabled = false
                        binding.botonConfirmarLectura.text = getString(R.string.lectura_confirmada)
                        mostrarMensaje(getString(R.string.lectura_confirmada_exitosamente))
                    }
                }
            }
        }
    }
    
    /**
     * Comparte la información de la alerta.
     */
    private fun compartirAlerta() {
        alerta?.let { alertaActual ->
            val textoCompartir = buildString {
                append("ðŸš¨ ${alertaActual.titulo}\n\n")
                append("ðŸ“ ${alertaActual.nombreZona}, ${alertaActual.municipio}\n")
                append("âš ï¸ Nivel: ${alertaActual.nivelRiesgo.obtenerNombre()}\n\n")
                append(alertaActual.mensaje)
                append("\n\n")
                append("Vía: Sistema de Alertas de Inundaciones - Córdoba")
            }
            
            val intent = android.content.Intent().apply {
                action = android.content.Intent.ACTION_SEND
                putExtra(android.content.Intent.EXTRA_TEXT, textoCompartir)
                type = "text/plain"
            }
            
            startActivity(
                android.content.Intent.createChooser(
                    intent,
                    getString(R.string.compartir_alerta)
                )
            )
        }
    }
    
    /**
     * Formatea una fecha para mostrar.
     */
    private fun formatearFecha(fechaString: String): String {
        return try {
            val fecha = LocalDateTime.parse(fechaString.substring(0, 19))
            val formateador = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            fecha.format(formateador)
        } catch (e: Exception) {
            fechaString
        }
    }
    
    /**
     * Calcula las horas restantes hasta una fecha.
     */
    private fun calcularHorasRestantes(fechaString: String): Long {
        return try {
            val fecha = LocalDateTime.parse(fechaString.substring(0, 19))
            val ahora = LocalDateTime.now()
            java.time.Duration.between(ahora, fecha).toHours()
        } catch (e: Exception) {
            0L
        }
    }
    
    /**
     * Muestra un mensaje de error.
     */
    private fun mostrarError(mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_LONG)
            .setAction(R.string.cerrar) { }
            .show()
    }
    
    /**
     * Muestra un mensaje informativo.
     */
    private fun mostrarMensaje(mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_SHORT).show()
    }
    
    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
