package es.cordoba.alertas

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import es.cordoba.alertas.adaptador.AdaptadorAlertas
import es.cordoba.alertas.databinding.ActivityMainBinding
import es.cordoba.alertas.modelo.Alerta
import es.cordoba.alertas.modelo.ZonaRiesgo
import es.cordoba.alertas.modelo.enumeracion.NivelRiesgo
import es.cordoba.alertas.util.Constantes
import es.cordoba.alertas.util.UtilidadesFormato
import es.cordoba.alertas.viewmodel.ViewModelPrincipal
import timber.log.Timber

/**
 * Activity principal de la aplicación de alertas de inundaciones.
 * 
 * Muestra un mapa de Google Maps con las zonas de riesgo, las alertas activas
 * y la ubicación actual del usuario. Gestiona permisos de ubicación y
 * notificaciones.
 */
class ActividadPrincipal : AppCompatActivity(), OnMapReadyCallback {
    
    // View Binding
    private lateinit var binding: ActivityMainBinding
    
    // ViewModel
    private lateinit var viewModel: ViewModelPrincipal
    
    // Mapa de Google
    private var mapa: GoogleMap? = null
    
    // Proveedor de ubicación
    private lateinit var proveedorUbicacion: FusedLocationProviderClient
    
    // Ubicación actual del usuario
    private var ubicacionActual: Location? = null
    
    // Adaptador para lista de alertas
    private lateinit var adaptadorAlertas: AdaptadorAlertas
    
    // Launcher para solicitar permisos de ubicación
    private val solicitadorPermisosUbicacion = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        when {
            permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true -> {
                // Permiso de ubicación precisa concedido
                Timber.d("Permiso de ubicación precisa concedido")
                obtenerUbicacionActual()
            }
            permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true -> {
                // Permiso de ubicación aproximada concedido
                Timber.d("Permiso de ubicación aproximada concedido")
                obtenerUbicacionActual()
            }
            else -> {
                // Permisos denegados
                Timber.w("Permisos de ubicación denegados")
                mostrarDialogoPermisosUbicacion()
            }
        }
    }
    
    // Launcher para solicitar permisos de notificaciones (Android 13+)
    private val solicitadorPermisosNotificaciones = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            Timber.d("Permiso de notificaciones concedido")
            viewModel.registrarTokenFCM()
        } else {
            Timber.w("Permiso de notificaciones denegado")
        }
    }
    
    // Polígonos dibujados en el mapa
    private val poligonosZonas = mutableListOf<Polygon>()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Inicializar View Binding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Inicializar Timber para logs
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        
        Timber.d("Iniciando ActividadPrincipal")
        
        // Inicializar ViewModel
        viewModel = ViewModelProvider(this)[ViewModelPrincipal::class.java]
        
        // Configurar UI
        configurarToolbar()
        configurarMapa()
        configurarListaAlertas()
        configurarObservadores()
        configurarListeners()
        
        // Inicializar proveedor de ubicación
        proveedorUbicacion = LocationServices.getFusedLocationProviderClient(this)
        
        // Solicitar permisos
        solicitarPermisos()
    }
    
    /**
     * Configura la toolbar de la aplicación.
     */
    private fun configurarToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            title = getString(R.string.app_name)
            subtitle = getString(R.string.provincia_cordoba)
        }
    }
    
    /**
     * Configura el fragmento del mapa de Google Maps.
     */
    private fun configurarMapa() {
        val fragmentoMapa = supportFragmentManager
            .findFragmentById(R.id.mapa) as SupportMapFragment
        fragmentoMapa.getMapAsync(this)
    }
    
    /**
     * Configura el RecyclerView para mostrar las alertas.
     */
    private fun configurarListaAlertas() {
        adaptadorAlertas = AdaptadorAlertas { alerta ->
            mostrarDetalleAlerta(alerta)
        }
        
        binding.recyclerViewAlertas.apply {
            layoutManager = LinearLayoutManager(this@ActividadPrincipal)
            adapter = adaptadorAlertas
        }
    }
    
    /**
     * Configura los observadores del ViewModel.
     */
    private fun configurarObservadores() {
        // Observar alertas activas
        viewModel.alertasActivas.observe(this) { alertas ->
            Timber.d("Alertas activas recibidas: ${alertas.size}")
            actualizarListaAlertas(alertas)
            actualizarIndicadorAlertas(alertas)
        }
        
        // Observar zonas de riesgo
        viewModel.zonasRiesgo.observe(this) { zonas ->
            Timber.d("Zonas de riesgo recibidas: ${zonas.size}")
            dibujarZonasEnMapa(zonas)
        }
        
        // Observar estado de carga
        viewModel.cargando.observe(this) { cargando ->
            binding.progressBar.visibility = if (cargando) View.VISIBLE else View.GONE
        }
        
        // Observar errores
        viewModel.error.observe(this) { error ->
            error?.let {
                Timber.e("Error: $it")
                mostrarError(it)
            }
        }
        
        // Observar ubicación actual
        viewModel.ubicacionActual.observe(this) { ubicacion ->
            ubicacion?.let {
                actualizarUbicacionEnMapa(it)
            }
        }
    }
    
    /**
     * Configura los listeners de los botones y controles.
     */
    private fun configurarListeners() {
        // Botón para centrar mapa en ubicación actual
        binding.botonUbicacionActual.setOnClickListener {
            centrarMapaEnUbicacion()
        }
        
        // Botón para actualizar datos
        binding.botonActualizar.setOnClickListener {
            cargarDatos()
        }
        
        // Botón para mostrar/ocultar lista de alertas
        binding.botonListaAlertas.setOnClickListener {
            alternarVisibilidadListaAlertas()
        }
        
        // Swipe para refrescar
        binding.swipeRefreshLayout.setOnRefreshListener {
            cargarDatos()
        }
    }
    
    /**
     * Callback cuando el mapa está listo.
     */
    override fun onMapReady(googleMap: GoogleMap) {
        mapa = googleMap
        
        Timber.d("Mapa de Google listo")
        
        // Configurar mapa
        mapa?.apply {
            // Configurar UI
            uiSettings.apply {
                isZoomControlsEnabled = true
                isCompassEnabled = true
                isMyLocationButtonEnabled = false  // Usamos nuestro propio botón
                isMapToolbarEnabled = true
            }
            
            // Configurar tipo de mapa
            mapType = GoogleMap.MAP_TYPE_NORMAL
            
            // Establecer límites para Córdoba
            val limitesCordoba = LatLngBounds(
                LatLng(Constantes.LATITUD_MINIMA_CORDOBA, Constantes.LONGITUD_MINIMA_CORDOBA),
                LatLng(Constantes.LATITUD_MAXIMA_CORDOBA, Constantes.LONGITUD_MAXIMA_CORDOBA)
            )
            setLatLngBoundsForCameraTarget(limitesCordoba)
            
            // Posicionar cámara en el centro de Córdoba
            val centroCordoba = LatLng(37.8833, -4.7833)
            moveCamera(CameraUpdateFactory.newLatLngZoom(centroCordoba, 10f))
            
            // Listener para clics en el mapa
            setOnMapClickListener { latLng ->
                Timber.d("Clic en mapa: $latLng")
                // Ocultar lista de alertas si está visible
                if (binding.contenedorListaAlertas.visibility == View.VISIBLE) {
                    binding.contenedorListaAlertas.visibility = View.GONE
                }
            }
            
            // Listener para clics en polígonos
            setOnPolygonClickListener { polygon ->
                mostrarInformacionZona(polygon)
            }
        }
        
        // Cargar datos iniciales
        cargarDatos()
    }
    
    /**
     * Solicita los permisos necesarios de ubicación y notificaciones.
     */
    private fun solicitarPermisos() {
        val permisosUbicacion = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        
        // Verificar si los permisos ya están concedidos
        val permisosUbicacionConcedidos = permisosUbicacion.all {
            ActivityCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        
        if (!permisosUbicacionConcedidos) {
            Timber.d("Solicitando permisos de ubicación")
            solicitadorPermisosUbicacion.launch(permisosUbicacion)
        } else {
            obtenerUbicacionActual()
        }
        
        // Solicitar permiso de notificaciones (Android 13+)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val permisoNotificaciones = Manifest.permission.POST_NOTIFICATIONS
            if (ActivityCompat.checkSelfPermission(this, permisoNotificaciones) 
                != PackageManager.PERMISSION_GRANTED) {
                Timber.d("Solicitando permiso de notificaciones")
                solicitadorPermisosNotificaciones.launch(permisoNotificaciones)
            }
        }
    }
    
    /**
     * Obtiene la ubicación actual del usuario.
     */
    private fun obtenerUbicacionActual() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Timber.w("Permisos de ubicación no concedidos")
            return
        }
        
        mapa?.isMyLocationEnabled = true
        
        proveedorUbicacion.lastLocation.addOnSuccessListener { ubicacion ->
            ubicacion?.let {
                Timber.d("Ubicación obtenida: ${it.latitude}, ${it.longitude}")
                ubicacionActual = it
                viewModel.actualizarUbicacion(it.latitude, it.longitude)
            } ?: run {
                Timber.w("No se pudo obtener la ubicación actual")
                Snackbar.make(
                    binding.root,
                    R.string.error_ubicacion_no_disponible,
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }.addOnFailureListener { excepcion ->
            Timber.e(excepcion, "Error al obtener ubicación")
            mostrarError(getString(R.string.error_obteniendo_ubicacion))
        }
    }
    
    /**
     * Carga las alertas y zonas de riesgo desde el servidor.
     */
    private fun cargarDatos() {
        Timber.d("Cargando datos del servidor")
        
        ubicacionActual?.let {
            viewModel.cargarAlertasCercanas(it.latitude, it.longitude)
        } ?: run {
            viewModel.cargarAlertasActivas()
        }
        
        viewModel.cargarZonasRiesgo()
        
        // Detener animación de refresco
        binding.swipeRefreshLayout.isRefreshing = false
    }
    
    /**
     * Dibuja las zonas de riesgo en el mapa.
     */
    private fun dibujarZonasEnMapa(zonas: List<ZonaRiesgo>) {
        mapa ?: return
        
        // Limpiar polígonos anteriores
        poligonosZonas.forEach { it.remove() }
        poligonosZonas.clear()
        
        Timber.d("Dibujando ${zonas.size} zonas en el mapa")
        
        zonas.forEach { zona ->
            try {
                // Parsear GeoJSON y crear polígono
                val puntos = parsearGeoJSON(zona.geometriaGeojson)
                
                val opcionesPoligono = PolygonOptions()
                    .addAll(puntos)
                    .strokeColor(obtenerColorPorNivelRiesgo(zona.nivelRiesgoActual, alpha = 255))
                    .strokeWidth(3f)
                    .fillColor(obtenerColorPorNivelRiesgo(zona.nivelRiesgoActual, alpha = 100))
                    .clickable(true)
                
                val poligono = mapa?.addPolygon(opcionesPoligono)
                poligono?.tag = zona
                poligono?.let { poligonosZonas.add(it) }
                
            } catch (e: Exception) {
                Timber.e(e, "Error al dibujar zona: ${zona.nombreZona}")
            }
        }
    }
    
    /**
     * Parsea una cadena GeoJSON y extrae las coordenadas.
     */
    private fun parsearGeoJSON(geojson: String): List<LatLng> {
        // Implementación simplificada - en producción usar librería de GeoJSON
        val puntos = mutableListOf<LatLng>()
        
        // Extraer coordenadas del GeoJSON
        val regex = """(-?\d+\.\d+),\s*(-?\d+\.\d+)""".toRegex()
        regex.findAll(geojson).forEach { match ->
            val lon = match.groupValues[1].toDouble()
            val lat = match.groupValues[2].toDouble()
            puntos.add(LatLng(lat, lon))
        }
        
        return puntos
    }
    
    /**
     * Obtiene el color correspondiente a un nivel de riesgo.
     */
    private fun obtenerColorPorNivelRiesgo(nivel: NivelRiesgo, alpha: Int): Int {
        val colorBase = when (nivel) {
            NivelRiesgo.VERDE -> android.graphics.Color.GREEN
            NivelRiesgo.AMARILLO -> android.graphics.Color.YELLOW
            NivelRiesgo.NARANJA -> android.graphics.Color.rgb(255, 165, 0)
            NivelRiesgo.ROJO -> android.graphics.Color.RED
        }
        
        return android.graphics.Color.argb(
            alpha,
            android.graphics.Color.red(colorBase),
            android.graphics.Color.green(colorBase),
            android.graphics.Color.blue(colorBase)
        )
    }
    
    /**
     * Actualiza la ubicación del usuario en el mapa.
     */
    private fun actualizarUbicacionEnMapa(ubicacion: Pair<Double, Double>) {
        mapa?.let {
            val latLng = LatLng(ubicacion.first, ubicacion.second)
            it.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title(getString(R.string.tu_ubicacion))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE))
            )
        }
    }
    
    /**
     * Centra el mapa en la ubicación actual del usuario.
     */
    private fun centrarMapaEnUbicacion() {
        ubicacionActual?.let {
            mapa?.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(it.latitude, it.longitude),
                    14f
                )
            )
        } ?: run {
            Snackbar.make(
                binding.root,
                R.string.ubicacion_no_disponible,
                Snackbar.LENGTH_SHORT
            ).show()
        }
    }
    
    /**
     * Actualiza la lista de alertas en el RecyclerView.
     */
    private fun actualizarListaAlertas(alertas: List<Alerta>) {
        adaptadorAlertas.actualizarAlertas(alertas)
        
        if (alertas.isEmpty()) {
            binding.textViewSinAlertas.visibility = View.VISIBLE
            binding.recyclerViewAlertas.visibility = View.GONE
        } else {
            binding.textViewSinAlertas.visibility = View.GONE
            binding.recyclerViewAlertas.visibility = View.VISIBLE
        }
    }
    
    /**
     * Actualiza el indicador visual de alertas en la toolbar.
     */
    private fun actualizarIndicadorAlertas(alertas: List<Alerta>) {
        val alertasCriticas = alertas.count { it.nivelRiesgo == NivelRiesgo.ROJO }
        
        if (alertasCriticas > 0) {
            binding.indicadorAlertas.apply {
                visibility = View.VISIBLE
                text = alertasCriticas.toString()
                setBackgroundColor(android.graphics.Color.RED)
            }
        } else if (alertas.isNotEmpty()) {
            binding.indicadorAlertas.apply {
                visibility = View.VISIBLE
                text = alertas.size.toString()
                setBackgroundColor(android.graphics.Color.YELLOW)
            }
        } else {
            binding.indicadorAlertas.visibility = View.GONE
        }
    }
    
    /**
     * Alterna la visibilidad de la lista de alertas.
     */
    private fun alternarVisibilidadListaAlertas() {
        binding.contenedorListaAlertas.apply {
            visibility = if (visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }
    
    /**
     * Muestra el detalle de una alerta.
     */
    private fun mostrarDetalleAlerta(alerta: Alerta) {
        // Navegar a la actividad de detalle de alerta
        // Por ahora mostrar un diálogo
        MaterialAlertDialogBuilder(this)
            .setTitle(alerta.titulo)
            .setMessage(alerta.mensaje)
            .setPositiveButton(R.string.entendido) { dialog, _ ->
                dialog.dismiss()
                viewModel.confirmarLecturaAlerta(alerta.idAlerta)
            }
            .show()
    }
    
    /**
     * Muestra información de una zona al hacer clic en su polígono.
     */
    private fun mostrarInformacionZona(polygon: Polygon) {
        val zona = polygon.tag as? ZonaRiesgo ?: return
        
        val mensaje = buildString {
            append("Zona: ${zona.nombreZona}\n")
            append("Municipio: ${zona.municipio}\n")
            append("Nivel de riesgo: ${zona.nivelRiesgoActual.name}\n")
            zona.alertaActiva?.let {
                append("\nâš ï¸ Alerta activa: $it")
            }
        }
        
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.informacion_zona))
            .setMessage(mensaje)
            .setPositiveButton(R.string.cerrar, null)
            .show()
    }
    
    /**
     * Muestra un diálogo explicando la necesidad de permisos de ubicación.
     */
    private fun mostrarDialogoPermisosUbicacion() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.permisos_ubicacion_requeridos)
            .setMessage(R.string.mensaje_permisos_ubicacion)
            .setPositiveButton(R.string.conceder) { _, _ ->
                solicitarPermisos()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
    
    /**
     * Muestra un mensaje de error al usuario.
     */
    private fun mostrarError(mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_LONG)
            .setAction(R.string.reintentar) {
                cargarDatos()
            }
            .show()
    }
    
    override fun onResume() {
        super.onResume()
        // Actualizar datos al volver a la actividad
        cargarDatos()
    }
}
