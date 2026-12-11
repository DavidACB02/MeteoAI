package es.cordoba.alertas.ui.activity

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import es.cordoba.alertas.R
import es.cordoba.alertas.databinding.ActivityRegistroBinding
import es.cordoba.alertas.dto.RegistroRequestDTO
import es.cordoba.alertas.modelo.Constantes
import es.cordoba.alertas.viewmodel.ViewModelAutenticacion
import timber.log.Timber

/**
 * Activity de registro de nuevos usuarios.
 * 
 * Permite crear una cuenta nueva con datos personales y ubicación opcional.
 */
@AndroidEntryPoint
class ActividadRegistro : AppCompatActivity() {
    
    private lateinit var binding: ActivityRegistroBinding
    private val viewModel: ViewModelAutenticacion by viewModels()
    private lateinit var clienteUbicacion: FusedLocationProviderClient
    
    private var latitud: Double? = null
    private var longitud: Double? = null
    private var municipio: String? = null
    
    // Launcher para permisos de ubicación
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        when {
            permisos.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false) ||
            permisos.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false) -> {
                obtenerUbicacion()
            }
            else -> {
                mostrarMensaje(getString(R.string.permiso_ubicacion_denegado))
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        binding = ActivityRegistroBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        clienteUbicacion = LocationServices.getFusedLocationProviderClient(this)
        
        configurarUI()
        configurarObservadores()
    }
    
    /**
     * Configura la interfaz de usuario.
     */
    private fun configurarUI() {
        // Toolbar
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.crear_cuenta)
        }
        
        // Botón de registro
        binding.botonRegistrar.setOnClickListener {
            registrarUsuario()
        }
        
        // Checkbox de ubicación
        binding.checkboxUbicacion.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                solicitarPermisoUbicacion()
            } else {
                latitud = null
                longitud = null
                municipio = null
                binding.textViewUbicacion.text = ""
                binding.textViewUbicacion.visibility = View.GONE
            }
        }
        
        // Checkbox de términos
        binding.checkboxTerminos.setOnCheckedChangeListener { _, isChecked ->
            binding.botonRegistrar.isEnabled = isChecked
        }
        
        // Enlace a términos y condiciones
        binding.textViewTerminos.setOnClickListener {
            mostrarTerminosCondiciones()
        }
        
        // Enlace a login
        binding.textViewYaTienesCuenta.setOnClickListener {
            finish()
        }
    }
    
    /**
     * Configura los observadores del ViewModel.
     */
    private fun configurarObservadores() {
        // Observar estado de carga
        viewModel.cargando.observe(this) { cargando ->
            mostrarCargando(cargando)
        }
        
        // Observar resultado de registro
        viewModel.registroExitoso.observe(this) { exitoso ->
            if (exitoso) {
                navegarAPrincipal()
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
     * Solicita permisos de ubicación.
     */
    private fun solicitarPermisoUbicacion() {
        when {
            tienePermisoUbicacion() -> {
                obtenerUbicacion()
            }
            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                mostrarDialogoExplicacionPermisos()
            }
            else -> {
                requestPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }
    
    /**
     * Verifica si tiene permisos de ubicación.
     */
    private fun tienePermisoUbicacion(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
    
    /**
     * Obtiene la ubicación actual del dispositivo.
     */
    private fun obtenerUbicacion() {
        if (!tienePermisoUbicacion()) {
            return
        }
        
        try {
            clienteUbicacion.lastLocation.addOnSuccessListener { ubicacion ->
                if (ubicacion != null) {
                    latitud = ubicacion.latitude
                    longitud = ubicacion.longitude
                    
                    // Validar que está en Córdoba
                    if (estaEnCordoba(latitud!!, longitud!!)) {
                        municipio = obtenerMunicipioCercano(latitud!!, longitud!!)
                        mostrarUbicacionObtenida()
                    } else {
                        mostrarError(getString(R.string.error_ubicacion_fuera_cordoba))
                        binding.checkboxUbicacion.isChecked = false
                    }
                } else {
                    mostrarError(getString(R.string.error_ubicacion_no_disponible))
                    binding.checkboxUbicacion.isChecked = false
                }
            }.addOnFailureListener { e ->
                Timber.e(e, "Error al obtener ubicación")
                mostrarError(getString(R.string.error_obtener_ubicacion))
                binding.checkboxUbicacion.isChecked = false
            }
        } catch (e: SecurityException) {
            Timber.e(e, "Permiso de ubicación denegado")
        }
    }
    
    /**
     * Muestra la ubicación obtenida.
     */
    private fun mostrarUbicacionObtenida() {
        binding.textViewUbicacion.apply {
            text = getString(R.string.ubicacion_detectada, municipio ?: "Córdoba")
            visibility = View.VISIBLE
        }
    }
    
    /**
     * Verifica si las coordenadas están en Córdoba.
     */
    private fun estaEnCordoba(lat: Double, lon: Double): Boolean {
        return lat >= Constantes.LATITUD_MINIMA_CORDOBA &&
               lat <= Constantes.LATITUD_MAXIMA_CORDOBA &&
               lon >= Constantes.LONGITUD_MINIMA_CORDOBA &&
               lon <= Constantes.LONGITUD_MAXIMA_CORDOBA
    }
    
    /**
     * Obtiene el municipio más cercano (simplificado).
     */
    private fun obtenerMunicipioCercano(lat: Double, lon: Double): String {
        // Simplificado - en producción usar geocoding real
        return "Córdoba"
    }
    
    /**
     * Registra un nuevo usuario.
     */
    private fun registrarUsuario() {
        // Limpiar errores previos
        limpiarErrores()
        
        // Obtener datos del formulario
        val nombre = binding.editTextNombre.text.toString().trim()
        val apellidos = binding.editTextApellidos.text.toString().trim()
        val email = binding.editTextEmail.text.toString().trim()
        val telefono = binding.editTextTelefono.text.toString().trim()
        val contrasena = binding.editTextContrasena.text.toString()
        val confirmarContrasena = binding.editTextConfirmarContrasena.text.toString()
        
        // Validar campos
        if (!validarCampos(nombre, apellidos, email, telefono, contrasena, confirmarContrasena)) {
            return
        }
        
        // Ocultar teclado
        ocultarTeclado()
        
        // Crear solicitud de registro
        val solicitud = RegistroRequestDTO(
            nombre = nombre,
            apellidos = apellidos,
            email = email,
            telefono = telefono.ifEmpty { null },
            contrasena = contrasena,
            contrasenaConfirmacion = confirmarContrasena,
            latitud = latitud,
            longitud = longitud,
            municipio = municipio,
            aceptaTerminos = binding.checkboxTerminos.isChecked
        )
        
        // Llamar al ViewModel
        viewModel.registrar(solicitud)
    }
    
    /**
     * Valida todos los campos del formulario.
     */
    private fun validarCampos(
        nombre: String,
        apellidos: String,
        email: String,
        telefono: String,
        contrasena: String,
        confirmarContrasena: String
    ): Boolean {
        var valido = true
        
        // Validar nombre
        if (nombre.isEmpty()) {
            binding.inputLayoutNombre.error = getString(R.string.error_nombre_vacio)
            valido = false
        }
        
        // Validar apellidos
        if (apellidos.isEmpty()) {
            binding.inputLayoutApellidos.error = getString(R.string.error_apellidos_vacio)
            valido = false
        }
        
        // Validar email
        if (email.isEmpty()) {
            binding.inputLayoutEmail.error = getString(R.string.error_email_vacio)
            valido = false
        } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.inputLayoutEmail.error = getString(R.string.error_email_invalido)
            valido = false
        }
        
        // Validar teléfono (opcional)
        if (telefono.isNotEmpty() && !validarTelefonoEspanol(telefono)) {
            binding.inputLayoutTelefono.error = getString(R.string.error_telefono_invalido)
            valido = false
        }
        
        // Validar contraseña
        if (contrasena.isEmpty()) {
            binding.inputLayoutContrasena.error = getString(R.string.error_contrasena_vacia)
            valido = false
        } else if (contrasena.length < 8) {
            binding.inputLayoutContrasena.error = getString(R.string.error_contrasena_corta)
            valido = false
        } else if (!validarFortalezaContrasena(contrasena)) {
            binding.inputLayoutContrasena.error = getString(R.string.error_contrasena_debil)
            valido = false
        }
        
        // Validar confirmación de contraseña
        if (contrasena != confirmarContrasena) {
            binding.inputLayoutConfirmarContrasena.error = getString(R.string.error_contrasenas_no_coinciden)
            valido = false
        }
        
        // Validar términos y condiciones
        if (!binding.checkboxTerminos.isChecked) {
            mostrarError(getString(R.string.error_aceptar_terminos))
            valido = false
        }
        
        return valido
    }
    
    /**
     * Valida el formato de un teléfono español.
     */
    private fun validarTelefonoEspanol(telefono: String): Boolean {
        val patron = "^(\\+34)?[6789]\\d{8}$".toRegex()
        return patron.matches(telefono)
    }
    
    /**
     * Valida la fortaleza de la contraseña.
     */
    private fun validarFortalezaContrasena(contrasena: String): Boolean {
        val tieneMayuscula = contrasena.any { it.isUpperCase() }
        val tieneMinuscula = contrasena.any { it.isLowerCase() }
        val tieneNumero = contrasena.any { it.isDigit() }
        
        return tieneMayuscula && tieneMinuscula && tieneNumero
    }
    
    /**
     * Limpia todos los mensajes de error.
     */
    private fun limpiarErrores() {
        binding.inputLayoutNombre.error = null
        binding.inputLayoutApellidos.error = null
        binding.inputLayoutEmail.error = null
        binding.inputLayoutTelefono.error = null
        binding.inputLayoutContrasena.error = null
        binding.inputLayoutConfirmarContrasena.error = null
    }
    
    /**
     * Muestra el diálogo de términos y condiciones.
     */
    private fun mostrarTerminosCondiciones() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.terminos_condiciones)
            .setMessage(R.string.texto_terminos_condiciones)
            .setPositiveButton(R.string.aceptar) { dialog, _ ->
                binding.checkboxTerminos.isChecked = true
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
    
    /**
     * Muestra el diálogo explicando los permisos de ubicación.
     */
    private fun mostrarDialogoExplicacionPermisos() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.permiso_ubicacion_titulo)
            .setMessage(R.string.permiso_ubicacion_explicacion)
            .setPositiveButton(R.string.continuar) { _, _ ->
                requestPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            .setNegativeButton(R.string.cancelar) { _, _ ->
                binding.checkboxUbicacion.isChecked = false
            }
            .show()
    }
    
    /**
     * Navega a la pantalla principal.
     */
    private fun navegarAPrincipal() {
        Timber.d("Registro exitoso, navegando a pantalla principal")
        
        val intent = Intent(this, ActividadPrincipal::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
    
    /**
     * Muestra u oculta el indicador de carga.
     */
    private fun mostrarCargando(cargando: Boolean) {
        binding.progressBar.visibility = if (cargando) View.VISIBLE else View.GONE
        binding.botonRegistrar.isEnabled = !cargando && binding.checkboxTerminos.isChecked
        binding.scrollView.isEnabled = !cargando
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
    
    /**
     * Oculta el teclado virtual.
     */
    private fun ocultarTeclado() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }
    
    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}
