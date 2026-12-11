/**
 * ============================================================================
 * ACTIVIDAD DE CONFIGURACIÓN
 * Sistema de Alertas de Inundaciones - Córdoba
 * ============================================================================
 * 
 * Pantalla de configuración del usuario donde puede personalizar:
 * - Preferencias de notificaciones
 * - Radio de alertas
 * - Frecuencia de actualización
 * - Modo offline
 * - Gestión de datos y privacidad
 * 
 * @author Sistema de Alertas Córdoba
 * @version 1.0.0
 * @since 2026
 */

package es.cordoba.alertas.ui.configuracion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.*
import androidx.lifecycle.lifecycleScope
import androidx.work.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.switchmaterial.SwitchMaterial
import dagger.hilt.android.AndroidEntryPoint
import es.cordoba.alertas.R
import es.cordoba.alertas.databinding.ActivityConfiguracionBinding
import es.cordoba.alertas.datos.local.DataStorePreferencias
import es.cordoba.alertas.datos.local.BaseDatosRoom
import es.cordoba.alertas.trabajo.TrabajadorSincronizacion
import es.cordoba.alertas.trabajo.TrabajadorActualizacionUbicacion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Activity de configuración que permite al usuario personalizar
 * el comportamiento de la aplicación.
 */
@AndroidEntryPoint
class ActividadConfiguracion : AppCompatActivity() {

    // ============================================================================
    // PROPIEDADES
    // ============================================================================

    /** ViewBinding para acceso a vistas */
    private lateinit var binding: ActivityConfiguracionBinding

    /** Preferencias del usuario */
    @Inject
    lateinit var preferencias: DataStorePreferencias

    /** Base de datos local */
    @Inject
    lateinit var baseDatos: BaseDatosRoom

    /** WorkManager para tareas en background */
    private lateinit var workManager: WorkManager

    /** Launcher para permisos de ubicación */
    private val lanzadorPermisoUbicacion = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        manejarResultadoPermisosUbicacion(permisos)
    }

    /** Launcher para permisos de notificación */
    private val lanzadorPermisoNotificacion = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        manejarResultadoPermisoNotificacion(concedido)
    }

    // ============================================================================
    // CICLO DE VIDA
    // ============================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityConfiguracionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        workManager = WorkManager.getInstance(this)

        configurarToolbar()
        configurarListeners()
        cargarPreferencias()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressed()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ============================================================================
    // CONFIGURACIÓN DE UI
    // ============================================================================

    /**
     * Configura la toolbar con navegación hacia atrás.
     */
    private fun configurarToolbar() {
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setDisplayShowHomeEnabled(true)
            title = getString(R.string.titulo_configuracion)
        }
    }

    /**
     * Configura todos los listeners de los controles de configuración.
     */
    private fun configurarListeners() {
        // ========== SECCIÓN: NOTIFICACIONES ==========
        
        binding.switchNotificacionesActivas.setOnCheckedChangeListener { _, activo ->
            lifecycleScope.launch {
                preferencias.guardarNotificacionesActivas(activo)
                actualizarEstadoNotificaciones(activo)
            }
        }

        binding.switchSonidoAlertas.setOnCheckedChangeListener { _, activo ->
            lifecycleScope.launch {
                preferencias.guardarSonidoAlertas(activo)
            }
        }

        binding.switchVibracionAlertas.setOnCheckedChangeListener { _, activo ->
            lifecycleScope.launch {
                preferencias.guardarVibracionAlertas(activo)
            }
        }

        binding.switchAlertasNocturnas.setOnCheckedChangeListener { _, activo ->
            lifecycleScope.launch {
                preferencias.guardarAlertasNocturnas(activo)
            }
        }

        binding.layoutNivelMinimoAlerta.setOnClickListener {
            mostrarDialogoNivelMinimoAlerta()
        }

        // ========== SECCIÓN: UBICACIÓN ==========

        binding.switchUbicacionActiva.setOnCheckedChangeListener { _, activo ->
            if (activo) {
                verificarPermisosUbicacion()
            } else {
                lifecycleScope.launch {
                    preferencias.guardarUbicacionActiva(false)
                    detenerActualizacionUbicacion()
                }
            }
        }

        binding.sliderRadioAlertas.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {}

            override fun onStopTrackingTouch(slider: Slider) {
                val radioKm = slider.value.toInt()
                lifecycleScope.launch {
                    preferencias.guardarRadioAlertas(radioKm)
                }
                binding.textoValorRadioAlertas.text = getString(R.string.formato_km, radioKm)
            }
        })

        binding.layoutFrecuenciaActualizacion.setOnClickListener {
            mostrarDialogoFrecuenciaActualizacion()
        }

        // ========== SECCIÓN: DATOS Y ALMACENAMIENTO ==========

        binding.switchModoOffline.setOnCheckedChangeListener { _, activo ->
            lifecycleScope.launch {
                preferencias.guardarModoOffline(activo)
                if (activo) {
                    sincronizarDatosOffline()
                }
            }
        }

        binding.layoutLimpiarCache.setOnClickListener {
            mostrarDialogoLimpiarCache()
        }

        binding.layoutBorrarDatos.setOnClickListener {
            mostrarDialogoBorrarDatos()
        }

        // ========== SECCIÓN: APARIENCIA ==========

        binding.switchTemaOscuro.setOnCheckedChangeListener { _, activo ->
            lifecycleScope.launch {
                preferencias.guardarTemaOscuro(activo)
                aplicarTema(activo)
            }
        }

        binding.layoutTamanoTexto.setOnClickListener {
            mostrarDialogoTamanoTexto()
        }

        // ========== SECCIÓN: PRIVACIDAD ==========

        binding.layoutPoliticaPrivacidad.setOnClickListener {
            abrirPoliticaPrivacidad()
        }

        binding.layoutTerminosUso.setOnClickListener {
            abrirTerminosUso()
        }

        binding.layoutExportarDatos.setOnClickListener {
            exportarDatosUsuario()
        }

        binding.layoutEliminarCuenta.setOnClickListener {
            mostrarDialogoEliminarCuenta()
        }

        // ========== SECCIÓN: INFORMACIÓN ==========

        binding.layoutAcercaDe.setOnClickListener {
            mostrarDialogoAcercaDe()
        }

        binding.layoutLicencias.setOnClickListener {
            abrirLicencias()
        }

        binding.layoutContacto.setOnClickListener {
            abrirContacto()
        }

        binding.layoutValorarApp.setOnClickListener {
            abrirPlayStore()
        }
    }

    /**
     * Carga las preferencias guardadas y actualiza la UI.
     */
    private fun cargarPreferencias() {
        lifecycleScope.launch {
            // Notificaciones
            binding.switchNotificacionesActivas.isChecked = 
                preferencias.obtenerNotificacionesActivas().first()
            binding.switchSonidoAlertas.isChecked = 
                preferencias.obtenerSonidoAlertas().first()
            binding.switchVibracionAlertas.isChecked = 
                preferencias.obtenerVibracionAlertas().first()
            binding.switchAlertasNocturnas.isChecked = 
                preferencias.obtenerAlertasNocturnas().first()
            
            val nivelMinimo = preferencias.obtenerNivelMinimoAlerta().first()
            binding.textoValorNivelMinimo.text = obtenerTextoNivelAlerta(nivelMinimo)

            // Ubicación
            binding.switchUbicacionActiva.isChecked = 
                preferencias.obtenerUbicacionActiva().first()
            
            val radioKm = preferencias.obtenerRadioAlertas().first()
            binding.sliderRadioAlertas.value = radioKm.toFloat()
            binding.textoValorRadioAlertas.text = getString(R.string.formato_km, radioKm)
            
            val frecuencia = preferencias.obtenerFrecuenciaActualizacion().first()
            binding.textoValorFrecuencia.text = obtenerTextoFrecuencia(frecuencia)

            // Datos
            binding.switchModoOffline.isChecked = 
                preferencias.obtenerModoOffline().first()
            
            actualizarTamanoCache()

            // Apariencia
            binding.switchTemaOscuro.isChecked = 
                preferencias.obtenerTemaOscuro().first()
            
            val tamanoTexto = preferencias.obtenerTamanoTexto().first()
            binding.textoValorTamanoTexto.text = obtenerTextoTamano(tamanoTexto)

            // Versión
            binding.textoVersion.text = obtenerVersionApp()
        }
    }

    // ============================================================================
    // DIÁLOGOS
    // ============================================================================

    /**
     * Muestra diálogo para seleccionar nivel mínimo de alerta.
     */
    private fun mostrarDialogoNivelMinimoAlerta() {
        val niveles = arrayOf(
            getString(R.string.nivel_verde),
            getString(R.string.nivel_amarillo),
            getString(R.string.nivel_naranja),
            getString(R.string.nivel_rojo)
        )

        lifecycleScope.launch {
            val nivelActual = preferencias.obtenerNivelMinimoAlerta().first()

            MaterialAlertDialogBuilder(this@ActividadConfiguracion)
                .setTitle(R.string.titulo_nivel_minimo_alerta)
                .setSingleChoiceItems(niveles, nivelActual) { dialog, seleccion ->
                    lifecycleScope.launch {
                        preferencias.guardarNivelMinimoAlerta(seleccion)
                        binding.textoValorNivelMinimo.text = obtenerTextoNivelAlerta(seleccion)
                    }
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancelar, null)
                .show()
        }
    }

    /**
     * Muestra diálogo para seleccionar frecuencia de actualización.
     */
    private fun mostrarDialogoFrecuenciaActualizacion() {
        val frecuencias = arrayOf(
            getString(R.string.frecuencia_15_min),
            getString(R.string.frecuencia_30_min),
            getString(R.string.frecuencia_1_hora),
            getString(R.string.frecuencia_2_horas)
        )
        val valoresFrecuencia = arrayOf(15, 30, 60, 120)

        lifecycleScope.launch {
            val frecuenciaActual = preferencias.obtenerFrecuenciaActualizacion().first()
            val indiceActual = valoresFrecuencia.indexOf(frecuenciaActual).takeIf { it >= 0 } ?: 1

            MaterialAlertDialogBuilder(this@ActividadConfiguracion)
                .setTitle(R.string.titulo_frecuencia_actualizacion)
                .setSingleChoiceItems(frecuencias, indiceActual) { dialog, seleccion ->
                    val nuevaFrecuencia = valoresFrecuencia[seleccion]
                    lifecycleScope.launch {
                        preferencias.guardarFrecuenciaActualizacion(nuevaFrecuencia)
                        binding.textoValorFrecuencia.text = obtenerTextoFrecuencia(nuevaFrecuencia)
                        reprogramarTrabajadorSincronizacion(nuevaFrecuencia)
                    }
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancelar, null)
                .show()
        }
    }

    /**
     * Muestra diálogo para confirmar limpieza de caché.
     */
    private fun mostrarDialogoLimpiarCache() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_limpiar_cache)
            .setMessage(R.string.mensaje_limpiar_cache)
            .setPositiveButton(R.string.limpiar) { _, _ ->
                limpiarCache()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    /**
     * Muestra diálogo para confirmar borrado de datos.
     */
    private fun mostrarDialogoBorrarDatos() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_borrar_datos)
            .setMessage(R.string.mensaje_borrar_datos)
            .setIcon(R.drawable.ic_advertencia)
            .setPositiveButton(R.string.borrar) { _, _ ->
                borrarTodosDatos()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    /**
     * Muestra diálogo para seleccionar tamaño de texto.
     */
    private fun mostrarDialogoTamanoTexto() {
        val tamanos = arrayOf(
            getString(R.string.tamano_pequeno),
            getString(R.string.tamano_normal),
            getString(R.string.tamano_grande),
            getString(R.string.tamano_muy_grande)
        )
        val valoresTamano = arrayOf(0.85f, 1.0f, 1.15f, 1.3f)

        lifecycleScope.launch {
            val tamanoActual = preferencias.obtenerTamanoTexto().first()
            val indiceActual = valoresTamano.indexOfFirst { 
                kotlin.math.abs(it - tamanoActual) < 0.01f 
            }.takeIf { it >= 0 } ?: 1

            MaterialAlertDialogBuilder(this@ActividadConfiguracion)
                .setTitle(R.string.titulo_tamano_texto)
                .setSingleChoiceItems(tamanos, indiceActual) { dialog, seleccion ->
                    val nuevoTamano = valoresTamano[seleccion]
                    lifecycleScope.launch {
                        preferencias.guardarTamanoTexto(nuevoTamano)
                        binding.textoValorTamanoTexto.text = obtenerTextoTamano(nuevoTamano)
                        mostrarMensajeReinicioNecesario()
                    }
                    dialog.dismiss()
                }
                .setNegativeButton(R.string.cancelar, null)
                .show()
        }
    }

    /**
     * Muestra diálogo para confirmar eliminación de cuenta.
     */
    private fun mostrarDialogoEliminarCuenta() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_eliminar_cuenta)
            .setMessage(R.string.mensaje_eliminar_cuenta)
            .setIcon(R.drawable.ic_advertencia)
            .setPositiveButton(R.string.eliminar) { _, _ ->
                mostrarDialogoConfirmacionEliminarCuenta()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    /**
     * Muestra diálogo de confirmación final para eliminar cuenta.
     */
    private fun mostrarDialogoConfirmacionEliminarCuenta() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_confirmar_eliminacion)
            .setMessage(R.string.mensaje_confirmar_eliminacion)
            .setPositiveButton(R.string.si_eliminar) { _, _ ->
                eliminarCuenta()
            }
            .setNegativeButton(R.string.no_cancelar, null)
            .show()
    }

    /**
     * Muestra diálogo "Acerca de" con información de la app.
     */
    private fun mostrarDialogoAcercaDe() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_acerca_de)
            .setMessage(getString(
                R.string.mensaje_acerca_de,
                obtenerVersionApp(),
                getString(R.string.descripcion_app)
            ))
            .setIcon(R.drawable.ic_launcher_foreground)
            .setPositiveButton(R.string.aceptar, null)
            .show()
    }

    // ============================================================================
    // PERMISOS
    // ============================================================================

    /**
     * Verifica y solicita permisos de ubicación.
     */
    private fun verificarPermisosUbicacion() {
        val permisoFino = Manifest.permission.ACCESS_FINE_LOCATION
        val permisoGrueso = Manifest.permission.ACCESS_COARSE_LOCATION

        when {
            ContextCompat.checkSelfPermission(this, permisoFino) == 
                    PackageManager.PERMISSION_GRANTED -> {
                lifecycleScope.launch {
                    preferencias.guardarUbicacionActiva(true)
                    iniciarActualizacionUbicacion()
                }
            }
            shouldShowRequestPermissionRationale(permisoFino) -> {
                mostrarExplicacionPermisoUbicacion()
            }
            else -> {
                lanzadorPermisoUbicacion.launch(arrayOf(permisoFino, permisoGrueso))
            }
        }
    }

    /**
     * Muestra explicación de por qué se necesita el permiso de ubicación.
     */
    private fun mostrarExplicacionPermisoUbicacion() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_permiso_ubicacion)
            .setMessage(R.string.mensaje_permiso_ubicacion)
            .setPositiveButton(R.string.conceder) { _, _ ->
                lanzadorPermisoUbicacion.launch(arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ))
            }
            .setNegativeButton(R.string.cancelar) { _, _ ->
                binding.switchUbicacionActiva.isChecked = false
            }
            .show()
    }

    /**
     * Maneja el resultado de la solicitud de permisos de ubicación.
     */
    private fun manejarResultadoPermisosUbicacion(permisos: Map<String, Boolean>) {
        val todosConcdidos = permisos.values.all { it }
        
        if (todosConcdidos) {
            lifecycleScope.launch {
                preferencias.guardarUbicacionActiva(true)
                iniciarActualizacionUbicacion()
            }
            mostrarMensaje(R.string.mensaje_ubicacion_activada)
        } else {
            binding.switchUbicacionActiva.isChecked = false
            
            val nuncaPreguntar = permisos.entries.any { (permiso, concedido) ->
                !concedido && !shouldShowRequestPermissionRationale(permiso)
            }
            
            if (nuncaPreguntar) {
                mostrarDialogoIrAjustes()
            } else {
                mostrarMensaje(R.string.mensaje_permiso_denegado)
            }
        }
    }

    /**
     * Maneja el resultado del permiso de notificaciones.
     */
    private fun manejarResultadoPermisoNotificacion(concedido: Boolean) {
        if (concedido) {
            mostrarMensaje(R.string.mensaje_notificaciones_activadas)
        } else {
            binding.switchNotificacionesActivas.isChecked = false
            mostrarMensaje(R.string.mensaje_permiso_notificacion_denegado)
        }
    }

    /**
     * Muestra diálogo para ir a ajustes del sistema.
     */
    private fun mostrarDialogoIrAjustes() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_permiso_necesario)
            .setMessage(R.string.mensaje_ir_ajustes)
            .setPositiveButton(R.string.ir_ajustes) { _, _ ->
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    // ============================================================================
    // ACCIONES
    // ============================================================================

    /**
     * Actualiza el estado de las notificaciones según la configuración.
     */
    private fun actualizarEstadoNotificaciones(activo: Boolean) {
        if (activo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permiso = Manifest.permission.POST_NOTIFICATIONS
            if (ContextCompat.checkSelfPermission(this, permiso) != 
                    PackageManager.PERMISSION_GRANTED) {
                lanzadorPermisoNotificacion.launch(permiso)
            }
        }
        
        // Habilitar/deshabilitar controles relacionados
        binding.switchSonidoAlertas.isEnabled = activo
        binding.switchVibracionAlertas.isEnabled = activo
        binding.switchAlertasNocturnas.isEnabled = activo
        binding.layoutNivelMinimoAlerta.isEnabled = activo
        binding.layoutNivelMinimoAlerta.alpha = if (activo) 1.0f else 0.5f
    }

    /**
     * Inicia el trabajador de actualización de ubicación.
     */
    private fun iniciarActualizacionUbicacion() {
        val restricciones = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val trabajoUbicacion = PeriodicWorkRequestBuilder<TrabajadorActualizacionUbicacion>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(restricciones)
            .addTag("actualizacion_ubicacion")
            .build()

        workManager.enqueueUniquePeriodicWork(
            "trabajo_ubicacion",
            ExistingPeriodicWorkPolicy.REPLACE,
            trabajoUbicacion
        )
    }

    /**
     * Detiene el trabajador de actualización de ubicación.
     */
    private fun detenerActualizacionUbicacion() {
        workManager.cancelUniqueWork("trabajo_ubicacion")
    }

    /**
     * Reprograma el trabajador de sincronización con nueva frecuencia.
     */
    private fun reprogramarTrabajadorSincronizacion(frecuenciaMinutos: Int) {
        val restricciones = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val trabajoSincronizacion = PeriodicWorkRequestBuilder<TrabajadorSincronizacion>(
            frecuenciaMinutos.toLong(), TimeUnit.MINUTES
        )
            .setConstraints(restricciones)
            .addTag("sincronizacion")
            .build()

        workManager.enqueueUniquePeriodicWork(
            "trabajo_sincronizacion",
            ExistingPeriodicWorkPolicy.REPLACE,
            trabajoSincronizacion
        )
    }

    /**
     * Sincroniza datos para modo offline.
     */
    private fun sincronizarDatosOffline() {
        val trabajoSincronizacion = OneTimeWorkRequestBuilder<TrabajadorSincronizacion>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag("sincronizacion_offline")
            .build()

        workManager.enqueue(trabajoSincronizacion)
        mostrarMensaje(R.string.mensaje_sincronizando_offline)
    }

    /**
     * Limpia la caché de la aplicación.
     */
    private fun limpiarCache() {
        lifecycleScope.launch {
            try {
                // Limpiar caché de base de datos
                baseDatos.alertaDao().limpiarAlertasAntiguas(
                    System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L) // 7 días
                )
                
                // Limpiar caché de archivos
                cacheDir.deleteRecursively()
                cacheDir.mkdirs()
                
                actualizarTamanoCache()
                mostrarMensaje(R.string.mensaje_cache_limpiada)
            } catch (e: Exception) {
                mostrarMensaje(R.string.error_limpiar_cache)
            }
        }
    }

    /**
     * Borra todos los datos locales.
     */
    private fun borrarTodosDatos() {
        lifecycleScope.launch {
            try {
                // Limpiar base de datos
                baseDatos.clearAllTables()
                
                // Limpiar preferencias
                preferencias.limpiarTodo()
                
                // Limpiar caché
                cacheDir.deleteRecursively()
                cacheDir.mkdirs()
                
                // Cancelar trabajos pendientes
                workManager.cancelAllWork()
                
                mostrarMensaje(R.string.mensaje_datos_borrados)
                
                // Reiniciar app
                reiniciarAplicacion()
            } catch (e: Exception) {
                mostrarMensaje(R.string.error_borrar_datos)
            }
        }
    }

    /**
     * Aplica el tema seleccionado.
     */
    private fun aplicarTema(oscuro: Boolean) {
        val modo = if (oscuro) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(modo)
    }

    /**
     * Abre la política de privacidad en el navegador.
     */
    private fun abrirPoliticaPrivacidad() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(getString(R.string.url_politica_privacidad))
        }
        startActivity(intent)
    }

    /**
     * Abre los términos de uso en el navegador.
     */
    private fun abrirTerminosUso() {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(getString(R.string.url_terminos_uso))
        }
        startActivity(intent)
    }

    /**
     * Exporta los datos del usuario.
     */
    private fun exportarDatosUsuario() {
        lifecycleScope.launch {
            try {
                // TODO: Implementar exportación de datos
                mostrarMensaje(R.string.mensaje_exportacion_iniciada)
            } catch (e: Exception) {
                mostrarMensaje(R.string.error_exportar_datos)
            }
        }
    }

    /**
     * Elimina la cuenta del usuario.
     */
    private fun eliminarCuenta() {
        lifecycleScope.launch {
            try {
                // TODO: Llamar al API para eliminar cuenta
                borrarTodosDatos()
                mostrarMensaje(R.string.mensaje_cuenta_eliminada)
            } catch (e: Exception) {
                mostrarMensaje(R.string.error_eliminar_cuenta)
            }
        }
    }

    /**
     * Abre la pantalla de licencias.
     */
    private fun abrirLicencias() {
        // TODO: Abrir actividad de licencias
        mostrarMensaje(R.string.mensaje_licencias_proximamente)
    }

    /**
     * Abre el formulario de contacto.
     */
    private fun abrirContacto() {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${getString(R.string.email_soporte)}")
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.asunto_contacto))
        }
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            mostrarMensaje(R.string.error_abrir_email)
        }
    }

    /**
     * Abre la Play Store para valorar la app.
     */
    private fun abrirPlayStore() {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("market://details?id=$packageName")
            }
            startActivity(intent)
        } catch (e: Exception) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
            }
            startActivity(intent)
        }
    }

    /**
     * Reinicia la aplicación.
     */
    private fun reiniciarAplicacion() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
        finishAffinity()
    }

    // ============================================================================
    // UTILIDADES
    // ============================================================================

    /**
     * Actualiza el texto que muestra el tamaño de la caché.
     */
    private fun actualizarTamanoCache() {
        lifecycleScope.launch {
            val tamano = calcularTamanoCache()
            binding.textoTamanoCache.text = formatearTamano(tamano)
        }
    }

    /**
     * Calcula el tamaño total de la caché.
     */
    private fun calcularTamanoCache(): Long {
        return cacheDir.walkTopDown()
            .filter { it.isFile }
            .map { it.length() }
            .sum()
    }

    /**
     * Formatea el tamaño en bytes a formato legible.
     */
    private fun formatearTamano(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> "${bytes / (1024 * 1024)} MB"
        }
    }

    /**
     * Obtiene el texto para el nivel de alerta.
     */
    private fun obtenerTextoNivelAlerta(nivel: Int): String {
        return when (nivel) {
            0 -> getString(R.string.nivel_verde)
            1 -> getString(R.string.nivel_amarillo)
            2 -> getString(R.string.nivel_naranja)
            3 -> getString(R.string.nivel_rojo)
            else -> getString(R.string.nivel_amarillo)
        }
    }

    /**
     * Obtiene el texto para la frecuencia de actualización.
     */
    private fun obtenerTextoFrecuencia(minutos: Int): String {
        return when (minutos) {
            15 -> getString(R.string.frecuencia_15_min)
            30 -> getString(R.string.frecuencia_30_min)
            60 -> getString(R.string.frecuencia_1_hora)
            120 -> getString(R.string.frecuencia_2_horas)
            else -> getString(R.string.frecuencia_30_min)
        }
    }

    /**
     * Obtiene el texto para el tamaño de texto.
     */
    private fun obtenerTextoTamano(escala: Float): String {
        return when {
            escala < 0.9f -> getString(R.string.tamano_pequeno)
            escala < 1.05f -> getString(R.string.tamano_normal)
            escala < 1.2f -> getString(R.string.tamano_grande)
            else -> getString(R.string.tamano_muy_grande)
        }
    }

    /**
     * Obtiene la versión de la aplicación.
     */
    private fun obtenerVersionApp(): String {
        return try {
            val info = packageManager.getPackageInfo(packageName, 0)
            "${info.versionName} (${info.longVersionCode})"
        } catch (e: Exception) {
            "1.0.0"
        }
    }

    /**
     * Muestra un mensaje indicando que es necesario reiniciar.
     */
    private fun mostrarMensajeReinicioNecesario() {
        Snackbar.make(
            binding.root,
            R.string.mensaje_reinicio_necesario,
            Snackbar.LENGTH_LONG
        ).setAction(R.string.reiniciar) {
            reiniciarAplicacion()
        }.show()
    }

    /**
     * Muestra un mensaje Toast.
     */
    private fun mostrarMensaje(mensajeResId: Int) {
        Toast.makeText(this, mensajeResId, Toast.LENGTH_SHORT).show()
    }
}
