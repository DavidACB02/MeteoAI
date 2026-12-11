/**
 * ============================================================================
 * ACTIVIDAD DE HISTORIAL DE ALERTAS
 * Sistema de Alertas de Inundaciones - Córdoba
 * ============================================================================
 * 
 * Pantalla que muestra el historial completo de alertas recibidas por el usuario,
 * permitiendo filtrar por fecha, nivel de riesgo y zona.
 * 
 * Características:
 * - Lista paginada de alertas históricas
 * - Filtros por fecha, nivel y zona
 * - Búsqueda de alertas
 * - Exportación del historial
 * - Estadísticas de alertas
 * 
 * @author Sistema de Alertas Córdoba
 * @version 1.0.0
 * @since 2026
 */

package es.cordoba.alertas.ui.historial

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.paging.LoadState
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import es.cordoba.alertas.R
import es.cordoba.alertas.databinding.ActivityHistorialBinding
import es.cordoba.alertas.databinding.BottomSheetFiltrosBinding
import es.cordoba.alertas.databinding.DialogEstadisticasBinding
import es.cordoba.alertas.dominio.modelo.Alerta
import es.cordoba.alertas.dominio.modelo.NivelRiesgo
import es.cordoba.alertas.ui.detalle.ActividadDetalleAlerta
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * Activity que muestra el historial de alertas del usuario.
 */
@AndroidEntryPoint
class ActividadHistorial : AppCompatActivity() {

    // ============================================================================
    // PROPIEDADES
    // ============================================================================

    /** ViewBinding para acceso a vistas */
    private lateinit var binding: ActivityHistorialBinding

    /** ViewModel del historial */
    private val viewModel: ViewModelHistorial by viewModels()

    /** Adaptador de la lista de alertas */
    private lateinit var adaptadorAlertas: AdaptadorHistorialAlertas

    /** Formateador de fechas */
    private val formateadorFecha = SimpleDateFormat("dd/MM/yyyy", Locale("es", "ES"))

    /** Filtros actuales */
    private var filtroFechaInicio: Long? = null
    private var filtroFechaFin: Long? = null
    private var filtroNiveles: Set<NivelRiesgo> = emptySet()
    private var filtroZona: String? = null
    private var textoBusqueda: String = ""

    // ============================================================================
    // CICLO DE VIDA
    // ============================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistorialBinding.inflate(layoutInflater)
        setContentView(binding.root)

        configurarToolbar()
        configurarRecyclerView()
        configurarSwipeRefresh()
        configurarFiltrosRapidos()
        configurarFAB()
        observarEstado()
        observarAlertas()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_historial, menu)
        
        // Configurar búsqueda
        val itemBuscar = menu.findItem(R.id.accion_buscar)
        val searchView = itemBuscar.actionView as SearchView
        configurarBusqueda(searchView)
        
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressed()
                true
            }
            R.id.accion_filtrar -> {
                mostrarFiltrosAvanzados()
                true
            }
            R.id.accion_estadisticas -> {
                mostrarEstadisticas()
                true
            }
            R.id.accion_exportar -> {
                exportarHistorial()
                true
            }
            R.id.accion_limpiar_historial -> {
                mostrarDialogoLimpiarHistorial()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ============================================================================
    // CONFIGURACIÓN DE UI
    // ============================================================================

    /**
     * Configura la toolbar con navegación.
     */
    private fun configurarToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = getString(R.string.titulo_historial)
        }
    }

    /**
     * Configura el RecyclerView con el adaptador paginado.
     */
    private fun configurarRecyclerView() {
        adaptadorAlertas = AdaptadorHistorialAlertas(
            alClickar = { alerta -> navegarADetalle(alerta) },
            alClickarLargo = { alerta -> mostrarOpcionesAlerta(alerta) }
        )

        binding.recyclerViewHistorial.apply {
            layoutManager = LinearLayoutManager(this@ActividadHistorial)
            adapter = adaptadorAlertas.withLoadStateFooter(
                footer = CargaEstadoAdaptador { adaptadorAlertas.retry() }
            )
            
            // Listener para scroll infinito y mostrar/ocultar FAB
            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    if (dy > 0) {
                        binding.fabFiltros.hide()
                    } else if (dy < 0) {
                        binding.fabFiltros.show()
                    }
                }
            })
        }

        // Observar estados de carga
        adaptadorAlertas.addLoadStateListener { estadoCarga ->
            binding.swipeRefresh.isRefreshing = 
                estadoCarga.source.refresh is LoadState.Loading

            val estaVacio = estadoCarga.source.refresh is LoadState.NotLoading &&
                    adaptadorAlertas.itemCount == 0

            binding.layoutVacio.visibility = if (estaVacio) View.VISIBLE else View.GONE
            binding.recyclerViewHistorial.visibility = if (estaVacio) View.GONE else View.VISIBLE

            // Manejar errores
            val errorState = estadoCarga.source.refresh as? LoadState.Error
            errorState?.let {
                mostrarError(it.error.message ?: getString(R.string.error_cargar_historial))
            }
        }
    }

    /**
     * Configura el SwipeRefresh para actualizar la lista.
     */
    private fun configurarSwipeRefresh() {
        binding.swipeRefresh.apply {
            setColorSchemeResources(
                R.color.nivel_verde,
                R.color.nivel_amarillo,
                R.color.nivel_naranja,
                R.color.nivel_rojo
            )
            setOnRefreshListener {
                adaptadorAlertas.refresh()
            }
        }
    }

    /**
     * Configura los chips de filtros rápidos.
     */
    private fun configurarFiltrosRapidos() {
        binding.chipHoy.setOnCheckedChangeListener { _, marcado ->
            if (marcado) {
                aplicarFiltroHoy()
            } else {
                limpiarFiltroFecha()
            }
        }

        binding.chipSemana.setOnCheckedChangeListener { _, marcado ->
            if (marcado) {
                aplicarFiltroSemana()
            } else {
                limpiarFiltroFecha()
            }
        }

        binding.chipMes.setOnCheckedChangeListener { _, marcado ->
            if (marcado) {
                aplicarFiltroMes()
            } else {
                limpiarFiltroFecha()
            }
        }

        binding.chipVerde.setOnCheckedChangeListener { _, _ -> aplicarFiltroNiveles() }
        binding.chipAmarillo.setOnCheckedChangeListener { _, _ -> aplicarFiltroNiveles() }
        binding.chipNaranja.setOnCheckedChangeListener { _, _ -> aplicarFiltroNiveles() }
        binding.chipRojo.setOnCheckedChangeListener { _, _ -> aplicarFiltroNiveles() }

        binding.chipLimpiarFiltros.setOnClickListener {
            limpiarTodosFiltros()
        }
    }

    /**
     * Configura el FloatingActionButton para filtros avanzados.
     */
    private fun configurarFAB() {
        binding.fabFiltros.setOnClickListener {
            mostrarFiltrosAvanzados()
        }
    }

    /**
     * Configura la búsqueda en la toolbar.
     */
    private fun configurarBusqueda(searchView: SearchView) {
        searchView.queryHint = getString(R.string.hint_buscar_alertas)
        
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                query?.let {
                    textoBusqueda = it
                    aplicarFiltros()
                }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                textoBusqueda = newText ?: ""
                aplicarFiltros()
                return true
            }
        })
    }

    // ============================================================================
    // OBSERVADORES
    // ============================================================================

    /**
     * Observa el estado del ViewModel.
     */
    private fun observarEstado() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { estado ->
                    when (estado) {
                        is EstadoHistorial.Cargando -> {
                            binding.progressBar.visibility = View.VISIBLE
                        }
                        is EstadoHistorial.Exito -> {
                            binding.progressBar.visibility = View.GONE
                        }
                        is EstadoHistorial.Error -> {
                            binding.progressBar.visibility = View.GONE
                            mostrarError(estado.mensaje)
                        }
                        is EstadoHistorial.Inicial -> {
                            binding.progressBar.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    /**
     * Observa las alertas paginadas.
     */
    private fun observarAlertas() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.alertasPaginadas.collectLatest { pagingData ->
                    adaptadorAlertas.submitData(pagingData)
                }
            }
        }
    }

    // ============================================================================
    // FILTROS
    // ============================================================================

    /**
     * Aplica el filtro de hoy.
     */
    private fun aplicarFiltroHoy() {
        binding.chipSemana.isChecked = false
        binding.chipMes.isChecked = false
        
        val hoy = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        
        filtroFechaInicio = hoy.timeInMillis
        filtroFechaFin = System.currentTimeMillis()
        aplicarFiltros()
    }

    /**
     * Aplica el filtro de última semana.
     */
    private fun aplicarFiltroSemana() {
        binding.chipHoy.isChecked = false
        binding.chipMes.isChecked = false
        
        val haceSemana = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -7)
        }
        
        filtroFechaInicio = haceSemana.timeInMillis
        filtroFechaFin = System.currentTimeMillis()
        aplicarFiltros()
    }

    /**
     * Aplica el filtro de último mes.
     */
    private fun aplicarFiltroMes() {
        binding.chipHoy.isChecked = false
        binding.chipSemana.isChecked = false
        
        val haceMes = Calendar.getInstance().apply {
            add(Calendar.MONTH, -1)
        }
        
        filtroFechaInicio = haceMes.timeInMillis
        filtroFechaFin = System.currentTimeMillis()
        aplicarFiltros()
    }

    /**
     * Limpia el filtro de fecha.
     */
    private fun limpiarFiltroFecha() {
        filtroFechaInicio = null
        filtroFechaFin = null
        aplicarFiltros()
    }

    /**
     * Aplica el filtro de niveles de riesgo.
     */
    private fun aplicarFiltroNiveles() {
        val niveles = mutableSetOf<NivelRiesgo>()
        
        if (binding.chipVerde.isChecked) niveles.add(NivelRiesgo.VERDE)
        if (binding.chipAmarillo.isChecked) niveles.add(NivelRiesgo.AMARILLO)
        if (binding.chipNaranja.isChecked) niveles.add(NivelRiesgo.NARANJA)
        if (binding.chipRojo.isChecked) niveles.add(NivelRiesgo.ROJO)
        
        filtroNiveles = niveles
        aplicarFiltros()
    }

    /**
     * Limpia todos los filtros activos.
     */
    private fun limpiarTodosFiltros() {
        // Limpiar chips de fecha
        binding.chipHoy.isChecked = false
        binding.chipSemana.isChecked = false
        binding.chipMes.isChecked = false
        
        // Limpiar chips de nivel
        binding.chipVerde.isChecked = false
        binding.chipAmarillo.isChecked = false
        binding.chipNaranja.isChecked = false
        binding.chipRojo.isChecked = false
        
        // Limpiar variables de filtro
        filtroFechaInicio = null
        filtroFechaFin = null
        filtroNiveles = emptySet()
        filtroZona = null
        textoBusqueda = ""
        
        aplicarFiltros()
        mostrarMensaje(R.string.mensaje_filtros_limpiados)
    }

    /**
     * Aplica todos los filtros activos.
     */
    private fun aplicarFiltros() {
        viewModel.aplicarFiltros(
            fechaInicio = filtroFechaInicio,
            fechaFin = filtroFechaFin,
            niveles = filtroNiveles,
            zona = filtroZona,
            busqueda = textoBusqueda
        )
        
        // Mostrar/ocultar botón de limpiar filtros
        val hayFiltrosActivos = filtroFechaInicio != null || 
                filtroFechaFin != null ||
                filtroNiveles.isNotEmpty() || 
                filtroZona != null ||
                textoBusqueda.isNotEmpty()
        
        binding.chipLimpiarFiltros.visibility = 
            if (hayFiltrosActivos) View.VISIBLE else View.GONE
    }

    // ============================================================================
    // DIÁLOGOS
    // ============================================================================

    /**
     * Muestra el BottomSheet con filtros avanzados.
     */
    private fun mostrarFiltrosAvanzados() {
        val bottomSheet = BottomSheetDialog(this)
        val bindingFiltros = BottomSheetFiltrosBinding.inflate(layoutInflater)
        bottomSheet.setContentView(bindingFiltros.root)

        // Configurar selector de fecha inicio
        bindingFiltros.layoutFechaInicio.setOnClickListener {
            mostrarSelectorFecha(true) { fecha ->
                filtroFechaInicio = fecha
                bindingFiltros.textoFechaInicio.text = formateadorFecha.format(Date(fecha))
            }
        }

        // Configurar selector de fecha fin
        bindingFiltros.layoutFechaFin.setOnClickListener {
            mostrarSelectorFecha(false) { fecha ->
                filtroFechaFin = fecha
                bindingFiltros.textoFechaFin.text = formateadorFecha.format(Date(fecha))
            }
        }

        // Configurar selector de zona
        lifecycleScope.launch {
            val zonas = viewModel.obtenerZonasDisponibles()
            val adaptadorZonas = ArrayAdapter(
                this@ActividadHistorial,
                android.R.layout.simple_dropdown_item_1line,
                zonas
            )
            bindingFiltros.spinnerZona.setAdapter(adaptadorZonas)
        }

        bindingFiltros.spinnerZona.setOnItemClickListener { _, _, posicion, _ ->
            filtroZona = bindingFiltros.spinnerZona.adapter.getItem(posicion) as String
        }

        // Botón aplicar
        bindingFiltros.botonAplicar.setOnClickListener {
            aplicarFiltros()
            bottomSheet.dismiss()
        }

        // Botón limpiar
        bindingFiltros.botonLimpiar.setOnClickListener {
            limpiarTodosFiltros()
            bottomSheet.dismiss()
        }

        bottomSheet.show()
    }

    /**
     * Muestra el selector de fecha.
     */
    private fun mostrarSelectorFecha(esInicio: Boolean, alSeleccionar: (Long) -> Unit) {
        val restricciones = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointBackward.now())
            .build()

        val selector = MaterialDatePicker.Builder.datePicker()
            .setTitleText(
                if (esInicio) R.string.titulo_fecha_inicio
                else R.string.titulo_fecha_fin
            )
            .setCalendarConstraints(restricciones)
            .setSelection(
                if (esInicio) filtroFechaInicio ?: MaterialDatePicker.todayInUtcMilliseconds()
                else filtroFechaFin ?: MaterialDatePicker.todayInUtcMilliseconds()
            )
            .build()

        selector.addOnPositiveButtonClickListener { fechaSeleccionada ->
            alSeleccionar(fechaSeleccionada)
        }

        selector.show(supportFragmentManager, "selector_fecha")
    }

    /**
     * Muestra las estadísticas del historial.
     */
    private fun mostrarEstadisticas() {
        lifecycleScope.launch {
            val estadisticas = viewModel.obtenerEstadisticas()
            
            val bindingDialog = DialogEstadisticasBinding.inflate(layoutInflater)
            
            bindingDialog.textoTotalAlertas.text = estadisticas.totalAlertas.toString()
            bindingDialog.textoAlertasVerdes.text = estadisticas.alertasVerdes.toString()
            bindingDialog.textoAlertasAmarillas.text = estadisticas.alertasAmarillas.toString()
            bindingDialog.textoAlertasNaranjas.text = estadisticas.alertasNaranjas.toString()
            bindingDialog.textoAlertasRojas.text = estadisticas.alertasRojas.toString()
            bindingDialog.textoUltimaAlerta.text = estadisticas.ultimaAlertaTexto
            bindingDialog.textoZonaMasFrecuente.text = estadisticas.zonaMasFrecuente
            
            // Configurar gráfico de barras
            configurarGraficoEstadisticas(bindingDialog, estadisticas)
            
            MaterialAlertDialogBuilder(this@ActividadHistorial)
                .setTitle(R.string.titulo_estadisticas)
                .setView(bindingDialog.root)
                .setPositiveButton(R.string.cerrar, null)
                .show()
        }
    }

    /**
     * Configura el gráfico de estadísticas.
     */
    private fun configurarGraficoEstadisticas(
        bindingDialog: DialogEstadisticasBinding,
        estadisticas: EstadisticasHistorial
    ) {
        val total = estadisticas.totalAlertas.toFloat().coerceAtLeast(1f)
        
        val pesoVerde = estadisticas.alertasVerdes / total
        val pesoAmarillo = estadisticas.alertasAmarillas / total
        val pesoNaranja = estadisticas.alertasNaranjas / total
        val pesoRojo = estadisticas.alertasRojas / total
        
        bindingDialog.barraVerde.layoutParams = 
            (bindingDialog.barraVerde.layoutParams as android.widget.LinearLayout.LayoutParams)
                .apply { weight = pesoVerde }
        bindingDialog.barraAmarilla.layoutParams = 
            (bindingDialog.barraAmarilla.layoutParams as android.widget.LinearLayout.LayoutParams)
                .apply { weight = pesoAmarillo }
        bindingDialog.barraNaranja.layoutParams = 
            (bindingDialog.barraNaranja.layoutParams as android.widget.LinearLayout.LayoutParams)
                .apply { weight = pesoNaranja }
        bindingDialog.barraRoja.layoutParams = 
            (bindingDialog.barraRoja.layoutParams as android.widget.LinearLayout.LayoutParams)
                .apply { weight = pesoRojo }
    }

    /**
     * Muestra las opciones para una alerta específica.
     */
    private fun mostrarOpcionesAlerta(alerta: Alerta) {
        val opciones = arrayOf(
            getString(R.string.opcion_ver_detalle),
            getString(R.string.opcion_ver_en_mapa),
            getString(R.string.opcion_compartir),
            getString(R.string.opcion_eliminar)
        )

        MaterialAlertDialogBuilder(this)
            .setTitle(alerta.titulo)
            .setItems(opciones) { _, indice ->
                when (indice) {
                    0 -> navegarADetalle(alerta)
                    1 -> verEnMapa(alerta)
                    2 -> compartirAlerta(alerta)
                    3 -> confirmarEliminarAlerta(alerta)
                }
            }
            .show()
    }

    /**
     * Muestra diálogo para confirmar limpieza del historial.
     */
    private fun mostrarDialogoLimpiarHistorial() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_limpiar_historial)
            .setMessage(R.string.mensaje_limpiar_historial)
            .setIcon(R.drawable.ic_advertencia)
            .setPositiveButton(R.string.limpiar) { _, _ ->
                limpiarHistorial()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    /**
     * Muestra diálogo para confirmar eliminación de alerta.
     */
    private fun confirmarEliminarAlerta(alerta: Alerta) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_eliminar_alerta)
            .setMessage(R.string.mensaje_eliminar_alerta)
            .setPositiveButton(R.string.eliminar) { _, _ ->
                eliminarAlerta(alerta)
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    // ============================================================================
    // ACCIONES
    // ============================================================================

    /**
     * Navega a la pantalla de detalle de alerta.
     */
    private fun navegarADetalle(alerta: Alerta) {
        val intent = Intent(this, ActividadDetalleAlerta::class.java).apply {
            putExtra(ActividadDetalleAlerta.EXTRA_ID_ALERTA, alerta.id)
        }
        startActivity(intent)
    }

    /**
     * Muestra la alerta en el mapa.
     */
    private fun verEnMapa(alerta: Alerta) {
        // TODO: Implementar navegación al mapa con la zona marcada
        mostrarMensaje(R.string.mensaje_proximamente)
    }

    /**
     * Comparte la información de la alerta.
     */
    private fun compartirAlerta(alerta: Alerta) {
        val texto = getString(
            R.string.texto_compartir_alerta,
            alerta.titulo,
            alerta.descripcion,
            alerta.zona,
            formateadorFecha.format(Date(alerta.fechaCreacion))
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.titulo_compartir)))
    }

    /**
     * Elimina una alerta del historial local.
     */
    private fun eliminarAlerta(alerta: Alerta) {
        lifecycleScope.launch {
            viewModel.eliminarAlerta(alerta)
            mostrarMensaje(R.string.mensaje_alerta_eliminada)
        }
    }

    /**
     * Limpia todo el historial local.
     */
    private fun limpiarHistorial() {
        lifecycleScope.launch {
            viewModel.limpiarHistorial()
            mostrarMensaje(R.string.mensaje_historial_limpiado)
        }
    }

    /**
     * Exporta el historial a un archivo CSV.
     */
    private fun exportarHistorial() {
        lifecycleScope.launch {
            try {
                val archivo = viewModel.exportarHistorialCSV(cacheDir)
                compartirArchivo(archivo)
            } catch (e: Exception) {
                mostrarError(getString(R.string.error_exportar_historial))
            }
        }
    }

    /**
     * Comparte un archivo exportado.
     */
    private fun compartirArchivo(archivo: File) {
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            archivo
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        startActivity(Intent.createChooser(intent, getString(R.string.titulo_exportar)))
    }

    // ============================================================================
    // UTILIDADES
    // ============================================================================

    /**
     * Muestra un mensaje Toast.
     */
    private fun mostrarMensaje(mensajeResId: Int) {
        Toast.makeText(this, mensajeResId, Toast.LENGTH_SHORT).show()
    }

    /**
     * Muestra un mensaje de error.
     */
    private fun mostrarError(mensaje: String) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }
}

// ============================================================================
// CLASES AUXILIARES
// ============================================================================

/**
 * Estado del historial para el ViewModel.
 */
sealed class EstadoHistorial {
    object Inicial : EstadoHistorial()
    object Cargando : EstadoHistorial()
    object Exito : EstadoHistorial()
    data class Error(val mensaje: String) : EstadoHistorial()
}

/**
 * Modelo de estadísticas del historial.
 */
data class EstadisticasHistorial(
    val totalAlertas: Int,
    val alertasVerdes: Int,
    val alertasAmarillas: Int,
    val alertasNaranjas: Int,
    val alertasRojas: Int,
    val ultimaAlertaTexto: String,
    val zonaMasFrecuente: String
)
